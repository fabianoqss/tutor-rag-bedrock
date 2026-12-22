package com.fabiano.rag.controller;

import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.domain.model.Importacao;
import com.fabiano.rag.port.ArmazenamentoDeDocumentos;
import com.fabiano.rag.port.ImportacaoDeDocumentos;
import com.fabiano.rag.service.DocumentoService;
import com.fabiano.rag.support.MeterRegistryTestConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import software.amazon.awssdk.services.bedrockagent.model.ConflictException;

import java.time.Instant;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentoController.class)
@EnableConfigurationProperties(TutorProperties.class)
@Import({MeterRegistryTestConfig.class, DocumentoService.class})
class DocumentoControllerTest {

    private static final String ENVIO = "/tutor/colecoes/cka/documentos";
    private static final String ATUAL = "/tutor/importacoes/atual";
    private final MockMultipartFile arquivo = new MockMultipartFile("arquivo", "../../x.pdf",
            "application/pdf", "%PDF-".getBytes());

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ArmazenamentoDeDocumentos armazenamento;

    @MockitoBean
    private ImportacaoDeDocumentos importacao;

    @Test
    void aceitaDocumentoParaImportacao() throws Exception {
        when(importacao.iniciar()).thenReturn("abc");
        mvc.perform(multipart(ENVIO).file(arquivo)).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.colecao").value("cka"))
                .andExpect(jsonPath("$.documento").value("x.pdf"))
                .andExpect(jsonPath("$.importacaoId").value("abc"));
    }

    @Test
    void rejeitaArquivoAusenteOuInvalido() throws Exception {
        mvc.perform(multipart(ENVIO)).andExpect(status().isBadRequest());
        mvc.perform(multipart(ENVIO).file("arquivo", new byte[0])).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Documento inválido"));
        verifyNoInteractions(armazenamento, importacao);
    }

    @Test
    void informaLimiteDoMultipart() throws Exception {
        doThrow(new MaxUploadSizeExceededException(52428800)).when(armazenamento).salvar(any());
        mvc.perform(multipart(ENVIO).file(arquivo)).andExpect(status().is(413))
                .andExpect(jsonPath("$.title").value("Arquivo grande demais"));
        verifyNoInteractions(importacao);
    }

    @Test
    void conflitoNaoExpoeDetalhesDaAws() throws Exception {
        when(importacao.iniciar()).thenThrow(ConflictException.builder().statusCode(409)
                .message("s3://privado/arquivo").build());
        mvc.perform(multipart(ENVIO).file(arquivo)).andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Importação em andamento"))
                .andExpect(content().string(not(containsString("privado"))));
    }

    @Test
    void consultaHistoricoMesmoQuandoVazio() throws Exception {
        when(importacao.consultarAtual()).thenReturn(Optional.empty())
                .thenReturn(Optional.of(new Importacao("abc", "FAILED", Instant.EPOCH, 3, 2, 1)));
        mvc.perform(get(ATUAL)).andExpect(status().isNoContent());
        mvc.perform(get(ATUAL)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("abc"))
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.iniciadaEm").value(Instant.EPOCH.toString()))
                .andExpect(jsonPath("$.documentosAnalisados").value(3))
                .andExpect(jsonPath("$.documentosIndexados").value(2))
                .andExpect(jsonPath("$.documentosComFalha").value(1))
                .andExpect(jsonPath("$.failureReasons").doesNotExist());
    }
}
