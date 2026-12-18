package com.fabiano.rag.controller;

import com.fabiano.rag.domain.enums.Certificacao;
import com.fabiano.rag.dto.request.PerguntaRequestDTO;
import com.fabiano.rag.dto.response.RespostaResponseDTO;
import com.fabiano.rag.service.TutorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TutorController.class)
class TutorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TutorService tutorService;

    @Test
    void deveResponderPerguntaComFontes() throws Exception {
        var pergunta = new PerguntaRequestDTO("O que é um Pod?", Certificacao.CKA);
        given(tutorService.responder(pergunta))
                .willReturn(new RespostaResponseDTO("Menor unidade implantável.", List.of("cka/pods.md")));

        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": "O que é um Pod?", "cert": "cka"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resposta").value("Menor unidade implantável."))
                .andExpect(jsonPath("$.fontes[0]").value("cka/pods.md"));
    }

    @Test
    void deveRejeitarPerguntaVazia() throws Exception {
        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": " ", "cert": "cka"}
                                """))
                .andExpect(status().isBadRequest());

        then(tutorService).shouldHaveNoInteractions();
    }

    @Test
    void deveRejeitarPerguntaSemCertificacao() throws Exception {
        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": "O que é um Pod?"}
                                """))
                .andExpect(status().isBadRequest());

        then(tutorService).shouldHaveNoInteractions();
    }

    @Test
    void deveRejeitarCertificacaoDesconhecida() throws Exception {
        mockMvc.perform(post("/tutor/perguntas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"pergunta": "O que é um Pod?", "cert": "aws_genai"}
                                """))
                .andExpect(status().isBadRequest());

        then(tutorService).shouldHaveNoInteractions();
    }
}
