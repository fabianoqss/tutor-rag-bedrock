package com.fabiano.rag.port;

import com.fabiano.rag.domain.model.Documento;

public interface ArmazenamentoDeDocumentos {
    void salvar(Documento documento);
}
