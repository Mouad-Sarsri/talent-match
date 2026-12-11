package com.backend.cv.service;

import java.util.UUID;

/**
 * Stockage des fichiers de CV. Aujourd'hui le disque local (volume Docker).
 * Les erreurs d'entrée/sortie sont remontées en {@link java.io.UncheckedIOException}.
 */
public interface CvFileStorage {

    /** @return la clé de stockage à enregistrer en base (jamais construite à partir d'un nom fourni par l'utilisateur) */
    String store(UUID candidateId, UUID cvId, String extension, byte[] content);

    byte[] read(String storageKey);

    void delete(String storageKey);
}
