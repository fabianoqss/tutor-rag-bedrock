package com.fabiano.rag.web;

import com.fabiano.rag.filter.CabecalhosSegurancaFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "BEDROCK_KNOWLEDGE_BASE_ID=test-kb",
        "BEDROCK_DATA_SOURCE_ID=test-source",
        "TUTOR_DOCUMENTOS_BUCKET=test-bucket"
})
@AutoConfigureMockMvc
class InterfaceWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void deveServirRaizComCabecalhosDeSeguranca() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"))
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void deveServirPaginaInicialComModulosECsp() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(content().string(containsString("type=\"module\" src=\"/js/app.js\"")))
                .andExpect(content().string(containsString("id=\"secao-upload\"")));
    }

    @Test
    void deveServirArquivosEstaticosDeEstiloEScriptComCsp() throws Exception {
        mockMvc.perform(get("/css/style.css"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY));

        mockMvc.perform(get("/js/api.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY));

        mockMvc.perform(get("/js/render.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY));

        mockMvc.perform(get("/js/app.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY));
    }
}
