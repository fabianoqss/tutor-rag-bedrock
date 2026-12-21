package com.fabiano.rag.config;

import com.fabiano.rag.advisor.ContextoObrigatorioAdvisor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatClientConfig {

    private static final String INSTRUCOES_DO_TUTOR = """
            Você é um tutor de estudos. Responda em português, de forma objetiva.
            Use apenas as informações do contexto recebido junto com a pergunta.
            Se o contexto não tiver a resposta, diga que não encontrou a informação nos documentos.
            Não dê pareceres jurídicos nem recomendações profissionais: apenas explique o que os documentos dizem.
            """;

    private static final PromptTemplate PROMPT_COM_CONTEXTO = new PromptTemplate("""
            {query}

            Contexto extraído dos documentos, entre as linhas de traços:
            ---------------------
            {question_answer_context}
            ---------------------

            Responda à pergunta usando somente esse contexto, sem conhecimento prévio.
            Se a resposta não estiver no contexto, diga que não encontrou a informação nos documentos.
            """);

    @Bean
    public ChatClient tutorChatClient(ChatClient.Builder builder, VectorStore vectorStore, BuscaProperties busca) {
        var buscaNaKnowledgeBase = QuestionAnswerAdvisor.builder(vectorStore)
                .searchRequest(SearchRequest.builder()
                        .topK(busca.topK())
                        .similarityThreshold(busca.scoreMinimo())
                        .build())
                .promptTemplate(PROMPT_COM_CONTEXTO)
                .build();

        return builder
                .defaultSystem(INSTRUCOES_DO_TUTOR)
                .defaultAdvisors(buscaNaKnowledgeBase, new ContextoObrigatorioAdvisor())
                .build();
    }
}
