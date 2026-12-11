package com.backend.cv.service;

import com.backend.common.exception.InvalidCvFileException;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;

/**
 * Contrôles faits AVANT d'appeler le service ML (PDF ou DOCX, 5 Mo max).
 * Ne fait pas confiance au Content-Type envoyé par le client : on vérifie les premiers octets.
 */
public final class CvFileValidator {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("pdf", "docx");
    private static final byte[] PDF_MAGIC = {'%', 'P', 'D', 'F', '-'};
    private static final byte[] ZIP_MAGIC = {0x50, 0x4B, 0x03, 0x04}; // un .docx est une archive ZIP

    private CvFileValidator() {}

    /** Retire tout chemin et caractère de contrôle du nom envoyé par le client (affichage uniquement). */
    public static String sanitizeName(String original) {
        if (original == null || original.isBlank()) {
            return "cv";
        }
        String name = original.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
        if (name.length() > 255) {
            name = name.substring(name.length() - 255); // garde l'extension, qui est à la fin
        }
        return name.isEmpty() ? "cv" : name;
    }

    /**
     * @return l'extension validée en minuscules ("pdf" ou "docx")
     * @throws InvalidCvFileException si le fichier est vide, trop gros, d'un format non supporté ou falsifié
     */
    public static String validate(String fileName, byte[] content, long maxBytes) {
        if (content.length == 0) {
            throw new InvalidCvFileException(HttpStatus.BAD_REQUEST, "Le fichier est vide.");
        }
        if (content.length > maxBytes) {
            throw new InvalidCvFileException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Fichier trop volumineux (maximum " + maxBytes / (1024 * 1024) + " Mo).");
        }
        String extension = extensionOf(fileName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new InvalidCvFileException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Format non supporté : envoyez un PDF ou un DOCX.");
        }
        boolean signatureOk = extension.equals("pdf") ? startsWith(content, PDF_MAGIC) : startsWith(content, ZIP_MAGIC);
        if (!signatureOk) {
            throw new InvalidCvFileException(
                    HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Le contenu du fichier ne correspond pas à son extension.");
        }
        return extension;
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static boolean startsWith(byte[] content, byte[] prefix) {
        if (content.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if (content[i] != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
