package com.fabiano.rag.config;

import org.junit.jupiter.api.Test;
import org.springframework.ai.model.bedrock.converse.autoconfigure.BedrockConverseProxyChatProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "BEDROCK_GUARDRAIL_ENABLED=false",
        "BEDROCK_KNOWLEDGE_BASE_ID=test-kb",
        "BEDROCK_DATA_SOURCE_ID=test-source",
        "TUTOR_DOCUMENTOS_BUCKET=test-bucket"
})
class ProtecaoMinimaConfigTest {

    @Autowired
    private ServerProperties serverProperties;

    @Autowired
    private BedrockConverseProxyChatProperties chatProperties;

    @Test
    void deveEscutarApenasNaMaquinaLocalPorPadrao() {
        assertThat(serverProperties.getAddress().getHostAddress()).isEqualTo("127.0.0.1");
    }

    @Test
    void deveLimitarTamanhoECriatividadeDaRespostaPorPadrao() {
        assertThat(chatProperties.getMaxTokens()).isEqualTo(1024);
        assertThat(chatProperties.getTemperature()).isEqualTo(0.1);
    }
}
