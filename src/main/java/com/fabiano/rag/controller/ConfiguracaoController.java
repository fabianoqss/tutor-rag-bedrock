package com.fabiano.rag.controller;

import com.fabiano.rag.config.BuscaProperties;
import com.fabiano.rag.dto.response.ConfiguracaoResponseDTO;
import org.springframework.ai.model.bedrock.converse.autoconfigure.BedrockConverseProxyChatProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tutor")
public class ConfiguracaoController {

    private final BedrockConverseProxyChatProperties chatProperties;
    private final BuscaProperties buscaProperties;

    public ConfiguracaoController(
            BedrockConverseProxyChatProperties chatProperties,
            BuscaProperties buscaProperties
    ) {
        this.chatProperties = chatProperties;
        this.buscaProperties = buscaProperties;
    }

    @GetMapping("/configuracao")
    public ConfiguracaoResponseDTO consultar() {
        return new ConfiguracaoResponseDTO(
                chatProperties.getModel(),
                buscaProperties.topK(),
                buscaProperties.scoreMinimo()
        );
    }
}
