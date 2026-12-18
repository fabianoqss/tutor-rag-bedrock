package com.fabiano.rag.validation;

import com.fabiano.rag.config.TutorProperties;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class ColecaoPermitidaValidatorTest {

    private final ColecaoPermitidaValidator validator =
            new ColecaoPermitidaValidator(new TutorProperties(Set.of("cka", "artigos-ml")));

    @ParameterizedTest
    @ValueSource(strings = {"cka", "artigos-ml"})
    void deveAceitarColecaoConfigurada(String colecao) {
        assertThat(validator.isValid(colecao, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"pmle", "CKA", "", "artigos_ml"})
    void deveRejeitarColecaoNaoConfigurada(String colecao) {
        assertThat(validator.isValid(colecao, null)).isFalse();
    }

    @Test
    void deveDelegarNuloParaNotBlank() {
        assertThat(validator.isValid(null, null)).isTrue();
    }
}
