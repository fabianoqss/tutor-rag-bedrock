package com.fabiano.rag.adapter.aws;

import com.fabiano.rag.config.DocumentosProperties;
import com.fabiano.rag.domain.model.Documento;
import com.fabiano.rag.port.ArmazenamentoDeDocumentos;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.ContentStreamProvider;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Map;

@Component
public class ArmazenamentoS3 implements ArmazenamentoDeDocumentos {

    private final S3Client s3;
    private final DocumentosProperties config;
    private final ObjectMapper json;

    public ArmazenamentoS3(S3Client s3, DocumentosProperties config, ObjectMapper json) {
        this.s3 = s3;
        this.config = config;
        this.json = json;
    }

    @Override
    public void salvar(Documento documento) {
        String chave = documento.colecao() + "/" + documento.nome();
        var atributos = Map.of("metadataAttributes", Map.of("colecao", documento.colecao()));
        byte[] metadados = json.writeValueAsBytes(atributos);
        enviar(chave + ".metadata.json", "application/json", RequestBody.fromBytes(metadados));

        var fluxo = ContentStreamProvider.fromInputStreamSupplier(() -> {
            try {
                return documento.conteudo().abrir();
            } catch (IOException ex) {
                throw new UncheckedIOException(ex);
            }
        });
        String tipo = "application/octet-stream";
        enviar(chave, tipo, RequestBody.fromContentProvider(fluxo, documento.tamanho(), tipo));
    }

    private void enviar(String chave, String tipo, RequestBody corpo) {
        var pedido = PutObjectRequest.builder().bucket(config.bucket()).key(chave).contentType(tipo).build();
        s3.putObject(pedido, corpo);
    }
}
