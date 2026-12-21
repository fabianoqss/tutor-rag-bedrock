package com.fabiano.rag.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tutor.busca")
public record BuscaProperties(
        @Min(value = 1, message = "tutor.busca.top-k deve ser ao menos 1")
        @Max(value = 20, message = "tutor.busca.top-k deve ser no máximo 20")
        int topK,
        @DecimalMin(value = "0.0", message = "tutor.busca.score-minimo deve estar entre 0 e 1")
        @DecimalMax(value = "1.0", message = "tutor.busca.score-minimo deve estar entre 0 e 1")
        double scoreMinimo
) {
}
