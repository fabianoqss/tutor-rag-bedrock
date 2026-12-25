package com.fabiano.rag.port;

import com.fabiano.rag.domain.enums.EtapaVerificacao;
import com.fabiano.rag.domain.model.ResultadoVerificacao;

public interface VerificacaoDeConteudo {
    ResultadoVerificacao verificar(String texto, EtapaVerificacao etapa);
}
