package com.typeverse.service;

import com.typeverse.entity.Sentence;
import com.typeverse.repository.SentenceRepository;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class SentenceService {

    private static final Logger log = LoggerFactory.getLogger(SentenceService.class);

    private final SentenceRepository sentenceRepository;
    private volatile List<Sentence> cachedSentences = List.of();

    private static final List<String> DEFAULT_SENTENCES = List.of(
            "The quick brown fox jumps over the lazy dog while the autumn wind gently rustles through the golden trees.",
            "In the world of software engineering, simplicity and clear abstractions often outperform premature complexity.",
            "Concurrency control and atomic state transitions ensure that every participant experiences a fair and reliable race.",
            "Typing fast requires rhythm, patience, and unwavering focus on the upcoming words before your fingers strike.",
            "Distributed architectures offer incredible scale, but mastering the fundamentals of a modular monolith comes first.",
            "Clean code reads like well-written prose, revealing the author's intent without forcing the reader to guess.",
            "Every great programmer started by debugging small errors one line at a time until complex systems made sense.",
            "Real-time multiplayer games rely on low-latency WebSocket frames to keep every player synchronized on screen.",
            "A well-indexed database table turns a slow sequential scan into a millisecond lookup under heavy traffic.",
            "Accuracy matters more than raw speed because fixing a single mistake breaks your rhythm and costs precious seconds.",
            "Stateless authentication tokens allow backend servers to scale horizontally without sharing session memory.",
            "Morning sunlight spilled across the wooden desk as the espresso machine hissed quietly in the corner cafe.",
            "Astronomers study faint ripples of starlight that traveled across millions of light-years to reach our telescopes.",
            "Consistent daily practice builds muscle memory faster than occasional marathons, whether coding or playing piano.",
            "Good architecture makes the easy path secure and keeps future changes isolated to a single module."
    );

    public SentenceService(SentenceRepository sentenceRepository) {
        this.sentenceRepository = sentenceRepository;
    }

    @PostConstruct
    @Transactional
    public void seedInitialSentencesIfEmpty() {
        try {
            if (sentenceRepository.count() == 0) {
                log.info("Seeding initial sentences catalogue...");
                for (String text : DEFAULT_SENTENCES) {
                    sentenceRepository.save(new Sentence(text));
                }
                log.info("Seeded {} sentences successfully.", DEFAULT_SENTENCES.size());
            }
            cachedSentences = List.copyOf(sentenceRepository.findAll());
        } catch (Exception e) {
            log.warn("Database initialization check deferred: {}", e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public Sentence getRandomSentence() {
        List<Sentence> snapshot = cachedSentences;
        if (snapshot.isEmpty()) {
            snapshot = sentenceRepository.findAll();
            if (!snapshot.isEmpty()) {
                cachedSentences = List.copyOf(snapshot);
            }
        }
        if (!snapshot.isEmpty()) {
            return snapshot.get(ThreadLocalRandom.current().nextInt(snapshot.size()));
        }
        return sentenceRepository.findRandomSentence().orElseGet(() -> {
            int randomIndex = ThreadLocalRandom.current().nextInt(DEFAULT_SENTENCES.size());
            return new Sentence(DEFAULT_SENTENCES.get(randomIndex));
        });
    }

    @Transactional(readOnly = true)
    public Sentence getById(Long id) {
        return sentenceRepository.findById(id).orElseGet(() -> getRandomSentence());
    }
}