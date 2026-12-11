package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class InvalidSalaryRangeException extends ApiException {
    public InvalidSalaryRangeException() {
        super(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_SALARY_RANGE", "Fourchette de salaire invalide",
                "Le salaire minimum ne peut pas dépasser le salaire maximum.");
    }
}
