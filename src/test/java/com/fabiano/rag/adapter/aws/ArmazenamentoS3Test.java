package com.fabiano.rag.adapter.aws;

import com.fabiano.rag.config.DocumentosProperties;
import com.fabiano.rag.domain.model.Documento;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class ArmazenamentoS3Test {

    @Test
    void enviaMetadadosSimplesAntesDoDocumentoNaMesmaColecao() throws IOException {
        var s3 = mock(S3Client.class);
        var config = new DocumentosProperties("teste", "kb", "fonte");
        var json = JsonMapper.builder().build();
        byte[] dados = {1, 2, 3};
        new ArmazenamentoS3(s3, config, json).salvar(new Documento("cka", "a.md", dados.length,
                () -> new ByteArrayInputStream(dados)));

        var pedidos = ArgumentCaptor.forClass(PutObjectRequest.class);
        var corpos = ArgumentCaptor.forClass(RequestBody.class);
        verify(s3, times(2)).putObject(pedidos.capture(), corpos.capture());
        assertThat(pedidos.getAllValues()).extracting(PutObjectRequest::bucket).containsOnly("teste");
        assertThat(pedidos.getAllValues()).extracting(PutObjectRequest::key)
                .containsExactly("cka/a.md.metadata.json", "cka/a.md");
        try (var metadados = corpos.getAllValues().getFirst().contentStreamProvider().newStream();
             var documento = corpos.getValue().contentStreamProvider().newStream()) {
            assertThat(json.readTree(metadados)).isEqualTo(json.readTree("""
                    {"metadataAttributes":{"colecao":"cka"}}
                    """));
            assertThat(documento.readAllBytes()).isEqualTo(dados);
        }
    }
}
