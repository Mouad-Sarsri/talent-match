package com.backend.recruiterrequest.repository;

import com.backend.recruiterrequest.entity.RecruiterRequest;
import com.backend.recruiterrequest.entity.RequestStatus;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecruiterRequestRepository extends JpaRepository<RecruiterRequest, UUID> {

    Optional<RecruiterRequest> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);

    boolean existsByUserIdAndStatus(UUID userId, RequestStatus status);

    Page<RecruiterRequest> findByStatus(RequestStatus status, Pageable pageable);
}
