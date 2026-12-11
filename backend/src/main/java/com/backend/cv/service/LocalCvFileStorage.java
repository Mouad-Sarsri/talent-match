package com.backend.cv.service;

import com.backend.cv.config.CvProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Stockage sur disque : {@code <storagePath>/<candidateId>/<cvId>.<ext>}. */
@Component
class LocalCvFileStorage implements CvFileStorage {

    private final Path root;

    LocalCvFileStorage(CvProperties properties) {
        this.root = Path.of(properties.storagePath()).toAbsolutePath().normalize();
    }

    @Override
    public String store(UUID candidateId, UUID cvId, String extension, byte[] content) {
        String key = candidateId + "/" + cvId + "." + extension;
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            // CREATE_NEW : ne jamais écraser un fichier existant
            Files.write(target, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException e) {
            throw new UncheckedIOException("Écriture du CV impossible : " + key, e);
        }
        return key;
    }

    @Override
    public byte[] read(String storageKey) {
        try {
            return Files.readAllBytes(resolve(storageKey));
        } catch (IOException e) {
            throw new UncheckedIOException("Lecture du CV impossible : " + storageKey, e);
        }
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (NoSuchFileException ignored) {
            // déjà supprimé
        } catch (IOException e) {
            throw new UncheckedIOException("Suppression du CV impossible : " + storageKey, e);
        }
    }

    /** Garde-fou contre la traversée de répertoire : la clé doit rester sous la racine. */
    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Clé de stockage invalide : " + key);
        }
        return path;
    }
}
