package com.fabiano.rag.advisor;

import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;

import java.util.List;
import java.util.Map;

public final class RespostaGuardrail {

    public static final String BLOQUEADA = "tutor.guardrail.bloqueada";

    public static final String ENTRADA_MASCARADA = "tutor.guardrail.entradaMascarada";

    private RespostaGuardrail() {
    }

    static ChatClientResponse bloquear(Map<String, Object> contexto, String mensagem) {
        return ChatClientResponse.builder().context(contexto).context(BLOQUEADA, true)
                .chatResponse(criar(mensagem)).build();
    }

    static ChatResponse criar(String texto) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(texto))));
    }
}
