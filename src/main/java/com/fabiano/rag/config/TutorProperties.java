package com.fabiano.rag.config;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.Set;

@Validated
@ConfigurationProperties(prefix = "tutor")
public record TutorProperties(
        @NotEmpty(message = "Configure ao menos uma coleção em tutor.colecoes")
        Set<@Pattern(regexp = TutorProperties.FORMATO_COLECAO, message = "Coleção deve usar letras minúsculas, números e hífens") String> colecoes
) {

    public static final String FORMATO_COLECAO = "^[a-z0-9]+(-[a-z0-9]+)*$";

    public TutorProperties {
        colecoes = colecoes == null ? Set.of() : Set.copyOf(colecoes);
    }

    public boolean possuiColecao(String colecao) {
        return colecoes.contains(colecao);
    }
}
