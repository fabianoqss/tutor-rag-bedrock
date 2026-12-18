package com.fabiano.rag.domain.enums;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Arrays;

public enum Certificacao {

    CKA("cka"),
    AWS_GENAI("aws-genai"),
    PMLE("pmle"),
    AGENTIC_ARCHITECT("agentic-architect"),
    GAIL("gail"),
    MONGODB("mongodb"),
    REDIS("redis");

    private final String codigo;

    Certificacao(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String getCodigo() {
        return codigo;
    }

    @JsonCreator
    public static Certificacao fromCodigo(String codigo) {
        return Arrays.stream(values())
                .filter(certificacao -> certificacao.codigo.equalsIgnoreCase(codigo))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Certificação desconhecida: " + codigo));
    }
}
