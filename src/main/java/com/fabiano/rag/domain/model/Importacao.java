package com.fabiano.rag.domain.model;

import java.time.Instant;

public record Importacao(String id, String status, Instant iniciadaEm, long documentosAnalisados,
                         long documentosIndexados, long documentosComFalha) {
}
