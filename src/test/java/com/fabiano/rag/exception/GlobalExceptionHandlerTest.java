package com.fabiano.rag.exception;

import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.controller.TutorController;
import com.fabiano.rag.service.TutorService;
import com.fabiano.rag.support.MeterRegistryTestConfig;
import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.core.exception.SdkServiceException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TutorController.class)
@EnableConfigurationProperties(TutorProperties.class)
@Import(MeterRegistryTestConfig.class)
@TestPropertySource(properties = "tutor.colecoes=cka")
class GlobalExceptionHandlerTest {

    private static final String PERGUNTA_VALIDA = """
            {"pergunta": "O que é um Pod?", "colecao": "cka"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MeterRegistry meterRegistry;

    @MockitoBean
    private TutorService tutorService;

    @Test
    void deveListarCamposInvalidos() throws Exception {
        perguntar("""
                {"pergunta": " ", "colecao": "cka"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Dados inválidos"))
                .andExpect(jsonPath("$.erros[0].campo").value("pergunta"))
                .andExpect(jsonPath("$.erros[0].mensagem").value("Pergunta não pode ser vazia"));

        assertThat(contagem(TipoErro.VALIDACAO)).isEqualTo(1.0);
    }

    @Test
    void deveRecusarJsonMalformadoSemEcoarOConteudo() throws Exception {
        perguntar("{\"pergunta\": \"<script>alert(1)</script>\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Corpo inválido"))
                .andExpect(content().string(not(containsString("<script>"))));

        assertThat(contagem(TipoErro.CORPO_INVALIDO)).isEqualTo(1.0);
    }

    @Test
    void deveDevolver429QuandoBedrockLimitarRequisicoes() throws Exception {
        given(tutorService.responder(any()))
                .willThrow(SdkServiceException.builder().statusCode(429).message("Too many requests").build());

        perguntar(PERGUNTA_VALIDA)
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.title").value("Limite do provedor de IA atingido"));

        assertThat(contagem(TipoErro.LIMITE_PROVEDOR_IA)).isEqualTo(1.0);
    }

    @Test
    void deveDevolver502SemVazarDetalhesDaAws() throws Exception {
        given(tutorService.responder(any()))
                .willThrow(SdkServiceException.builder().statusCode(403)
                        .message("User arn:aws:iam::123456789012:role/x is not authorized").build());

        perguntar(PERGUNTA_VALIDA)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.title").value("Falha no provedor de IA"))
                .andExpect(content().string(not(containsString("arn:aws"))));

        assertThat(contagem(TipoErro.FALHA_PROVEDOR_IA)).isEqualTo(1.0);
    }

    @Test
    void deveDevolver503QuandoNaoConseguirChamarBedrock() throws Exception {
        given(tutorService.responder(any()))
                .willThrow(SdkClientException.create("Unable to load credentials from any of the providers"));

        perguntar(PERGUNTA_VALIDA)
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Provedor de IA indisponível"))
                .andExpect(content().string(not(containsString("credentials"))));

        assertThat(contagem(TipoErro.PROVEDOR_IA_INDISPONIVEL)).isEqualTo(1.0);
    }

    @Test
    void deveDevolver500GenericoParaErroInesperado() throws Exception {
        given(tutorService.responder(any())).willThrow(new IllegalStateException("detalhe interno"));

        perguntar(PERGUNTA_VALIDA)
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Erro interno"))
                .andExpect(content().string(not(containsString("detalhe interno"))));

        assertThat(contagem(TipoErro.INESPERADO)).isEqualTo(1.0);
    }

    private ResultActions perguntar(String corpo) throws Exception {
        return mockMvc.perform(post("/tutor/perguntas")
                .contentType(MediaType.APPLICATION_JSON)
                .content(corpo));
    }

    private double contagem(TipoErro tipo) {
        var contador = meterRegistry.find(GlobalExceptionHandler.METRICA_ERROS).tag("tipo", tipo.getTag()).counter();
        return contador == null ? 0.0 : contador.count();
    }
}
