package com.fabiano.rag.controller;

import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.dto.request.PerguntaRequestDTO;
import com.fabiano.rag.dto.response.FonteResponseDTO;
import com.fabiano.rag.dto.response.RespostaResponseDTO;
import com.fabiano.rag.service.TutorService;
import com.fabiano.rag.support.MeterRegistryTestConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TutorController.class)
@EnableConfigurationProperties(TutorProperties.class)
@Import(MeterRegistryTestConfig.class)
@TestPropertySource(properties = "tutor.colecoes=cka,artigos-ml")
class TutorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TutorService tutorService;

    @Test
    void deveResponderPerguntaComFontes() throws Exception {
        var pergunta = new PerguntaRequestDTO("O que é atenção em transformers?", "artigos-ml");
        given(tutorService.responder(pergunta))
                .willReturn(new RespostaResponseDTO("Mecanismo que pondera tokens.", List.of(new FonteResponseDTO("attention.pdf", 3)), false, false));

        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": "O que é atenção em transformers?", "colecao": "artigos-ml"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resposta").value("Mecanismo que pondera tokens."))
                .andExpect(jsonPath("$.fontes[0].documento").value("attention.pdf"))
                .andExpect(jsonPath("$.fontes[0].pagina").value(3));
    }

    @Test
    void deveIndicarBloqueioSemFontes() throws Exception {
        given(tutorService.responder(new PerguntaRequestDTO("teste", "cka")))
                .willReturn(new RespostaResponseDTO("Bloqueada", List.of(new FonteResponseDTO("livro", 1)), true, false));
        mockMvc.perform(post("/tutor/perguntas").contentType(MediaType.APPLICATION_JSON).content("""
                {"pergunta":"teste","colecao":"cka"}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueada").value(true))
                .andExpect(jsonPath("$.fontes").isEmpty());
    }

    @Test
    void deveRejeitarPerguntaVazia() throws Exception {
        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": " ", "colecao": "cka"}
                                """))
                .andExpect(status().isBadRequest());

        then(tutorService).shouldHaveNoInteractions();
    }

    @Test
    void deveRejeitarPerguntaSemColecao() throws Exception {
        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": "O que é um Pod?"}
                                """))
                .andExpect(status().isBadRequest());

        then(tutorService).shouldHaveNoInteractions();
    }

    @ParameterizedTest
    @ValueSource(strings = {"pmle", "CKA", "artigos_ml"})
    void deveRejeitarColecaoNaoConfigurada(String colecao) throws Exception {
        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": "O que é um Pod?", "colecao": "%s"}
                                """.formatted(colecao)))
                .andExpect(status().isBadRequest());

        then(tutorService).shouldHaveNoInteractions();
    }
}
