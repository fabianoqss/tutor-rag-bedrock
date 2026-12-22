package com.fabiano.rag.service;

import com.fabiano.rag.config.TutorProperties;
import com.fabiano.rag.domain.model.Documento;
import com.fabiano.rag.domain.model.Envio;
import com.fabiano.rag.domain.model.Importacao;
import com.fabiano.rag.exception.DocumentoInvalidoException;
import com.fabiano.rag.port.ImportacaoDeDocumentos;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentoServiceTest {

    private final List<Documento> salvos = new ArrayList<>();
    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private int iniciadas;
    private final DocumentoService servico = new DocumentoService(new TutorProperties(Set.of("cka")),
            salvos::add, new ImportacaoDeDocumentos() {
                public String iniciar() {
                    iniciadas++;
                    return "job";
                }

                public Optional<Importacao> consultarAtual() {
                    return Optional.empty();
                }
            }, metricas);

    @ParameterizedTest
    @CsvSource({"../../x.pdf,x.pdf", "C:\\tmp\\.a b..c.PDF,a-b-c.PDF", "a.md,a.md", "a.txt,a.txt"})
    void salvaSomenteNomeSeguro(String original, String esperado) {
        var arquivo = new Documento("cka", original, 5, () -> new ByteArrayInputStream("%PDF-".getBytes()));
        assertThat(servico.enviar(arquivo)).isEqualTo(new Envio("cka", esperado, "job"));
        assertThat(salvos).extracting(Documento::nome).containsExactly(esperado);
        assertThat(iniciadas).isOne();
        assertThat(metricas.get("tutor.documentos.enviados").tag("colecao", "cka").counter().count()).isOne();
        assertThat(metricas.get("tutor.importacoes.iniciadas").counter().count()).isOne();
    }

    @ParameterizedTest
    @CsvSource({"cka,x.exe,1", "cka,x.pdf,1", "cka,x.md,0", "outra,x.txt,1", "cka,x.txt,52428801",
            "cka,.pdf,1", "cka,pdf,1", "cka,,1"})
    void rejeitaAntesDeSalvar(String colecao, String nome, long tamanho) {
        rejeitar(new Documento(colecao, nome, tamanho, () -> new ByteArrayInputStream(new byte[]{1})));
    }

    @Test
    void rejeitaNomeLongoSemCriarColisaoPorTruncamento() {
        rejeitar(new Documento("cka", "a".repeat(197) + ".txt", 1, null));
    }

    private void rejeitar(Documento documento) {
        assertThatThrownBy(() -> servico.enviar(documento)).isInstanceOf(DocumentoInvalidoException.class);
        assertThat(salvos).isEmpty();
        assertThat(iniciadas).isZero();
    }
}
