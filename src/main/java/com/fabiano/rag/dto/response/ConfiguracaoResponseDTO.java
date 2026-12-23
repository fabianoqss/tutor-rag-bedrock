package com.fabiano.rag.dto.response;

public record ConfiguracaoResponseDTO(
        String modelo,
        int topK,
        double scoreMinimo
) {
}
