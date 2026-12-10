package com.typeverse.service;

import com.typeverse.dto.RaceResultResponse;
import com.typeverse.entity.Player;
import com.typeverse.entity.RaceResult;
import com.typeverse.exception.ResourceNotFoundException;
import com.typeverse.repository.PlayerRepository;
import com.typeverse.repository.RaceResultRepository;
import com.typeverse.runtime.ActivePlayerRaceState;
import com.typeverse.runtime.ActiveRaceState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class ResultService {

    private static final Logger log = LoggerFactory.getLogger(ResultService.class);

    private final RaceResultRepository raceResultRepository;
    private final PlayerRepository playerRepository;
    private final UserService userService;

    public ResultService(RaceResultRepository raceResultRepository) {
        this(raceResultRepository, null, null);
    }

    @Autowired
    public ResultService(RaceResultRepository raceResultRepository,
                         PlayerRepository playerRepository,
                         UserService userService) {
        this.raceResultRepository = raceResultRepository;
        this.playerRepository = playerRepository;
        this.userService = userService;
    }

    /**
     * Freezes and persists the final result snapshot for all participants in a completed race,
     * calculating backend rankings and updating persistent user statistics.
     */
    @Transactional
    public List<RaceResult> saveRaceResults(ActiveRaceState raceState) {
        log.info("Persisting race results for raceId: {}", raceState.getRaceId());
        if (raceState.areResultsSaved()) {
            log.info("Race results already saved for raceId: {}", raceState.getRaceId());
            return raceResultRepository.findByRaceIdOrderByFinishRankAsc(raceState.getRaceId());
        }
        raceState.markResultsSaved();

        String winnerId = raceState.getWinnerPlayerId();

        // 1. Sort participants to establish authoritative ranking on backend
        List<ActivePlayerRaceState> sortedPlayers = new ArrayList<>(raceState.getAllPlayerStates());
        sortedPlayers.sort((p1, p2) -> {
            boolean p1Winner = p1.getPlayerId().equals(winnerId);
            boolean p2Winner = p2.getPlayerId().equals(winnerId);
            if (p1Winner != p2Winner) {
                return p1Winner ? -1 : 1;
            }

            boolean p1Completed = p1.isFinished() || Double.compare(p1.getProgress(), 1.0) >= 0;
            boolean p2Completed = p2.isFinished() || Double.compare(p2.getProgress(), 1.0) >= 0;
            if (p1Completed != p2Completed) {
                return p1Completed ? -1 : 1;
            }

            if (p1Completed && p2Completed && p1.getCompletedAt() != null && p2.getCompletedAt() != null) {
                int timeCmp = p1.getCompletedAt().compareTo(p2.getCompletedAt());
                if (timeCmp != 0) return timeCmp;
            }

            int progCmp = Double.compare(p2.getProgress(), p1.getProgress());
            if (progCmp != 0) return progCmp;

            int wpmCmp = Double.compare(p2.getWpm(), p1.getWpm());
            if (wpmCmp != 0) return wpmCmp;

            int accCmp = Double.compare(p2.getAccuracy(), p1.getAccuracy());
            if (accCmp != 0) return accCmp;

            return p1.getPlayerId().compareTo(p2.getPlayerId());
        });

        List<RaceResult> resultsToSave = new ArrayList<>();
        int rank = 1;

        for (ActivePlayerRaceState playerState : sortedPlayers) {
            int currentRank = rank++;
            boolean isWinner = (currentRank == 1);
            boolean completed = isWinner || playerState.isFinished() || playerState.getProgress() >= 1.0;
            LocalDateTime completedAt = playerState.getCompletedAt();
            if (completed && completedAt == null) {
                completedAt = LocalDateTime.now();
            }

            // Resolve userId: check playerState first, then fallback to database Player
            Long userId = playerState.getUserId();
            if (userId == null && playerRepository != null) {
                userId = playerRepository.findByPlayerId(playerState.getPlayerId())
                        .map(Player::getUserId)
                        .orElse(null);
            }

            // Prevent duplicate records for the same (raceId, playerId)
            Optional<RaceResult> existingOpt = raceResultRepository.findByRaceIdAndPlayerId(
                    raceState.getRaceId(), playerState.getPlayerId());

            boolean isNewRecord = existingOpt.isEmpty();
            RaceResult result = existingOpt.orElseGet(RaceResult::new);
            result.setRaceId(raceState.getRaceId());
            result.setUserId(userId);
            result.setPlayerId(playerState.getPlayerId());
            result.setDisplayName(playerState.getDisplayName());
            result.setCorrectCharacters(playerState.getCorrectCharacters());
            result.setProgress(playerState.getProgress());
            result.setWpm(playerState.getWpm());
            result.setAccuracy(playerState.getAccuracy());
            result.setWinner(isWinner);
            result.setCompleted(completed);
            result.setCompletedAt(completedAt);
            result.setFinishRank(currentRank);
            if (result.getCreatedAt() == null) {
                result.setCreatedAt(LocalDateTime.now());
            }

            resultsToSave.add(result);

            // Update user statistics atomically for authenticated users only on first recording
            if (isNewRecord && userId != null && userService != null) {
                try {
                    userService.updateUserRaceStats(userId, playerState.getWpm(), playerState.getAccuracy(), isWinner);
                } catch (Exception e) {
                    log.error("Failed to update user stats for userId {}: {}", userId, e.getMessage());
                }
            }
        }

        return raceResultRepository.saveAll(resultsToSave);
    }

    /**
     * Retrieves the standings response for a completed race ordered by finishRank.
     */
    @Transactional(readOnly = true)
    public RaceResultResponse getRaceResults(Long raceId, String roomCode) {
        List<RaceResult> results = raceResultRepository.findByRaceIdOrderByFinishRankAsc(raceId);
        if (results.isEmpty()) {
            results = raceResultRepository.findByRaceIdOrderByProgressDescWpmDesc(raceId);
        }
        if (results.isEmpty()) {
            throw new ResourceNotFoundException("No results found for race ID: " + raceId);
        }

        String winnerId = null;
        String winnerName = null;

        List<RaceResultResponse.PlayerResultDto> standings = new ArrayList<>();

        for (RaceResult r : results) {
            if (r.isWinner()) {
                winnerId = r.getPlayerId();
                winnerName = r.getDisplayName();
            }
            int rank = r.getFinishRank() != null ? r.getFinishRank() : (r.isWinner() ? 1 : standings.size() + 1);
            standings.add(new RaceResultResponse.PlayerResultDto(
                    r.getPlayerId(),
                    r.getDisplayName(),
                    rank,
                    r.getProgress(),
                    r.getCorrectCharacters(),
                    r.getWpm(),
                    r.getAccuracy(),
                    r.isWinner()
            ));
        }

        standings.sort(Comparator.comparingInt(RaceResultResponse.PlayerResultDto::rank));

        return new RaceResultResponse(
                raceId,
                roomCode,
                winnerId,
                winnerName,
                results.get(0).getCreatedAt(),
                standings
        );
    }
}