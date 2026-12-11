package com.backend.company.dto;

import com.backend.company.entity.Company;
import java.time.Instant;
import java.util.UUID;

public record CompanyResponse(UUID id, String name, String description, String sector, String website, Instant createdAt) {

    public static CompanyResponse from(Company c) {
        return new CompanyResponse(c.getId(), c.getName(), c.getDescription(), c.getSector(), c.getWebsite(), c.getCreatedAt());
    }
}
