package com.backend.cv.service;

import com.backend.common.exception.InvalidCvFileException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CvFileValidatorTest {

    private static final long MAX = 5L * 1024 * 1024;
    private static final byte[] PDF = "%PDF-1.7 contenu".getBytes(StandardCharsets.UTF_8);
    private static final byte[] DOCX = {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00};

    @Test
    void acceptsPdfAndDocx() {
        assertThat(CvFileValidator.validate("cv.pdf", PDF, MAX)).isEqualTo("pdf");
        assertThat(CvFileValidator.validate("Mon CV.DOCX", DOCX, MAX)).isEqualTo("docx");
    }

    @Test
    void rejectsEmptyFile() {
        assertRejected("cv.pdf", new byte[0], HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsTooLargeFile() {
        assertRejected("cv.pdf", new byte[(int) MAX + 1], HttpStatus.PAYLOAD_TOO_LARGE);
    }

    @Test
    void rejectsUnsupportedExtension() {
        assertRejected("cv.txt", PDF, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertRejected("cv", PDF, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        assertRejected("cv.exe", PDF, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void rejectsContentThatDoesNotMatchExtension() {
        // un exécutable renommé en .pdf
        assertRejected("cv.pdf", new byte[] {'M', 'Z', (byte) 0x90, 0x00}, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
        // un PDF renommé en .docx
        assertRejected("cv.docx", PDF, HttpStatus.UNSUPPORTED_MEDIA_TYPE);
    }

    @Test
    void sanitizeNameRemovesPathsAndControlCharacters() {
        assertThat(CvFileValidator.sanitizeName("../../etc/passwd.pdf")).isEqualTo("passwd.pdf");
        assertThat(CvFileValidator.sanitizeName("C:\\Users\\sarah\\cv.pdf")).isEqualTo("cv.pdf");
        assertThat(CvFileValidator.sanitizeName("cv\u0000.pdf")).isEqualTo("cv.pdf");
        assertThat(CvFileValidator.sanitizeName(null)).isEqualTo("cv");
        assertThat(CvFileValidator.sanitizeName("   ")).isEqualTo("cv");
    }

    @Test
    void sanitizeNameKeepsExtensionOfVeryLongNames() {
        String name = CvFileValidator.sanitizeName("a".repeat(400) + ".pdf");
        assertThat(name).hasSize(255).endsWith(".pdf");
    }

    private static void assertRejected(String name, byte[] content, HttpStatus expected) {
        assertThatThrownBy(() -> CvFileValidator.validate(name, content, MAX))
                .isInstanceOfSatisfying(InvalidCvFileException.class, e -> assertThat(e.getStatus()).isEqualTo(expected));
    }
}
