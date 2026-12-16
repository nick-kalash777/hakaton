package ru.hackathon.hiring.domain.error;

public final class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
