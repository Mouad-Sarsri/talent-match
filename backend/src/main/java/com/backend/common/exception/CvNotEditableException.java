package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class CvNotEditableException extends ApiException {
    public CvNotEditableException(String message) {
        super(HttpStatus.CONFLICT, "CV_NOT_EDITABLE", "CV non modifiable", message);
    }
}
