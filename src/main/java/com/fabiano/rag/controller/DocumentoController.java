package com.fabiano.rag.controller;

import com.fabiano.rag.dto.request.DocumentoRequestDTO;
import com.fabiano.rag.dto.response.DocumentoResponseDTO;
import com.fabiano.rag.dto.response.ImportacaoResponseDTO;
import com.fabiano.rag.service.DocumentoService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/tutor")
public class DocumentoController {

    private final DocumentoService servico;

    public DocumentoController(DocumentoService servico) {
        this.servico = servico;
    }

    @PostMapping(path = "/colecoes/{colecao}/documentos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<DocumentoResponseDTO> enviar(@PathVariable String colecao,
                                                       @RequestPart MultipartFile arquivo) {
        var documento = new DocumentoRequestDTO(arquivo).paraDocumento(colecao);
        return ResponseEntity.accepted().body(DocumentoResponseDTO.de(servico.enviar(documento)));
    }

    @GetMapping("/importacoes/atual")
    public ResponseEntity<ImportacaoResponseDTO> consultarAtual() {
        return servico.consultarAtual().map(ImportacaoResponseDTO::de)
                .map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }
}
