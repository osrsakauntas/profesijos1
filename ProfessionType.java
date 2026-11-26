package com.server.professions.profession;

import java.util.Locale;
import java.util.Optional;

public enum ProfessionType {
    FARMER,
    BLACKSMITH,
    ENCHANTER,
    BAKER,
    MERCHANT,
    ARCHITECT,
    FISHERMAN,
    LYDERIS;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String commandName() {
        return switch (this) {
            case FARMER -> "ūkininkas";
            case BLACKSMITH -> "kalvis";
            case ENCHANTER -> "būrėjas";
            case BAKER -> "kepėjas";
            case MERCHANT -> "pirklys";
            case ARCHITECT -> "architektas";
            case FISHERMAN -> "žvejys";
            case LYDERIS -> "lyderis";
        };
    }

    public static Optional<ProfessionType> from(String value) {
        if (value == null) {
            return Optional.empty();
        }
        switch (value.toLowerCase(Locale.ROOT)) {
            case "ūkininkas", "ukininkas" -> {
                return Optional.of(FARMER);
            }
            case "kalvis" -> {
                return Optional.of(BLACKSMITH);
            }
            case "būrėjas", "burejas" -> {
                return Optional.of(ENCHANTER);
            }
            case "kepėjas", "kepejas" -> {
                return Optional.of(BAKER);
            }
            case "pirklys" -> {
                return Optional.of(MERCHANT);
            }
            case "architektas" -> {
                return Optional.of(ARCHITECT);
            }
            case "žvejys", "zvejys" -> {
                return Optional.of(FISHERMAN);
            }
            case "lyderis" -> {
                return Optional.of(LYDERIS);
            }
        }
        try {
            return Optional.of(valueOf(value.toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException ignored) {
            return Optional.empty();
        }
    }
}