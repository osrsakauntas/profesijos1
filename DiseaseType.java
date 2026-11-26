package com.server.professions.disease;

import lombok.Getter;

@Getter
public enum DiseaseType {
    COLD("Peršalimas", "ilgai būnant šaltyje ar lietuje", "čiaudulį ir šaltkrėtį", "Vaistai nuo peršalimo", 2, "SLOWNESS", 2, true),
    MIGRAINE("Migrena", "ilgai būnant ryškioje saulėje aukštai kalnuose", "stiprų galvos skausmą", "Vaistai nuo migrenos", 2, "BLINDNESS", 0, false),
    FOOD_POISONING("Apsinuodijimas", "ilgai keliaujant per pelkes lietuje", "pykinimą ir pilvo raižymą", "Vaistai nuo apsinuodijimo", 2, "NAUSEA", 1, false),
    ALLERGY("Alergija", "keliaujant per gėlių laukus", "čiaudulį ir akių perštėjimą", "Vaistai nuo alergijos", 1, "WEAKNESS", 1, false),
    COUGH("Kosulys", "ilgai būnant giliuose urvuose", "gerklės perštėjimą ir kosulį", "Vaistai nuo kosulio", 2, "SLOWNESS", 1, true),
    FATIGUE("Nuovargis", "ilgai bėgant be poilsio", "silpnumą ir sunkias kojas", "Vaistai nuo nuovargio", 1, "SLOWNESS", 2, false),
    SUNSTROKE("Saulės smūgis", "ilgai būnant dideliame karštyje", "svaigimą ir didelį troškulį", "Vaistai nuo saulės smūgio", 2, "BLINDNESS", 0, false);

    private final String displayName;
    private final String infectionCause;
    private final String symptoms;
    private final String medicineName;
    private final int requiredDoses;
    private final String effectType;
    private final int effectAmplifier;
    private final boolean contagious;

    DiseaseType(String displayName, String infectionCause, String symptoms, String medicineName, int requiredDoses, String effectType, int effectAmplifier, boolean contagious) {
        this.displayName = displayName;
        this.infectionCause = infectionCause;
        this.symptoms = symptoms;
        this.medicineName = medicineName;
        this.requiredDoses = requiredDoses;
        this.effectType = effectType;
        this.effectAmplifier = effectAmplifier;
        this.contagious = contagious;
    }
}