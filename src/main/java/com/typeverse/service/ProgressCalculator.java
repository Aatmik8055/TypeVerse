package com.typeverse.service;

import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Component
public class ProgressCalculator {

    /**
     * Calculates progress fraction between 0.0 and 1.0.
     */
    public double calculateProgress(int correctCharacters, int totalCharacters) {
        if (totalCharacters <= 0 || correctCharacters <= 0) {
            return 0.0;
        }
        double progress = (double) correctCharacters / totalCharacters;
        if (progress > 1.0) {
            return 1.0;
        }
        return Math.round(progress * 10000.0) / 10000.0;
    }

    /**
     * Calculates Words Per Minute (WPM) using the standard 5 characters = 1 word formula.
     */
    public double calculateWpm(int correctCharacters, LocalDateTime startTime, LocalDateTime currentTime) {
        if (correctCharacters <= 0 || startTime == null || currentTime == null) {
            return 0.0;
        }

        ZoneId zone = ZoneId.systemDefault();
        long secondsElapsed = Duration.between(startTime.atZone(zone), currentTime.atZone(zone)).toSeconds();
        if (secondsElapsed <= 0) {
            return 0.0;
        }

        double minutesElapsed = secondsElapsed / 60.0;
        double words = correctCharacters / 5.0;
        double wpm = words / minutesElapsed;

        return Math.round(wpm * 10.0) / 10.0;
    }

    /**
     * Calculates accuracy percentage.
     */
    public double calculateAccuracy(int correctKeystrokes, int totalKeystrokes) {
        if (totalKeystrokes <= 0) {
            return 100.0;
        }
        if (correctKeystrokes <= 0) {
            return 0.0;
        }
        double accuracy = ((double) correctKeystrokes / totalKeystrokes) * 100.0;
        if (accuracy > 100.0) {
            return 100.0;
        }
        return Math.round(accuracy * 10.0) / 10.0;
    }
}