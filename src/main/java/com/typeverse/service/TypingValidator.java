package com.typeverse.service;

import org.springframework.stereotype.Component;

@Component
public class TypingValidator {

    public record ValidationResult(
            boolean isValid,
            boolean isCharacterCorrect,
            int updatedCorrectCharacters,
            boolean isCompleted,
            String message
    ) {}

    /**
     * Validates a single character input event against the active race sentence.
     */
    public ValidationResult validateCharacter(String targetSentence, int currentCorrectChars, char inputChar) {
        if (targetSentence == null || targetSentence.isEmpty()) {
            return new ValidationResult(false, false, currentCorrectChars, false, "Sentence is empty");
        }

        if (currentCorrectChars >= targetSentence.length()) {
            return new ValidationResult(true, true, currentCorrectChars, true, "Sentence already completed");
        }

        char expectedChar = targetSentence.charAt(currentCorrectChars);
        if (expectedChar == inputChar) {
            int newCorrectChars = currentCorrectChars + 1;
            boolean completed = newCorrectChars >= targetSentence.length();
            return new ValidationResult(true, true, newCorrectChars, completed, "Correct character");
        } else {
            return new ValidationResult(true, false, currentCorrectChars, false,
                    "Incorrect character: expected '" + expectedChar + "', received '" + inputChar + "'");
        }
    }

    /**
     * Validates a full typed buffer (e.g. from an HTML input change event).
     */
    public ValidationResult validateTextBuffer(String targetSentence, String typedBuffer) {
        if (targetSentence == null) {
            return new ValidationResult(false, false, 0, false, "Sentence is null");
        }
        if (typedBuffer == null || typedBuffer.isEmpty()) {
            return new ValidationResult(true, true, 0, false, "Empty buffer");
        }

        int matchLength = 0;
        int checkLimit = Math.min(targetSentence.length(), typedBuffer.length());

        for (int i = 0; i < checkLimit; i++) {
            if (targetSentence.charAt(i) == typedBuffer.charAt(i)) {
                matchLength++;
            } else {
                break;
            }
        }

        boolean allTypedMatched = (matchLength == typedBuffer.length());
        boolean completed = (matchLength >= targetSentence.length());

        return new ValidationResult(
                true,
                allTypedMatched,
                matchLength,
                completed,
                allTypedMatched ? "Buffer valid" : "Typo detected in buffer"
        );
    }
}