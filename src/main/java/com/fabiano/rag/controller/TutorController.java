package com.fabiano.rag.controller;

import com.fabiano.rag.dto.request.PerguntaRequestDTO;
import com.fabiano.rag.dto.response.RespostaResponseDTO;
import com.fabiano.rag.service.TutorService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tutor")
public class TutorController {

    private final TutorService tutorService;

    public TutorController(TutorService tutorService) {
        this.tutorService = tutorService;
    }

    @PostMapping("/perguntas")
    public RespostaResponseDTO perguntar(@Valid @RequestBody PerguntaRequestDTO pergunta) {
        return tutorService.responder(pergunta);
    }
}
