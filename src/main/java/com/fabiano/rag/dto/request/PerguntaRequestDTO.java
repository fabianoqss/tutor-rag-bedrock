package com.fabiano.rag.dto.request;

import com.fabiano.rag.domain.enums.Certificacao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PerguntaRequestDTO(
        @NotBlank(message = "Pergunta não pode ser vazia")
        @Size(max = 2000, message = "Pergunta deve ter no máximo 2000 caracteres")
        String pergunta,
        @NotNull(message = "Certificação é obrigatória")
        Certificacao cert
) {
}
