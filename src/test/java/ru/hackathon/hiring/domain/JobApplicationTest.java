package ru.hackathon.hiring.domain;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.hackathon.hiring.domain.error.ConflictException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JobApplicationTest {

    @ParameterizedTest
    @CsvSource({
        "ACCEPT, PROPOSED, ACCEPTED",
        "REJECT, PROPOSED, REJECTED",
        "CONFIRM_OFFER, ACCEPTED, OFFER_CONFIRMED",
        "START, OFFER_CONFIRMED, STARTED"
    })
    void allowsTransitionOnlyFromSourceStatus(ApplicationTransition transition, ApplicationStatus from,
            ApplicationStatus to) {
        for (ApplicationStatus status : ApplicationStatus.values()) {
            JobApplication application = new JobApplication("A1", "V1", "K1", status);

            if (status == from) {
                assertEquals(to, application.apply(transition).status());
            } else {
                assertThrows(ConflictException.class, () -> application.apply(transition));
            }
        }
    }
}
