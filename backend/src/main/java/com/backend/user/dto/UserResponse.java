package com.backend.user.dto;

import com.backend.user.entity.Role;
import java.util.UUID;

/** Profil métier de l'utilisateur connecté. Un seul de candidateId / recruiterId est renseigné selon le rôle. */
public record UserResponse(
        UUID id,
        String email,
        Role role,
        String firstName,
        String lastName,
        UUID candidateId,
        UUID recruiterId,
        UUID companyId) {}
