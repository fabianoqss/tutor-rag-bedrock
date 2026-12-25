package com.fabiano.rag.adapter.aws;

import com.fabiano.rag.config.GuardrailProperties;
import com.fabiano.rag.domain.enums.AcaoVerificacao;
import com.fabiano.rag.domain.enums.EtapaVerificacao;
import com.fabiano.rag.domain.model.ResultadoVerificacao;
import com.fabiano.rag.port.VerificacaoDeConteudo;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailResponse;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailAction;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailAssessment;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentSource;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailOutputContent;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public class GuardrailBedrock implements VerificacaoDeConteudo {

    private static final Logger log = LoggerFactory.getLogger(GuardrailBedrock.class);

    private final BedrockRuntimeClient cliente;
    private final GuardrailProperties config;
    private final MeterRegistry metricas;

    public GuardrailBedrock(BedrockRuntimeClient cliente, GuardrailProperties config, MeterRegistry metricas) {
        this.cliente = cliente;
        this.config = config;
        this.metricas = metricas;
    }

    @Override
    public ResultadoVerificacao verificar(String texto, EtapaVerificacao etapa) {
        var origem = switch (etapa) {
            case ENTRADA -> GuardrailContentSource.INPUT;
            case SAIDA -> GuardrailContentSource.OUTPUT;
        };
        var pedido = ApplyGuardrailRequest.builder()
                .guardrailIdentifier(config.id())
                .guardrailVersion(config.versao())
                .source(origem)
                .content(GuardrailContentBlock.builder().text(bloco -> bloco.text(texto)).build())
                .build();

        String fase = etapa.name().toLowerCase(Locale.ROOT);
        var resposta = metricas.timer("tutor.guardrail.latencia", "etapa", fase)
                .record(() -> cliente.applyGuardrail(pedido));
        if (resposta.action() == GuardrailAction.NONE) {
            return new ResultadoVerificacao(AcaoVerificacao.PERMITIDO, texto, List.of());
        }
        var resultado = interpretar(resposta);
        String acao = resultado.acao().name().toLowerCase(Locale.ROOT);
        resultado.politicas().forEach(politica -> metricas.counter("tutor.guardrail.intervencoes",
                "etapa", fase, "acao", acao, "politica", politica).increment());
        log.info("Intervenção do guardrail: acao={} politicas={}", acao, resultado.politicas());
        return resultado;
    }

    private ResultadoVerificacao interpretar(ApplyGuardrailResponse resposta) {
        var avaliacao = new Avaliacao();
        resposta.assessments().forEach(avaliacao::incluir);
        if (resposta.action() == GuardrailAction.GUARDRAIL_INTERVENED && avaliacao.somenteMascara()) {
            String tratado = resposta.outputs().stream().map(GuardrailOutputContent::text)
                    .collect(Collectors.joining());
            if (!tratado.isBlank()) {
                return new ResultadoVerificacao(AcaoVerificacao.MASCARADO, tratado, List.copyOf(avaliacao.politicas));
            }
        }
        var politicas = avaliacao.politicas.isEmpty() ? List.of("outra") : List.copyOf(avaliacao.politicas);
        return new ResultadoVerificacao(AcaoVerificacao.BLOQUEADO, "", politicas);
    }

    private static final class Avaliacao {
        private final Set<String> politicas = new LinkedHashSet<>();
        private boolean bloqueio;

        private void incluir(GuardrailAssessment item) {
            if (item.contentPolicy() != null) {
                item.contentPolicy().filters().forEach(f -> registrar("content", f.actionAsString()));
            }
            if (item.topicPolicy() != null) {
                item.topicPolicy().topics().forEach(t -> registrar("topic", t.actionAsString()));
            }
            if (item.sensitiveInformationPolicy() != null) {
                var dados = item.sensitiveInformationPolicy();
                dados.piiEntities().forEach(p -> registrar("pii", p.actionAsString()));
                dados.regexes().forEach(r -> registrar("regex", r.actionAsString()));
            }
            if (item.wordPolicy() != null) {
                item.wordPolicy().customWords().forEach(p -> registrar("word", p.actionAsString()));
                item.wordPolicy().managedWordLists().forEach(p -> registrar("word", p.actionAsString()));
            }
        }

        private void registrar(String politica, String acao) {
            if (!"NONE".equals(acao)) {
                politicas.add(politica);
                bloqueio |= !"ANONYMIZED".equals(acao);
            }
        }

        private boolean somenteMascara() {
            return !bloqueio && !politicas.isEmpty();
        }
    }
}
