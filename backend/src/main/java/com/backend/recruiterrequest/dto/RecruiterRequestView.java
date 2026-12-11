package com.backend.recruiterrequest.dto;

import com.backend.recruiterrequest.entity.RecruiterRequest;
import com.backend.recruiterrequest.entity.RequestStatus;
import java.time.Instant;
import java.util.UUID;

public record RecruiterRequestView(
        UUID id,
        UUID userId,
        String email,
        String companyName,
        String jobTitle,
        String companyWebsite,
        RequestStatus status,
        String reviewNote,
        Instant createdAt,
        Instant reviewedAt) {

    public static RecruiterRequestView from(RecruiterRequest r) {
        return new RecruiterRequestView(r.getId(), r.getUserId(), r.getEmail(), r.getCompanyName(), r.getJobTitle(),
                r.getCompanyWebsite(), r.getStatus(), r.getReviewNote(), r.getCreatedAt(), r.getReviewedAt());
    }
}
