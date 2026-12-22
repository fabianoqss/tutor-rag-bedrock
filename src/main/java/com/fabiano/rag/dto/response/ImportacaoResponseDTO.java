package com.fabiano.rag.dto.response;

import com.fabiano.rag.domain.model.Importacao;

import java.time.Instant;

public record ImportacaoResponseDTO(String id, String status, Instant iniciadaEm, long documentosAnalisados,
                                    long documentosIndexados, long documentosComFalha) {

    public static ImportacaoResponseDTO de(Importacao atual) {
        return new ImportacaoResponseDTO(atual.id(), atual.status(), atual.iniciadaEm(),
                atual.documentosAnalisados(), atual.documentosIndexados(), atual.documentosComFalha());
    }
}
