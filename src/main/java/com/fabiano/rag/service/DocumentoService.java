package com.fabiano.rag.service;

import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.domain.model.Documento;
import com.fabiano.rag.domain.model.Envio;
import com.fabiano.rag.domain.model.Importacao;
import com.fabiano.rag.exception.DocumentoInvalidoException;
import com.fabiano.rag.port.ArmazenamentoDeDocumentos;
import com.fabiano.rag.port.ImportacaoDeDocumentos;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class DocumentoService {

    private static final Logger log = LoggerFactory.getLogger(DocumentoService.class);
    private static final long TAMANHO_MAXIMO = 50L * 1024 * 1024;
    private static final Set<String> EXTENSOES = Set.of("pdf", "md", "txt");
    private static final byte[] ASSINATURA_PDF = "%PDF-".getBytes(StandardCharsets.US_ASCII);

    private final TutorProperties tutor;
    private final ArmazenamentoDeDocumentos armazenamento;
    private final ImportacaoDeDocumentos importacao;
    private final MeterRegistry metricas;

    public DocumentoService(TutorProperties tutor, ArmazenamentoDeDocumentos armazenamento,
                            ImportacaoDeDocumentos importacao, MeterRegistry metricas) {
        this.tutor = tutor;
        this.armazenamento = armazenamento;
        this.importacao = importacao;
        this.metricas = metricas;
    }

    public Envio enviar(Documento entrada) {
        String colecao = entrada.colecao();
        if (colecao == null || !tutor.possuiColecao(colecao)) {
            throw new DocumentoInvalidoException("Coleção não configurada.");
        }
        if (entrada.tamanho() <= 0 || entrada.tamanho() > TAMANHO_MAXIMO) {
            throw new DocumentoInvalidoException("Envie um arquivo não vazio de até 50 MB.");
        }
        String nome = sanitizar(entrada.nome());
        String extensao = nome.substring(nome.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSOES.contains(extensao)) {
            throw new DocumentoInvalidoException("Use PDF, MD ou TXT.");
        }
        if ("pdf".equals(extensao)) {
            validarPdf(entrada.conteudo());
        }

        armazenamento.salvar(new Documento(colecao, nome, entrada.tamanho(), entrada.conteudo()));
        metricas.counter("tutor.documentos.enviados", "colecao", colecao, "extensao", extensao).increment();
        log.atInfo().addKeyValue("colecao", colecao).addKeyValue("documento", nome)
                .addKeyValue("tamanho", entrada.tamanho()).log("Documento armazenado");

        String id = importacao.iniciar();
        metricas.counter("tutor.importacoes.iniciadas").increment();
        return new Envio(colecao, nome, id);
    }

    public Optional<Importacao> consultarAtual() {
        return importacao.consultarAtual();
    }

    private String sanitizar(String original) {
        if (original == null) {
            throw new DocumentoInvalidoException("Nome ausente.");
        }
        int separador = Math.max(original.lastIndexOf('/'), original.lastIndexOf('\\'));
        String nome = original.substring(separador + 1)
                .replaceFirst("^\\.+", "")
                .replaceAll("\\.{2,}", "-")
                .replaceAll("[^A-Za-z0-9._-]", "-");
        if (nome.length() > 200 || nome.lastIndexOf('.') < 1) {
            throw new DocumentoInvalidoException("Use um nome com extensão e até 200 caracteres.");
        }
        return nome;
    }

    private void validarPdf(Documento.Conteudo conteudo) {
        try (var fluxo = conteudo.abrir()) {
            if (!Arrays.equals(ASSINATURA_PDF, fluxo.readNBytes(ASSINATURA_PDF.length))) {
                throw new DocumentoInvalidoException("Assinatura PDF inválida.");
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }
}
