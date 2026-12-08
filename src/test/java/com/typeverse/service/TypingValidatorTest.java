package com.typeverse.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TypingValidatorTest {

    private TypingValidator validator;
    private final String sentence = "CAT";

    @BeforeEach
    void setUp() {
        validator = new TypingValidator();
    }

    @Test
    @DisplayName("Should advance correct character count when matching character is typed")
    void shouldAdvanceWhenCorrectCharacter() {
        var result = validator.validateCharacter(sentence, 0, 'C');

        assertTrue(result.isValid());
        assertTrue(result.isCharacterCorrect());
        assertEquals(1, result.updatedCorrectCharacters());
        assertFalse(result.isCompleted());
    }

    @Test
    @DisplayName("Should not advance count when wrong character is typed")
    void shouldNotAdvanceWhenWrongCharacter() {
        var result = validator.validateCharacter(sentence, 0, 'X');

        assertTrue(result.isValid());
        assertFalse(result.isCharacterCorrect());
        assertEquals(0, result.updatedCorrectCharacters());
        assertFalse(result.isCompleted());
    }

    @Test
    @DisplayName("Should recognize sentence completion on final correct character")
    void shouldDetectCompletion() {
        var r1 = validator.validateCharacter(sentence, 0, 'C');
        var r2 = validator.validateCharacter(sentence, r1.updatedCorrectCharacters(), 'A');
        var r3 = validator.validateCharacter(sentence, r2.updatedCorrectCharacters(), 'T');

        assertTrue(r3.isCompleted());
        assertEquals(3, r3.updatedCorrectCharacters());
    }

    @Test
    @DisplayName("Should validate text buffer properly")
    void shouldValidateTextBuffer() {
        var validBuffer = validator.validateTextBuffer("The quick brown fox", "The quick");
        assertTrue(validBuffer.isCharacterCorrect());
        assertEquals(9, validBuffer.updatedCorrectCharacters());

        var invalidBuffer = validator.validateTextBuffer("The quick brown fox", "The quik");
        assertFalse(invalidBuffer.isCharacterCorrect());
        assertEquals(7, invalidBuffer.updatedCorrectCharacters());
    }
}
