package com.fabiano.rag.adapter.aws;

import com.fabiano.rag.config.DocumentosProperties;
import com.fabiano.rag.domain.model.Importacao;
import com.fabiano.rag.port.ImportacaoDeDocumentos;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.bedrockagent.BedrockAgentClient;
import software.amazon.awssdk.services.bedrockagent.model.IngestionJobSortByAttribute;
import software.amazon.awssdk.services.bedrockagent.model.IngestionJobStatistics;
import software.amazon.awssdk.services.bedrockagent.model.IngestionJobSummary;
import software.amazon.awssdk.services.bedrockagent.model.ListIngestionJobsRequest;
import software.amazon.awssdk.services.bedrockagent.model.SortOrder;
import software.amazon.awssdk.services.bedrockagent.model.StartIngestionJobRequest;

import java.util.Optional;

@Component
public class ImportacaoBedrock implements ImportacaoDeDocumentos {

    private final BedrockAgentClient cliente;
    private final DocumentosProperties config;

    public ImportacaoBedrock(BedrockAgentClient cliente, DocumentosProperties config) {
        this.cliente = cliente;
        this.config = config;
    }

    @Override
    public String iniciar() {
        var pedido = StartIngestionJobRequest.builder()
                .knowledgeBaseId(config.knowledgeBaseId())
                .dataSourceId(config.dataSourceId())
                .build();
        return cliente.startIngestionJob(pedido).ingestionJob().ingestionJobId();
    }

    @Override
    public Optional<Importacao> consultarAtual() {
        var pedido = ListIngestionJobsRequest.builder()
                .knowledgeBaseId(config.knowledgeBaseId())
                .dataSourceId(config.dataSourceId())
                .sortBy(ordem -> ordem.attribute(IngestionJobSortByAttribute.STARTED_AT).order(SortOrder.DESCENDING))
                .maxResults(1)
                .build();
        return cliente.listIngestionJobs(pedido).ingestionJobSummaries().stream().findFirst().map(this::converter);
    }

    private Importacao converter(IngestionJobSummary resumo) {
        var dados = Optional.ofNullable(resumo.statistics()).orElseGet(() -> IngestionJobStatistics.builder().build());
        return new Importacao(resumo.ingestionJobId(), resumo.statusAsString(), resumo.startedAt(),
                quantidade(dados.numberOfDocumentsScanned()),
                quantidade(dados.numberOfNewDocumentsIndexed()) + quantidade(dados.numberOfModifiedDocumentsIndexed()),
                quantidade(dados.numberOfDocumentsFailed()));
    }

    private long quantidade(Long valor) {
        return valor == null ? 0 : valor;
    }
}
