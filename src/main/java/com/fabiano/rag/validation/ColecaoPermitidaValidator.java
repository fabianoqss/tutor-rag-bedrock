package com.fabiano.rag.validation;

import com.fabiano.rag.config.TutorProperties;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ColecaoPermitidaValidator implements ConstraintValidator<ColecaoPermitida, String> {

    private final TutorProperties tutorProperties;

    public ColecaoPermitidaValidator(TutorProperties tutorProperties) {
        this.tutorProperties = tutorProperties;
    }

    @Override
    public boolean isValid(String colecao, ConstraintValidatorContext context) {
        return colecao == null || tutorProperties.possuiColecao(colecao);
    }
}
