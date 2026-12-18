package com.fabiano.rag.dto.request;

import com.fabiano.rag.validation.ColecaoPermitida;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PerguntaRequestDTO(
        @NotBlank(message = "Pergunta não pode ser vazia")
        @Size(max = 2000, message = "Pergunta deve ter no máximo 2000 caracteres")
        String pergunta,
        @NotBlank(message = "Coleção é obrigatória")
        @ColecaoPermitida
        String colecao
) {
}
