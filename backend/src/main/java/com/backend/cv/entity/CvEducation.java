package com.backend.cv.entity;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Formation ou diplôme d'un CV. */
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Getter
public class CvEducation {

    @Column(length = 200)
    private String degree;

    @Column(length = 200)
    private String institution;

    @Column(name = "start_year")
    private Integer startYear;

    @Column(name = "end_year")
    private Integer endYear;

    public CvEducation(String degree, String institution, Integer startYear, Integer endYear) {
        this.degree = degree;
        this.institution = institution;
        this.startYear = startYear;
        this.endYear = endYear;
    }

}
