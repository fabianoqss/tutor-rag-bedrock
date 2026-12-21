package com.fabiano.rag.advisor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class ContextoObrigatorioAdvisorTest {

    private ChatModel chatModel;
    private VectorStore vectorStore;
    private ChatClient chatClient;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        vectorStore = mock(VectorStore.class);
        given(chatModel.getOptions()).willReturn(ChatOptions.builder().build());
        given(chatModel.call(any(Prompt.class)))
                .willReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("Resposta do modelo")))));
        chatClient = ChatClient.builder(chatModel)
                .defaultAdvisors(QuestionAnswerAdvisor.builder(vectorStore).build(), new ContextoObrigatorioAdvisor())
                .build();
    }

    @Test
    void naoDeveChamarModeloQuandoBuscaNaoEncontraTrechos() {
        given(vectorStore.similaritySearch(any(SearchRequest.class))).willReturn(List.of());

        var resposta = chatClient.prompt().user("Qual a capital da França?").call().content();

        assertThat(resposta).isEqualTo(ContextoObrigatorioAdvisor.RESPOSTA_SEM_CONTEXTO);
        then(chatModel).should().getOptions();
        then(chatModel).shouldHaveNoMoreInteractions();
    }

    @Test
    void deveChamarModeloQuandoHaTrechos() {
        given(vectorStore.similaritySearch(any(SearchRequest.class)))
                .willReturn(List.of(new Document("O Spring Initializr gera a estrutura do projeto.")));

        var resposta = chatClient.prompt().user("Como criar um projeto?").call().content();

        assertThat(resposta).isEqualTo("Resposta do modelo");
        then(chatModel).should().call(any(Prompt.class));
    }
}
