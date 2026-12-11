package com.backend.cv.service;

import java.util.UUID;

/**
 * Publié quand le CV courant d'un candidat vient d'être analysé ou corrigé :
 * la feature application s'y abonne pour recalculer les scores de matching.
 *
 * <p>À écouter avec {@code @TransactionalEventListener} (par défaut après commit), sans quoi
 * le consommateur pourrait lire un CV pas encore validé en base.
 */
public record CvReadyEvent(UUID candidateId, UUID cvId) {}
