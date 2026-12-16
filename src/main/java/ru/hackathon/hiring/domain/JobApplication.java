package ru.hackathon.hiring.domain;

import ru.hackathon.hiring.domain.error.ConflictException;

public record JobApplication(
        String applicationId,
        String vacancyId,
        String candidateId,
        ApplicationStatus status) {

    public JobApplication apply(ApplicationTransition transition) {
        if (status != transition.from()) {
            throw new ConflictException("Кандидатура " + applicationId + " в статусе " + status.code()
                    + ", для операции нужен статус " + transition.from().code());
        }
        return new JobApplication(applicationId, vacancyId, candidateId, transition.to());
    }
}
