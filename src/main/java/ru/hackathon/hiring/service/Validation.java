package ru.hackathon.hiring.service;

import ru.hackathon.hiring.domain.TextNormalizer;
import ru.hackathon.hiring.domain.error.ValidationException;

import java.math.BigDecimal;

final class Validation {

    private static final BigDecimal MAX_SALARY = new BigDecimal("1000000000000");
    private static final int MAX_SALARY_SCALE = 6;

    private Validation() {
    }

    static String requireText(String field, String value) {
        if (value == null) {
            throw new ValidationException("Поле " + field + " обязательно и не может быть пустым");
        }
        if (!hasValidUnicode(value)) {
            throw new ValidationException("Поле " + field + " содержит недопустимые символы");
        }
        String normalized = TextNormalizer.strip(value);
        if (normalized.isEmpty()) {
            throw new ValidationException("Поле " + field + " обязательно и не может быть пустым");
        }
        return normalized;
    }

    private static boolean hasValidUnicode(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\0') {
                return false;
            }
            if (Character.isHighSurrogate(c)) {
                if (i + 1 >= value.length() || !Character.isLowSurrogate(value.charAt(i + 1))) {
                    return false;
                }
                i++;
            } else if (Character.isLowSurrogate(c)) {
                return false;
            }
        }
        return true;
    }

    static int requireNonNegative(String field, Integer value) {
        if (value == null || value < 0) {
            throw new ValidationException("Поле " + field + " обязательно и должно быть целым числом от 0");
        }
        return value;
    }

    static BigDecimal requirePositiveAmount(String field, BigDecimal value) {
        if (value == null || value.signum() <= 0) {
            throw new ValidationException("Поле " + field + " обязательно и должно быть положительным числом");
        }
        if (value.compareTo(MAX_SALARY) > 0) {
            throw new ValidationException("Поле " + field + " превышает допустимый предел");
        }
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() > MAX_SALARY_SCALE) {
            throw new ValidationException("Поле " + field + " содержит слишком много знаков после запятой");
        }
        return normalized.scale() < 0 ? normalized.setScale(0) : normalized;
    }
}
