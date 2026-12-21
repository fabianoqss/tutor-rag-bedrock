package com.fabiano.rag.filter;

import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.controller.ColecaoController;
import com.fabiano.rag.support.MeterRegistryTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ColecaoController.class)
@EnableConfigurationProperties(TutorProperties.class)
@Import({CabecalhosSegurancaFilter.class, MeterRegistryTestConfig.class})
@TestPropertySource(properties = "tutor.colecoes=cka")
class CabecalhosSegurancaFilterTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveAdicionarCabecalhosDeSegurancaEmRespostaComSucesso() throws Exception {
        mockMvc.perform(get("/tutor/colecoes"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void deveAdicionarCabecalhosDeSegurancaEmRespostaDeErro() throws Exception {
        mockMvc.perform(get("/rota-inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }
}
