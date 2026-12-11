package com.backend.offer.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OfferDirectoryTest {

    @Test
    void formatsVectorForPgvector() {
        assertThat(OfferDirectory.toPgVector(new float[] {0.5f, -1f, 0.25f})).isEqualTo("[0.5,-1.0,0.25]");
    }

    @Test
    void formatsEmptyVector() {
        assertThat(OfferDirectory.toPgVector(new float[0])).isEqualTo("[]");
    }
}
