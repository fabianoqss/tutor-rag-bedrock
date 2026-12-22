package com.fabiano.rag.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "tutor.documentos")
public record DocumentosProperties(
        @NotBlank String bucket,
        @NotBlank String knowledgeBaseId,
        @NotBlank String dataSourceId
) {
}
