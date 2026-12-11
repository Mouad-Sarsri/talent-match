package com.backend.cv.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.backend.cv.config.CvProperties;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

class LocalCvFileStorageTest {

    @TempDir
    Path tempDir;

    private LocalCvFileStorage storage;

    @BeforeEach
    void setUp() {
        storage = new LocalCvFileStorage(new CvProperties(
                DataSize.ofMegabytes(5), tempDir.toString(), new CvProperties.Retry(5, Duration.ofMinutes(1), 10)));
    }

    @Test
    void storeReadDeleteRoundTrip() {
        UUID candidate = UUID.randomUUID();
        UUID cv = UUID.randomUUID();

        String key = storage.store(candidate, cv, "pdf", "contenu".getBytes());

        assertThat(key).isEqualTo(candidate + "/" + cv + ".pdf");
        assertThat(Files.exists(tempDir.resolve(key))).isTrue();
        assertThat(storage.read(key)).isEqualTo("contenu".getBytes());

        storage.delete(key);
        assertThat(Files.exists(tempDir.resolve(key))).isFalse();
        storage.delete(key); // idempotent : supprimer deux fois ne lève rien
    }

    @Test
    void neverOverwritesAnExistingFile() {
        UUID candidate = UUID.randomUUID();
        UUID cv = UUID.randomUUID();
        storage.store(candidate, cv, "pdf", new byte[] {1});

        assertThatThrownBy(() -> storage.store(candidate, cv, "pdf", new byte[] {2}))
                .isInstanceOf(UncheckedIOException.class);
        assertThat(storage.read(candidate + "/" + cv + ".pdf")).containsExactly(1);
    }

    @Test
    void rejectsPathTraversal() {
        assertThatThrownBy(() -> storage.read("../../etc/passwd")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> storage.delete("../outside.pdf")).isInstanceOf(IllegalArgumentException.class);
    }
}
