package com.backend.company.service;

import lombok.RequiredArgsConstructor;
import com.backend.common.exception.CompanyNameTakenException;
import com.backend.common.exception.CompanyNotFoundException;
import com.backend.common.exception.NotCompanyMemberException;
import com.backend.common.exception.RecruiterAlreadyAttachedException;
import com.backend.common.PageResponse;
import com.backend.company.dto.CompanyRequest;
import com.backend.company.dto.CompanyResponse;
import com.backend.company.entity.Company;
import com.backend.company.repository.CompanyRepository;
import com.backend.user.service.RecruiterDirectory;
import com.backend.user.service.RecruiterDirectory.RecruiterRef;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * API publique de la feature company. Pas d'appel réseau ici : le service est transactionnel dans son ensemble.
 *
 * <p>Règle métier : un recruteur crée une seule entreprise et y est rattaché automatiquement ; seuls les
 * recruteurs rattachés à une entreprise peuvent la modifier.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class CompanyService {

    private static final int MAX_PAGE_SIZE = 50;

    private final CompanyRepository companies;
    private final RecruiterDirectory recruiters;

    @Transactional(readOnly = true)
    public PageResponse<CompanyResponse> search(String name, String sector, int page, int size) {
        Specification<Company> spec = (root, query, cb) -> cb.conjunction();
        if (StringUtils.hasText(name)) {
            String pattern = "%" + name.strip().toLowerCase(Locale.ROOT) + "%";
            spec = spec.and((root, query, cb) -> cb.like(cb.lower(root.<String>get("name")), pattern));
        }
        if (StringUtils.hasText(sector)) {
            String wanted = sector.strip().toLowerCase(Locale.ROOT);
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.<String>get("sector")), wanted));
        }
        PageRequest pageRequest = PageRequest.of(
                Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE), Sort.by("name").ascending());
        return PageResponse.of(companies.findAll(spec, pageRequest)).map(CompanyResponse::from);
    }

    @Transactional(readOnly = true)
    public CompanyResponse get(UUID id) {
        return companies.findById(id).map(CompanyResponse::from).orElseThrow(() -> new CompanyNotFoundException(id));
    }

    /** Crée l'entreprise et y rattache le recruteur connecté. */
    public CompanyResponse create(UUID userId, CompanyRequest request) {
        RecruiterRef recruiter = recruiters.requireByUserId(userId);
        if (recruiter.companyId() != null) {
            throw new RecruiterAlreadyAttachedException();
        }
        String name = request.name().strip();
        if (companies.existsByNameIgnoreCase(name)) {
            throw new CompanyNameTakenException(name);
        }

        Company company = new Company(UUID.randomUUID(), name);
        apply(company, request);
        save(company, name);
        recruiters.attachCompany(recruiter.recruiterId(), company.getId());
        return CompanyResponse.from(company);
    }

    public CompanyResponse update(UUID userId, UUID companyId, CompanyRequest request) {
        RecruiterRef recruiter = recruiters.requireByUserId(userId);
        Company company = companies.findById(companyId).orElseThrow(() -> new CompanyNotFoundException(companyId));
        if (!companyId.equals(recruiter.companyId())) {
            throw new NotCompanyMemberException();
        }
        String name = request.name().strip();
        if (!company.getName().equalsIgnoreCase(name) && companies.existsByNameIgnoreCase(name)) {
            throw new CompanyNameTakenException(name);
        }

        apply(company, request);
        company.touch();
        save(company, name);
        return CompanyResponse.from(company);
    }

    @Transactional(readOnly = true)
    public long countAll() {
        return companies.count();
    }

    /** Noms d'entreprises pour enrichir d'autres réponses (ex. liste d'offres), en une seule requête. */
    @Transactional(readOnly = true)
    public Map<UUID, String> namesOf(Collection<UUID> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return companies.findAllById(ids).stream().collect(Collectors.toMap(Company::getId, Company::getName));
    }

    private void save(Company company, String name) {
        try {
            companies.saveAndFlush(company);
        } catch (DataIntegrityViolationException e) {
            // course entre deux créations simultanées : l'index unique sur lower(name) a tranché
            throw new CompanyNameTakenException(name);
        }
    }

    private static void apply(Company company, CompanyRequest request) {
        company.setName(request.name().strip());
        company.setDescription(blankToNull(request.description()));
        company.setSector(blankToNull(request.sector()));
        company.setWebsite(blankToNull(request.website()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
