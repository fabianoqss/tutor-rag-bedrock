package com.fabiano.rag.dto.response;

import java.util.List;

public record RespostaResponseDTO(
        String resposta,
        List<String> fontes
) {

    public RespostaResponseDTO {
        fontes = List.copyOf(fontes);
    }
}
