package com.backend.common.mapping;

import com.backend.common.PageResponse;
import org.springframework.data.domain.Page;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Contrat générique « entité --> réponse API » partagé par toutes les features.
 *
 * <p>Une feature l'implémente (ou passe simplement une référence de méthode : l'interface est
 * fonctionnelle) et obtient gratuitement la conversion des listes, des pages et des {@code Optional}
 * sans répéter les boucles. Les entités JPA ne sortent jamais d'un service : seul le DTO est renvoyé.
 */
@FunctionalInterface
public interface EntityMapper<E, R> extends Function<E, R> {

    R toResponse(E entity);

    @Override
    default R apply(E entity) {
        return toResponse(entity);
    }

    default List<R> toResponses(Collection<? extends E> entities) {
        return entities.stream().<R>map(this::toResponse).toList();
    }

    default PageResponse<R> toPage(Page<E> page) {
        return PageResponse.of(page).map(this::toResponse);
    }

    default Optional<R> toOptional(Optional<? extends E> entity) {
        return entity.map(this::toResponse);
    }

    static <E, R> EntityMapper<E, R> of(Function<E, R> function) {
        return function::apply;
    }
}
