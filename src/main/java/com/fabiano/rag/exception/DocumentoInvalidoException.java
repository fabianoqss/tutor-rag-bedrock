package com.fabiano.rag.exception;

public class DocumentoInvalidoException extends RuntimeException {

    public DocumentoInvalidoException(String motivo) {
        super(motivo);
    }
}
