package com.fabiano.rag.dto.response;

import java.util.List;

public record RespostaResponseDTO(
        String resposta,
        List<FonteResponseDTO> fontes,
        boolean bloqueada,
        boolean entradaMascarada
) {

    public RespostaResponseDTO {
        fontes = bloqueada || fontes == null ? List.of() : List.copyOf(fontes);
    }
}
