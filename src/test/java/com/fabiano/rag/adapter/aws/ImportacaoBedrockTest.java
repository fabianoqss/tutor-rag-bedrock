package com.fabiano.rag.adapter.aws;

import com.fabiano.rag.config.DocumentosProperties;
import com.fabiano.rag.domain.model.Importacao;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import software.amazon.awssdk.services.bedrockagent.BedrockAgentClient;
import software.amazon.awssdk.services.bedrockagent.model.IngestionJobSortByAttribute;
import software.amazon.awssdk.services.bedrockagent.model.IngestionJobSummary;
import software.amazon.awssdk.services.bedrockagent.model.ListIngestionJobsRequest;
import software.amazon.awssdk.services.bedrockagent.model.ListIngestionJobsResponse;
import software.amazon.awssdk.services.bedrockagent.model.SortOrder;
import software.amazon.awssdk.services.bedrockagent.model.StartIngestionJobRequest;
import software.amazon.awssdk.services.bedrockagent.model.StartIngestionJobResponse;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ImportacaoBedrockTest {

    private final BedrockAgentClient cliente = mock(BedrockAgentClient.class);
    private final ImportacaoBedrock adaptador = new ImportacaoBedrock(cliente,
            new DocumentosProperties("teste", "kb", "fonte"));

    @Test
    void iniciaNaFonteConfigurada() {
        when(cliente.startIngestionJob(any(StartIngestionJobRequest.class))).thenReturn(
                StartIngestionJobResponse.builder().ingestionJob(job -> job.ingestionJobId("abc")).build());
        assertThat(adaptador.iniciar()).isEqualTo("abc");
        var pedido = ArgumentCaptor.forClass(StartIngestionJobRequest.class);
        verify(cliente).startIngestionJob(pedido.capture());
        assertThat(pedido.getValue().knowledgeBaseId()).isEqualTo("kb");
        assertThat(pedido.getValue().dataSourceId()).isEqualTo("fonte");
    }

    @Test
    void consultaUltimaImportacaoSomandoNovosEModificados() {
        var resumo = IngestionJobSummary.builder().ingestionJobId("abc").status("COMPLETE").startedAt(Instant.EPOCH)
                .statistics(dados -> dados.numberOfDocumentsScanned(6L).numberOfNewDocumentsIndexed(2L)
                        .numberOfModifiedDocumentsIndexed(3L).numberOfDocumentsFailed(1L)).build();
        when(cliente.listIngestionJobs(any(ListIngestionJobsRequest.class)))
                .thenReturn(ListIngestionJobsResponse.builder().ingestionJobSummaries(resumo).build());
        assertThat(adaptador.consultarAtual()).contains(new Importacao("abc", "COMPLETE", Instant.EPOCH, 6, 5, 1));
        var pedido = ArgumentCaptor.forClass(ListIngestionJobsRequest.class);
        verify(cliente).listIngestionJobs(pedido.capture());
        assertThat(pedido.getValue().maxResults()).isOne();
        assertThat(pedido.getValue().sortBy().attribute()).isEqualTo(IngestionJobSortByAttribute.STARTED_AT);
        assertThat(pedido.getValue().sortBy().order()).isEqualTo(SortOrder.DESCENDING);
    }

    @Test
    void aceitaHistoricoVazioEEstatisticasPendentes() {
        var resumo = IngestionJobSummary.builder().ingestionJobId("abc").status("STARTING").startedAt(Instant.EPOCH).build();
        when(cliente.listIngestionJobs(any(ListIngestionJobsRequest.class)))
                .thenReturn(ListIngestionJobsResponse.builder().build())
                .thenReturn(ListIngestionJobsResponse.builder().ingestionJobSummaries(resumo).build());
        assertThat(adaptador.consultarAtual()).isEmpty();
        assertThat(adaptador.consultarAtual()).contains(new Importacao("abc", "STARTING", Instant.EPOCH, 0, 0, 0));
    }
}
