package com.fabiano.rag.web;

import com.fabiano.rag.filter.CabecalhosSegurancaFilter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "BEDROCK_GUARDRAIL_ENABLED=false",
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
    void deveServirPaginaInicialComEstruturaSpaECsp() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(content().string(containsString("type=\"module\" src=\"/js/app.js\"")))
                .andExpect(content().string(containsString("id=\"lista-navegacao\"")))
                .andExpect(content().string(containsString("id=\"conteudo-principal\"")))
                .andExpect(content().string(containsString("AWS Bedrock Status")));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/css/style.css",
            "/js/api.js",
            "/js/estado.js",
            "/js/render.js",
            "/js/app.js",
            "/js/componentes/icones.js",
            "/js/componentes/navegacao.js",
            "/js/paginas/pagina-pergunta.js",
            "/js/paginas/pagina-colecoes.js",
            "/js/paginas/pagina-documentos.js",
            "/js/paginas/pagina-historico.js",
            "/js/paginas/pagina-configuracoes.js"
    })
    void deveServirArquivosEstaticosComCsp(String caminho) throws Exception {
        mockMvc.perform(get(caminho))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
    }

    @Test
    void deveExporConfiguracaoComCabecalhosDeSeguranca() throws Exception {
        mockMvc.perform(get("/tutor/configuracao"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(header().string("Content-Security-Policy", CabecalhosSegurancaFilter.CONTENT_SECURITY_POLICY))
                .andExpect(jsonPath("$.modelo").isNotEmpty())
                .andExpect(jsonPath("$.topK").value(4))
                .andExpect(jsonPath("$.scoreMinimo").value(0.7));
    }
}
