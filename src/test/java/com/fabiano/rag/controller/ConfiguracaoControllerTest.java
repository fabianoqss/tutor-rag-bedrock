package com.fabiano.rag.controller;

import com.fabiano.rag.config.BuscaProperties;
import com.fabiano.rag.support.MeterRegistryTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.ai.model.bedrock.converse.autoconfigure.BedrockConverseProxyChatProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ConfiguracaoController.class)
@EnableConfigurationProperties({BuscaProperties.class, BedrockConverseProxyChatProperties.class})
@Import(MeterRegistryTestConfig.class)
@TestPropertySource(properties = {
        "spring.ai.bedrock.converse.chat.model=us.amazon.nova-micro-v1:0",
        "tutor.busca.top-k=6",
        "tutor.busca.score-minimo=0.65"
})
class ConfiguracaoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveRetornarConfiguracaoNaoSensivelDoTutor() throws Exception {
        mockMvc.perform(get("/tutor/configuracao"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.modelo").value("us.amazon.nova-micro-v1:0"))
                .andExpect(jsonPath("$.topK").value(6))
                .andExpect(jsonPath("$.scoreMinimo").value(0.65))
                .andExpect(jsonPath("$.length()").value(3));
    }
}
