package com.backend.company;

import com.backend.common.exception.CompanyNameTakenException;
import com.backend.common.exception.CompanyNotFoundException;
import com.backend.common.exception.NotCompanyMemberException;
import com.backend.common.exception.RecruiterAlreadyAttachedException;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.backend.company.dto.CompanyRequest;
import com.backend.company.dto.CompanyResponse;
import com.backend.company.entity.Company;
import com.backend.company.repository.CompanyRepository;
import com.backend.company.service.CompanyService;
import com.backend.user.service.RecruiterDirectory;
import com.backend.user.service.RecruiterDirectory.RecruiterRef;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

@ExtendWith(MockitoExtension.class)
class CompanyServiceTest {

    @Mock CompanyRepository companies;
    @Mock RecruiterDirectory recruiters;

    CompanyService service;
    final UUID userId = UUID.randomUUID();
    final UUID recruiterId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new CompanyService(companies, recruiters);
    }

    private static CompanyRequest request(String name) {
        return new CompanyRequest(name, "  Une description  ", "Tech", "");
    }

    @Test
    void createsCompanyAndAttachesRecruiter() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, null));
        when(companies.existsByNameIgnoreCase("Acme")).thenReturn(false);

        CompanyResponse created = service.create(userId, request(" Acme "));

        assertThat(created.name()).isEqualTo("Acme");
        assertThat(created.description()).isEqualTo("Une description");
        assertThat(created.website()).isNull(); // chaîne vide → null
        verify(recruiters).attachCompany(recruiterId, created.id());
    }

    @Test
    void refusesSecondCompanyForSameRecruiter() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));

        assertThatThrownBy(() -> service.create(userId, request("Acme")))
                .isInstanceOf(RecruiterAlreadyAttachedException.class);
        verify(companies, never()).saveAndFlush(any());
    }

    @Test
    void refusesDuplicateNameIgnoringCase() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, null));
        when(companies.existsByNameIgnoreCase("ACME")).thenReturn(true);

        assertThatThrownBy(() -> service.create(userId, request("ACME"))).isInstanceOf(CompanyNameTakenException.class);
        verify(recruiters, never()).attachCompany(any(), any());
    }

    @Test
    void concurrentDuplicateCaughtByUniqueIndexBecomesNameTaken() {
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, null));
        when(companies.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uq_company_name"));

        assertThatThrownBy(() -> service.create(userId, request("Acme"))).isInstanceOf(CompanyNameTakenException.class);
        verify(recruiters, never()).attachCompany(any(), any());
    }

    @Test
    void memberCanUpdateAndKeepItsOwnNameWithDifferentCase() {
        Company company = new Company(UUID.randomUUID(), "Acme");
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, company.getId()));
        when(companies.findById(company.getId())).thenReturn(Optional.of(company));

        CompanyResponse updated = service.update(userId, company.getId(), request("ACME"));

        assertThat(updated.name()).isEqualTo("ACME");
        verify(companies, never()).existsByNameIgnoreCase(any()); // son propre nom n'est pas un doublon
    }

    @Test
    void nonMemberCannotUpdate() {
        Company company = new Company(UUID.randomUUID(), "Acme");
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, UUID.randomUUID()));
        when(companies.findById(company.getId())).thenReturn(Optional.of(company));

        assertThatThrownBy(() -> service.update(userId, company.getId(), request("Acme")))
                .isInstanceOf(NotCompanyMemberException.class);
    }

    @Test
    void recruiterWithoutCompanyCannotUpdate() {
        Company company = new Company(UUID.randomUUID(), "Acme");
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, null));
        when(companies.findById(company.getId())).thenReturn(Optional.of(company));

        assertThatThrownBy(() -> service.update(userId, company.getId(), request("Acme")))
                .isInstanceOf(NotCompanyMemberException.class);
    }

    @Test
    void renamingToAnotherExistingNameIsRefused() {
        Company company = new Company(UUID.randomUUID(), "Acme");
        when(recruiters.requireByUserId(userId)).thenReturn(new RecruiterRef(recruiterId, company.getId()));
        when(companies.findById(company.getId())).thenReturn(Optional.of(company));
        when(companies.existsByNameIgnoreCase("Globex")).thenReturn(true);

        assertThatThrownBy(() -> service.update(userId, company.getId(), request("Globex")))
                .isInstanceOf(CompanyNameTakenException.class);
    }

    @Test
    void unknownCompanyIsNotFound() {
        UUID id = UUID.randomUUID();
        when(companies.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(CompanyNotFoundException.class);
    }
}
