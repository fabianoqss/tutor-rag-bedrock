package com.fabiano.rag.advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.CallAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.Collection;
import java.util.List;

public class ContextoObrigatorioAdvisor implements CallAdvisor {

    public static final String RESPOSTA_SEM_CONTEXTO =
            "Não encontrei essa informação nos documentos desta coleção.";

    public static final int ORDEM = 10;

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        if (possuiDocumentos(request.context().get(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS))) {
            return chain.nextCall(request);
        }

        var resposta = new ChatResponse(List.of(new Generation(new AssistantMessage(RESPOSTA_SEM_CONTEXTO))));
        return ChatClientResponse.builder()
                .chatResponse(resposta)
                .context(request.context())
                .build();
    }

    private boolean possuiDocumentos(Object documentos) {
        return documentos instanceof Collection<?> colecao && !colecao.isEmpty();
    }

    @Override
    public String getName() {
        return getClass().getSimpleName();
    }

    @Override
    public int getOrder() {
        return ORDEM;
    }
}
