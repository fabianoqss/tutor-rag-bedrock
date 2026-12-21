package com.fabiano.rag.domain.model;

import java.io.IOException;
import java.io.InputStream;

public record Documento(String colecao, String nome, long tamanho, Conteudo conteudo) {

    @FunctionalInterface
    public interface Conteudo {
        InputStream abrir() throws IOException;
    }
}
