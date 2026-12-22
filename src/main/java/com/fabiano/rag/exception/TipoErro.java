package com.fabiano.rag.exception;

public enum TipoErro {

    DOCUMENTO_INVALIDO("documento_invalido"),
    ARQUIVO_GRANDE("arquivo_grande"),
    IMPORTACAO_EM_ANDAMENTO("importacao_em_andamento"),
    VALIDACAO("validacao"),
    CORPO_INVALIDO("corpo_invalido"),
    LIMITE_PROVEDOR_IA("limite_provedor_ia"),
    FALHA_PROVEDOR_IA("falha_provedor_ia"),
    PROVEDOR_IA_INDISPONIVEL("provedor_ia_indisponivel"),
    INESPERADO("inesperado");

    private final String tag;

    TipoErro(String tag) {
        this.tag = tag;
    }

    public String getTag() {
        return tag;
    }
}
