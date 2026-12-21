package com.fabiano.rag.dto.response;

import com.fabiano.rag.domain.model.Envio;

public record DocumentoResponseDTO(String colecao, String documento, String importacaoId) {

    public static DocumentoResponseDTO de(Envio envio) {
        return new DocumentoResponseDTO(envio.colecao(), envio.documento(), envio.importacaoId());
    }
}
