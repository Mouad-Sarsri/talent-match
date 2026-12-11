package com.backend.common.exception;

import org.springframework.http.HttpStatus;

public class NotCompanyMemberException extends ApiException {
    public NotCompanyMemberException() {
        super(HttpStatus.FORBIDDEN, "NOT_COMPANY_MEMBER", "Accès refusé",
                "Seul un recruteur rattaché à cette entreprise peut la modifier.");
    }
}
