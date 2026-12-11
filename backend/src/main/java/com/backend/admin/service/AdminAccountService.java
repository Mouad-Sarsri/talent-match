package com.backend.admin.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.common.exception.AccountException;
import com.backend.user.entity.Role;
import com.backend.user.service.AccountService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Actions d'un administrateur sur les comptes. Ajoute à {@link AccountService} ce qui dépend de QUI agit : un
 * administrateur ne peut ni se désactiver ni changer son propre rôle (sinon la plateforme peut se retrouver sans
 * administrateur), et chaque action est journalisée avec l'acteur sur le logger {@code AUDIT}.
 */
@Service
@Slf4j(topic = "AUDIT")
@RequiredArgsConstructor
public class AdminAccountService {

    private final AccountService accounts;

    public void setEnabled(UUID actorId, UUID targetId, boolean enabled) {
        if (!enabled && actorId.equals(targetId)) {
            throw selfAction("Un administrateur ne peut pas désactiver son propre compte.");
        }
        accounts.setEnabled(targetId, enabled);
        log.info("compte {} {} par {}", targetId, enabled ? "réactivé" : "désactivé", actorId);
    }

    public void changeRole(UUID actorId, UUID targetId, Role role) {
        if (actorId.equals(targetId)) {
            throw selfAction("Un administrateur ne peut pas modifier son propre rôle.");
        }
        accounts.changeRole(targetId, role);
        log.info("rôle de {} changé en {} par {}", targetId, role, actorId);
    }

    public void sendPasswordReset(UUID actorId, UUID targetId) {
        accounts.sendPasswordReset(targetId);
        log.info("e-mail de réinitialisation du mot de passe envoyé pour {} par {}", targetId, actorId);
    }

    private static AccountException selfAction(String message) {
        return new AccountException(HttpStatus.CONFLICT, "SELF_ACTION_FORBIDDEN", message);
    }
}
