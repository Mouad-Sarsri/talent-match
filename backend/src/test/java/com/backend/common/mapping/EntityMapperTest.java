package com.backend.common.mapping;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class EntityMapperTest {

    private final EntityMapper<Integer, String> mapper = EntityMapper.of(n -> "n" + n);

    @Test
    void mapsListPageAndOptional() {
        assertThat(mapper.toResponses(List.of(1, 2))).containsExactly("n1", "n2");
        assertThat(mapper.toOptional(Optional.of(3))).contains("n3");
        assertThat(mapper.toOptional(Optional.empty())).isEmpty();

        var page = mapper.toPage(new PageImpl<>(List.of(1, 2), PageRequest.of(0, 2), 5));
        assertThat(page.items()).containsExactly("n1", "n2");
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
    }
}
