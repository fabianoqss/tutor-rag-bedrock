package com.fabiano.rag.controller;

import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.support.MeterRegistryTestConfig;
import org.junit.jupiter.api.Test;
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

@WebMvcTest(ColecaoController.class)
@EnableConfigurationProperties(TutorProperties.class)
@Import(MeterRegistryTestConfig.class)
@TestPropertySource(properties = "tutor.colecoes=spring-boot,cka,artigos-ml")
class ColecaoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveListarColecoesEmOrdemAlfabetica() throws Exception {
        mockMvc.perform(get("/tutor/colecoes"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0]").value("artigos-ml"))
                .andExpect(jsonPath("$[1]").value("cka"))
                .andExpect(jsonPath("$[2]").value("spring-boot"));
    }
}
