package com.typeverse.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ProgressCalculatorTest {

    private ProgressCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new ProgressCalculator();
    }

    @Test
    @DisplayName("Should accurately calculate progress percentage")
    void shouldCalculateProgress() {
        assertEquals(0.5, calculator.calculateProgress(50, 100));
        assertEquals(0.3333, calculator.calculateProgress(1, 3));
        assertEquals(1.0, calculator.calculateProgress(100, 100));
        assertEquals(0.0, calculator.calculateProgress(0, 100));
    }

    @Test
    @DisplayName("Should accurately calculate WPM with 5 chars per word standard")
    void shouldCalculateWpm() {
        LocalDateTime start = LocalDateTime.now().minusSeconds(60); // 1 minute
        LocalDateTime now = LocalDateTime.now();

        // 250 characters = 50 words in 1 minute = 50 WPM
        double wpm = calculator.calculateWpm(250, start, now);
        assertEquals(50.0, wpm, 1.0);
    }

    @Test
    @DisplayName("Should accurately calculate typing accuracy percentage")
    void shouldCalculateAccuracy() {
        assertEquals(100.0, calculator.calculateAccuracy(10, 10));
        assertEquals(80.0, calculator.calculateAccuracy(8, 10));
        assertEquals(100.0, calculator.calculateAccuracy(0, 0));
    }
}
