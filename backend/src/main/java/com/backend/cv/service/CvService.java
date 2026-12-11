package com.backend.cv.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.common.exception.CandidateProfileMissingException;
import com.backend.common.exception.InvalidCvFileException;
import com.backend.cv.config.CvProperties;
import com.backend.cv.dto.CvResponse;
import com.backend.cv.dto.CvUpdateRequest;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.ParsedCv;
import com.backend.ml.MlUnavailableException;
import java.io.IOException;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/**
 * API publique de la feature cv .
 *
 * <p>Volontairement SANS {@code @Transactional} : l'appel au service ML dure plusieurs secondes
 * et ne doit pas retenir une connexion à la base. Les écritures passent par {@link CvPersistence}.
 *
 * <p>Déroulement d'un upload :
 * <ol>
 *   <li>validation du fichier (taille, format, signature) ;</li>
 *   <li>analyse par le service ML ;</li>
 *   <li>ML joint, document accepté : fichier stocké, CV {@code DONE} et courant ;</li>
 *   <li>ML injoignable : fichier stocké, CV {@code PENDING}, relancé par {@link CvParsingRetryJob} ;</li>
 *   <li>document refusé par le ML (PDF scanné...) : rien n'est enregistré, l'erreur remonte à l'utilisateur.</li>
 * </ol>
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class CvService {

    /** Dimension de la colonne pgvector vector(384) : un embedding d'une autre taille ne peut pas être stocké. */
    static final int EMBEDDING_DIMENSION = 384;

    private final MlClient mlClient;
    private final CvFileStorage storage;
    private final CvPersistence persistence;
    private final CandidateIdProvider candidateIdProvider;
    private final CvProperties properties;
    private final SkillVocabulary vocabulary;

    /** @param userId identifiant de l'utilisateur authentifié (claim {@code sub}) */
    public CvResponse upload(UUID userId, MultipartFile file) {
        byte[] content = readBytes(file);
        String fileName = CvFileValidator.sanitizeName(file.getOriginalFilename());
        String extension = CvFileValidator.validate(fileName, content, properties.maxFileSize().toBytes());
        UUID candidateId = candidateIdOf(userId);
        UUID cvId = UUID.randomUUID();

        ParsedCv parsed;
        try {
            parsed = mlClient.parseCv(fileName, content, vocabulary.names());
            requireEmbedding(parsed);
        } catch (MlUnavailableException e) {
            log.warn("Service ML indisponible : CV {} conservé en PENDING ({})", cvId, e.getMessage());
            return storeAndSave(candidateId, cvId, extension, content, key ->
                    persistence.savePending(cvId, candidateId, fileName, content.length, key, e.getMessage()));
        }
        // MlRejectedException (PDF scanné, format refusé par le ML...) n'est pas attrapée ici :
        // elle remonte telle quelle et le handler HTTP en fait un message pour l'utilisateur.

        return storeAndSave(candidateId, cvId, extension, content, key ->
                persistence.saveParsed(cvId, candidateId, fileName, content.length, key, parsed));
    }

    public CvResponse getMine(UUID userId) {
        return persistence.findMine(candidateIdOf(userId));
    }

    public CvResponse updateMine(UUID userId, CvUpdateRequest request) {
        return persistence.update(candidateIdOf(userId), request);
    }

    public CvResponse confirmMine(UUID userId) {
        return persistence.confirm(candidateIdOf(userId));
    }

    /**
     * Une réponse ML sans embedding utilisable est traitée comme une indisponibilité : le CV
     * passera en PENDING et sera réessayé, au lieu d'être enregistré sans vecteur de matching.
     */
    static void requireEmbedding(ParsedCv parsed) {
        if (parsed.embedding() == null || parsed.embedding().length != EMBEDDING_DIMENSION) {
            throw new MlUnavailableException("Embedding absent ou de dimension inattendue dans la réponse du service ML");
        }
    }

    // ------------------------------------------------------------------ interne

    /** Stocke le fichier puis enregistre en base ; si la base échoue, le fichier orphelin est supprimé. */
    private CvResponse storeAndSave(UUID candidateId, UUID cvId, String extension, byte[] content,
                                    Function<String, CvResponse> persist) {
        String key = storage.store(candidateId, cvId, extension, content);
        try {
            return persist.apply(key);
        } catch (RuntimeException e) {
            try {
                storage.delete(key);
            } catch (RuntimeException cleanupFailure) {
                log.error("Fichier orphelin non supprimé : {}", key, cleanupFailure);
            }
            throw e;
        }
    }

    private UUID candidateIdOf(UUID userId) {
        return candidateIdProvider.findCandidateId(userId).orElseThrow(CandidateProfileMissingException::new);
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new InvalidCvFileException(HttpStatus.BAD_REQUEST, "Fichier illisible.");
        }
    }
}
