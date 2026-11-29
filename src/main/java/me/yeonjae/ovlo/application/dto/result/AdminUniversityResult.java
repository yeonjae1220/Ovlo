package me.yeonjae.ovlo.application.dto.result;

import me.yeonjae.ovlo.domain.university.model.University;

public record AdminUniversityResult(
        Long id,
        String name,
        String localName,
        String countryCode,
        String city
) {
    public static AdminUniversityResult of(University university) {
        return new AdminUniversityResult(
                university.getId() != null ? university.getId().value() : null,
                university.getName(),
                university.getLocalName(),
                university.getCountryCode().value(),
                university.getCity()
        );
    }
}
