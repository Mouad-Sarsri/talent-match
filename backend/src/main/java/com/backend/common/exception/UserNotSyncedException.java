package com.backend.common.exception;

public class UserNotSyncedException extends ResourceNotFoundException {
    public UserNotSyncedException() {
        super("USER_NOT_SYNCED", "Profil introuvable",
                "Profil introuvable : appelez d'abord POST /api/auth/sync après la connexion.");
    }
}
