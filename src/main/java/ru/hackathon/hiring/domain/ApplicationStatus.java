package ru.hackathon.hiring.domain;

import java.util.Locale;

public enum ApplicationStatus {
    PROPOSED,
    ACCEPTED,
    REJECTED,
    OFFER_CONFIRMED,
    STARTED;

    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }
}
