package com.fabiano.rag.dto.request;

import com.fabiano.rag.domain.model.Documento;
import org.springframework.web.multipart.MultipartFile;

public record DocumentoRequestDTO(MultipartFile arquivo) {

    public Documento paraDocumento(String colecao) {
        return new Documento(colecao, arquivo.getOriginalFilename(), arquivo.getSize(), arquivo::getInputStream);
    }
}
