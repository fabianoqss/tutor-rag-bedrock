package com.fabiano.rag.config;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GuardrailPropertiesTest {

    @Test
    void exigeIdentificadorEVersaoSomenteQuandoHabilitado() {
        try (var fabrica = Validation.buildDefaultValidatorFactory()) {
            var validador = fabrica.getValidator();
            assertThat(validador.validate(new GuardrailProperties(true, " ", "1"))).isNotEmpty();
            assertThat(validador.validate(new GuardrailProperties(true, "teste", ""))).isNotEmpty();
            assertThat(validador.validate(new GuardrailProperties(true, "teste", "DRAFT"))).isEmpty();
            assertThat(validador.validate(new GuardrailProperties(false, "", ""))).isEmpty();
        }
    }
}
