package com.fabiano.rag.config;

import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;
import org.springframework.util.StringUtils;

@Validated
@ConfigurationProperties(prefix = "tutor.guardrail")
public record GuardrailProperties(boolean habilitado, String id, String versao) {

    @AssertTrue(message = "Configure tutor.guardrail.id e tutor.guardrail.versao para habilitar a verificação")
    public boolean isConfiguracaoValida() {
        return !habilitado || (StringUtils.hasText(id) && StringUtils.hasText(versao));
    }
}
