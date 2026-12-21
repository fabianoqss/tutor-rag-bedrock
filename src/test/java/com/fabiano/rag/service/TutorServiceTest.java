package com.fabiano.rag.service;

import com.fabiano.rag.dto.request.PerguntaRequestDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class TutorServiceTest {

    private ChatModel chatModel;
    private TutorService tutorService;

    @BeforeEach
    void setUp() {
        chatModel = mock(ChatModel.class);
        given(chatModel.getOptions()).willReturn(ChatOptions.builder().build());
        tutorService = new TutorService(ChatClient.builder(chatModel).build());
        given(chatModel.call(any(Prompt.class)))
                .willReturn(new ChatResponse(List.of(new Generation(new AssistantMessage("Menor unidade implantável.")))));
    }

    @Test
    void deveDevolverRespostaDoModeloSemFontes() {
        var resposta = tutorService.responder(new PerguntaRequestDTO("O que é um Pod?", "cka"));

        assertThat(resposta.resposta()).isEqualTo("Menor unidade implantável.");
        assertThat(resposta.fontes()).isEmpty();
    }

    @Test
    void deveEnviarPerguntaDoUsuarioAoModelo() {
        tutorService.responder(new PerguntaRequestDTO("O que é um Pod?", "cka"));

        var prompt = ArgumentCaptor.forClass(Prompt.class);
        then(chatModel).should().call(prompt.capture());
        assertThat(prompt.getValue().getUserMessage().getText()).isEqualTo("O que é um Pod?");
    }
}
