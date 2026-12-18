package com.fabiano.rag.domain.enums;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class CertificacaoTest {

    @ParameterizedTest
    @EnumSource(Certificacao.class)
    void deveConverterCodigoParaCertificacao(Certificacao certificacao) {
        assertThat(Certificacao.fromCodigo(certificacao.getCodigo())).isEqualTo(certificacao);
    }

    @ParameterizedTest
    @ValueSource(strings = {"AWS-GENAI", "Aws-GenAI"})
    void deveIgnorarMaiusculasNoCodigo(String codigo) {
        assertThat(Certificacao.fromCodigo(codigo)).isEqualTo(Certificacao.AWS_GENAI);
    }

    @ParameterizedTest
    @ValueSource(strings = {"aws_genai", "inexistente", ""})
    void deveRejeitarCodigoDesconhecido(String codigo) {
        assertThatIllegalArgumentException().isThrownBy(() -> Certificacao.fromCodigo(codigo));
    }
}
