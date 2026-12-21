package com.fabiano.rag.dto.response;

import java.util.List;

public record RespostaResponseDTO(
        String resposta,
        List<FonteResponseDTO> fontes
) {

    public RespostaResponseDTO {
        fontes = fontes == null ? List.of() : List.copyOf(fontes);
    }
}
