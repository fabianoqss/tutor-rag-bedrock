package com.fabiano.rag.service;

import com.fabiano.rag.dto.request.PerguntaRequestDTO;
import com.fabiano.rag.dto.response.RespostaResponseDTO;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TutorService {

    private final ChatClient chatClient;

    public TutorService(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public RespostaResponseDTO responder(PerguntaRequestDTO dto) {
        String resposta = chatClient.prompt()
                .user(dto.pergunta())
                .call()
                .content();

        return new RespostaResponseDTO(resposta, List.of());
    }
}
