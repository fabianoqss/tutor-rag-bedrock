package com.fabiano.rag.adapter.aws;

import com.fabiano.rag.config.GuardrailProperties;
import com.fabiano.rag.domain.enums.AcaoVerificacao;
import com.fabiano.rag.domain.enums.EtapaVerificacao;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ApplyGuardrailResponse;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailAssessment;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailContentSource;
import software.amazon.awssdk.services.bedrockruntime.model.GuardrailOutputContent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GuardrailBedrockTest {

    private final BedrockRuntimeClient cliente = mock(BedrockRuntimeClient.class);
    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private final GuardrailBedrock guardrail = new GuardrailBedrock(cliente,
            new GuardrailProperties(true, "teste", "1"), metricas);

    @Test
    void preservaTextoPermitido() {
        when(cliente.applyGuardrail(any(ApplyGuardrailRequest.class))).thenAnswer(chamada -> {
            ApplyGuardrailRequest pedido = chamada.getArgument(0);
            assertThat(pedido.source()).isEqualTo(GuardrailContentSource.INPUT);
            assertThat(pedido.content().getFirst().text().text()).isEqualTo("oi");
            assertThat(pedido.guardrailVersion()).isEqualTo("1");
            assertThat(pedido.guardrailIdentifier()).isEqualTo("teste");
            return ApplyGuardrailResponse.builder().action("NONE").build();
        });
        var resultado = guardrail.verificar("oi", EtapaVerificacao.ENTRADA);
        assertThat(resultado.acao()).isEqualTo(AcaoVerificacao.PERMITIDO);
        assertThat(resultado.textoTratado()).isEqualTo("oi");
    }

    @Test
    void usaSomenteSaidaMascarada() {
        var dados = GuardrailAssessment.builder().sensitiveInformationPolicy(p -> p
                .piiEntities(e -> e.action("ANONYMIZED")).regexes(r -> r.action("ANONYMIZED"))).build();
        intervir(dados, "{EMAIL}");
        var resultado = guardrail.verificar("original", EtapaVerificacao.SAIDA);
        assertThat(resultado.acao()).isEqualTo(AcaoVerificacao.MASCARADO);
        assertThat(resultado.textoTratado()).isEqualTo("{EMAIL}");
        assertThat(resultado.politicas()).containsExactly("pii", "regex");
        assertThat(metricas.get("tutor.guardrail.intervencoes")
                .tags("etapa", "saida", "acao", "mascarado", "politica", "pii").counter().count()).isOne();
    }

    @Test
    void bloqueioPrevaleceSobreMascara() {
        intervir(GuardrailAssessment.builder()
                .contentPolicy(p -> p.filters(f -> f.action("BLOCKED")))
                .topicPolicy(p -> p.topics(t -> t.action("BLOCKED")))
                .wordPolicy(p -> p.managedWordLists(w -> w.action("BLOCKED")))
                .sensitiveInformationPolicy(p -> p.piiEntities(e -> e.action("ANONYMIZED"))).build(), "blocked");
        var resultado = guardrail.verificar("original", EtapaVerificacao.ENTRADA);
        assertThat(resultado.acao()).isEqualTo(AcaoVerificacao.BLOQUEADO);
        assertThat(resultado.textoTratado()).isEmpty();
        assertThat(resultado.politicas()).containsExactlyInAnyOrder("content", "topic", "word", "pii");
    }

    @Test
    void bloqueiaQuandoFaltaTextoMascarado() {
        intervir(GuardrailAssessment.builder().sensitiveInformationPolicy(p ->
                p.regexes(r -> r.action("ANONYMIZED"))).build(), "");
        assertThat(guardrail.verificar("original", EtapaVerificacao.SAIDA).acao())
                .isEqualTo(AcaoVerificacao.BLOQUEADO);
    }

    @Test
    void propagaFalhaERegistraLatencia() {
        when(cliente.applyGuardrail(any(ApplyGuardrailRequest.class))).thenThrow(SdkClientException.create("erro"));
        assertThatThrownBy(() -> guardrail.verificar("original", EtapaVerificacao.SAIDA))
                .isInstanceOf(SdkClientException.class);
        assertThat(metricas.get("tutor.guardrail.latencia").tag("etapa", "saida").timer().count()).isOne();
    }

    private void intervir(GuardrailAssessment avaliacao, String texto) {
        when(cliente.applyGuardrail(any(ApplyGuardrailRequest.class))).thenReturn(ApplyGuardrailResponse.builder()
                .action("GUARDRAIL_INTERVENED").assessments(avaliacao)
                .outputs(GuardrailOutputContent.builder().text(texto).build()).build());
    }
}
