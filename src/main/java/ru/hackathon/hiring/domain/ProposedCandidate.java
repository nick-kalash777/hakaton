package ru.hackathon.hiring.domain;

public record ProposedCandidate(String applicationId, ApplicationStatus status, Candidate candidate) {
}
