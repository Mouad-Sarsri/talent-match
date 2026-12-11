package com.backend.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.cv.service.CvReadyEvent;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Recalcule les scores quand un CV vient d'être analysé ou corrigé.
 *
 * <p>{@code @TransactionalEventListener} (après commit) : le CV est visible en base quand on le relit.
 * {@code @Async} : l'appel au service ML dure et ne doit pas retarder la réponse au candidat.
 * Une exception ici ne doit jamais remonter : la correction du CV est déjà enregistrée.
 */
@Component
@Slf4j
@RequiredArgsConstructor
class CvScoreRefreshListener {

    private final ApplicationService applications;

    @Async
    @TransactionalEventListener
    void onCvReady(CvReadyEvent event) {
        try {
            int rescored = applications.rescoreForCv(event.cvId());
            if (rescored > 0) {
                log.info("{} score(s) recalculé(s) après mise à jour du CV {}", rescored, event.cvId());
            }
        } catch (RuntimeException e) {
            log.error("Recalcul des scores après mise à jour du CV {} échoué", event.cvId(), e);
        }
    }
}
