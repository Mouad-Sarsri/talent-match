package com.backend.offer.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.backend.common.exception.InvalidSalaryRangeException;
import com.backend.common.exception.RecruiterHasNoCompanyException;
import com.backend.common.PageResponse;
import com.backend.company.service.CompanyService;
import com.backend.ml.MlClient;
import com.backend.ml.MlDtos.EmbedResult;
import com.backend.ml.MlRejectedException;
import com.backend.ml.MlUnavailableException;
import com.backend.offer.dto.OfferRequest;
import com.backend.offer.dto.OfferResponse;
import com.backend.offer.dto.SkillSuggestion;
import com.backend.offer.entity.OfferSkill;
import com.backend.user.service.RecruiterDirectory;
import com.backend.user.service.RecruiterDirectory.RecruiterRef;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * API publique de la feature offer. Volontairement SANS {@code @Transactional} : l'appel au service ML
 * (jusqu'à plusieurs secondes) ne doit pas garder une connexion de base ouverte. Les écritures passent par
 * {@link OfferPersistence}, en transactions courtes.
 *
 * <p>Si le ML est indisponible, l'offre est quand même enregistrée (sans embedding) ; {@link OfferEmbeddingJob}
 * le calcule plus tard. Un recruteur n'est jamais bloqué par une panne du ML.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class OfferService {

    static final int EMBEDDING_DIMENSION = 384;
    private static final int MAX_PAGE_SIZE = 50;
    private final OfferPersistence persistence;
    private final MlClient ml;
    private final RecruiterDirectory recruiters;
    private final CompanyService companies;

    public OfferResponse create(UUID userId, OfferRequest request) {
        validateSalary(request);
        RecruiterRef recruiter = recruiters.requireByUserId(userId);
        if (recruiter.companyId() == null) {
            throw new RecruiterHasNoCompanyException();
        }
        EmbedResult embedding = tryEmbed(request);
        OfferResponse saved = persistence.create(
                recruiter.companyId(), recruiter.recruiterId(), request, vector(embedding), model(embedding));
        return enrich(saved);
    }

    public OfferResponse update(UUID userId, UUID offerId, OfferRequest request) {
        validateSalary(request);
        RecruiterRef recruiter = recruiters.requireByUserId(userId);
        persistence.assertEditable(offerId, recruiter.recruiterId());
        EmbedResult embedding = tryEmbed(request);
        return enrich(persistence.update(offerId, recruiter.recruiterId(), request, vector(embedding), model(embedding)));
    }

    /** Clôture (suppression logique, D013). */
    public OfferResponse close(UUID userId, UUID offerId) {
        RecruiterRef recruiter = recruiters.requireByUserId(userId);
        return enrich(persistence.close(offerId, recruiter.recruiterId()));
    }

    public OfferResponse get(UUID offerId) {
        return enrich(persistence.get(offerId));
    }

    public PageResponse<OfferResponse> search(OfferFilter filter, int page, int size) {
        PageResponse<OfferResponse> result =
                persistence.search(filter, Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE));
        // un seul appel pour tous les noms d'entreprises de la page
        Map<UUID, String> names = companies.namesOf(
                result.items().stream().map(OfferResponse::companyId).collect(Collectors.toSet()));
        return result.map(o -> o.withCompanyName(names.get(o.companyId())));
    }

    /** Suggestions de compétences d'après le texte de l'offre (D009). Les erreurs ML remontent telles quelles (503/502). */
    public List<SkillSuggestion> suggestSkills(String text, List<String> alreadySelected) {
        List<String> exclude = alreadySelected == null ? List.of() : alreadySelected;
        return ml.suggestSkills(text, exclude).stream()
                .map(s -> new SkillSuggestion(s.name(), s.category(), s.mentions()))
                .toList();
    }

    private EmbedResult tryEmbed(OfferRequest request) {
        List<OfferSkill> skills = request.skills() == null ? List.of()
                : request.skills().stream().map(s -> new OfferSkill(s.name(), s.mandatory())).toList();
        String text = OfferEmbeddingText.of(request.title(), request.description(), skills);
        try {
            EmbedResult result = ml.embed(text);
            if (result.embedding() == null || result.embedding().length != EMBEDDING_DIMENSION) {
                // un modèle de dimension différente casserait la colonne vector(384) : on refuse d'enregistrer ce vecteur
                throw new MlRejectedException(502, "BAD_EMBEDDING_DIMENSION", "Dimension d'embedding inattendue : "
                        + (result.embedding() == null ? "null" : result.embedding().length));
            }
            return result;
        } catch (MlUnavailableException e) {
            log.warn("ML indisponible : offre enregistrée sans embedding, il sera calculé plus tard ({})", e.getMessage());
            return null;
        }
    }

    private OfferResponse enrich(OfferResponse offer) {
        return offer.withCompanyName(companies.namesOf(List.of(offer.companyId())).get(offer.companyId()));
    }

    private static float[] vector(EmbedResult r) { return r == null ? null : r.embedding(); }

    private static String model(EmbedResult r) { return r == null ? null : r.model(); }

    private static void validateSalary(OfferRequest r) {
        if (r.salaryMin() != null && r.salaryMax() != null && r.salaryMin() > r.salaryMax()) {
            throw new InvalidSalaryRangeException();
        }
    }
}
