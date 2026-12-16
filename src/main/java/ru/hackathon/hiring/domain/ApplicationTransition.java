package ru.hackathon.hiring.domain;

public enum ApplicationTransition {
    ACCEPT(ApplicationStatus.PROPOSED, ApplicationStatus.ACCEPTED),
    REJECT(ApplicationStatus.PROPOSED, ApplicationStatus.REJECTED),
    CONFIRM_OFFER(ApplicationStatus.ACCEPTED, ApplicationStatus.OFFER_CONFIRMED),
    START(ApplicationStatus.OFFER_CONFIRMED, ApplicationStatus.STARTED);

    private final ApplicationStatus from;
    private final ApplicationStatus to;

    ApplicationTransition(ApplicationStatus from, ApplicationStatus to) {
        this.from = from;
        this.to = to;
    }

    public ApplicationStatus from() {
        return from;
    }

    public ApplicationStatus to() {
        return to;
    }
}
