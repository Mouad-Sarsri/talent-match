package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class CvRequiredException extends ApiException {
    public CvRequiredException(String message) {
        super(HttpStatus.CONFLICT, "CV_REQUIRED", "CV requis", message);
    }
}
