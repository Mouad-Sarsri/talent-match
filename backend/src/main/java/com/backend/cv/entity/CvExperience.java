package com.backend.cv.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * Expérience professionnelle d'un CV. Dates partielles : « YYYY » ou « YYYY-MM » (texte), car un CV
 * n'indique souvent que l'année.
 */
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class CvExperience {

    @Column(name = "job_title", length = 200)
    private String jobTitle;

    @Column(name = "company_name", length = 200)
    private String companyName;

    @Column(name = "start_date", length = 7)
    private String startDate;

    @Column(name = "end_date", length = 7)
    private String endDate;

    @Column(name = "is_current", nullable = false)
    private boolean current;

    @Column(columnDefinition = "text")
    private String description;

    public CvExperience(String jobTitle, String companyName, String startDate, String endDate,
                        boolean current, String description) {
        this.jobTitle = jobTitle;
        this.companyName = companyName;
        this.startDate = startDate;
        // un poste en cours n'a pas de date de fin
        this.endDate = current ? null : endDate;
        this.current = current;
        this.description = description;
    }

}
