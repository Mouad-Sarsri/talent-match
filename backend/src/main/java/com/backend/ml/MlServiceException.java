package com.backend.ml;

import com.backend.common.exception.ApiException;
import org.springframework.http.HttpStatus;

/** Racine des erreurs liées au service ML. */
public abstract class MlServiceException extends ApiException {
    protected MlServiceException(HttpStatus status, String code, String title, String detail,
                                 String internalMessage, Throwable cause) {
        super(status, code, title, detail, internalMessage, cause);
    }
}
