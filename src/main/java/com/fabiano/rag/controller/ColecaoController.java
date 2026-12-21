package com.fabiano.rag.controller;

import com.fabiano.rag.config.TutorProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/tutor")
public class ColecaoController {

    private final TutorProperties tutorProperties;

    public ColecaoController(TutorProperties tutorProperties) {
        this.tutorProperties = tutorProperties;
    }

    @GetMapping("/colecoes")
    public List<String> listar() {
        return tutorProperties.colecoes().stream()
                .sorted()
                .toList();
    }
}
