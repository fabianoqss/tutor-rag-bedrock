package com.fabiano.rag.domain.model;

import com.fabiano.rag.domain.enums.AcaoVerificacao;

import java.util.List;

public record ResultadoVerificacao(AcaoVerificacao acao, String textoTratado, List<String> politicas) {

    public ResultadoVerificacao {
        politicas = List.copyOf(politicas);
    }
}
