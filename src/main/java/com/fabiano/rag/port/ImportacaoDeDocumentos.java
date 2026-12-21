package com.fabiano.rag.port;

import com.fabiano.rag.domain.model.Importacao;

import java.util.Optional;

public interface ImportacaoDeDocumentos {
    String iniciar();

    Optional<Importacao> consultarAtual();
}
