package com.typeverse.service;

import com.typeverse.dto.*;
import com.typeverse.entity.*;
import com.typeverse.exception.BusinessException;
import com.typeverse.exception.ResourceNotFoundException;
import com.typeverse.repository.PlayerRepository;
import com.typeverse.repository.RaceRepository;
import com.typeverse.repository.RoomRepository;
import com.typeverse.runtime.ActivePlayerRaceState;
import com.typeverse.runtime.ActiveRaceState;
import com.typeverse.runtime.ActiveRoomState;
import com.typeverse.runtime.ActiveRoomStore;
import com.typeverse.websocket.RoomBroadcastService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

@Service
public class RaceService {

    private static final Logger log = LoggerFactory.getLogger(RaceService.class);

    private final RaceRepository raceRepository;
    private final RoomRepository roomRepository;
    private final PlayerRepository playerRepository;
    private final SentenceService sentenceService;
    private final ResultService resultService;
    private final ActiveRoomStore activeRoomStore;
    private final TypingValidator typingValidator;
    private final ProgressCalculator progressCalculator;
    private final RoomBroadcastService broadcastService;

    public RaceService(RaceRepository raceRepository,
                       RoomRepository roomRepository,
                       SentenceService sentenceService,
                       ResultService resultService,
                       ActiveRoomStore activeRoomStore,
                       TypingValidator typingValidator,
                       ProgressCalculator progressCalculator,
                       RoomBroadcastService broadcastService) {
        this(raceRepository, roomRepository, null, sentenceService, resultService, activeRoomStore, typingValidator, progressCalculator, broadcastService);
    }

    @Autowired
    public RaceService(RaceRepository raceRepository,
                       RoomRepository roomRepository,
                       PlayerRepository playerRepository,
                       SentenceService sentenceService,
                       ResultService resultService,
                       ActiveRoomStore activeRoomStore,
                       TypingValidator typingValidator,
                       ProgressCalculator progressCalculator,
                       RoomBroadcastService broadcastService) {
        this.raceRepository = raceRepository;
        this.roomRepository = roomRepository;
        this.playerRepository = playerRepository;
        this.sentenceService = sentenceService;
        this.resultService = resultService;
        this.activeRoomStore = activeRoomStore;
        this.typingValidator = typingValidator;
        this.progressCalculator = progressCalculator;
        this.broadcastService = broadcastService;
    }

    /**
     * Prepares and starts a race for an active room.
     */
    @Transactional
    public ActiveRaceState startRace(String roomCode, String requestingPlayerId) {
        return startRace(roomCode, requestingPlayerId, null);
    }

    @Transactional
    public ActiveRaceState startRace(String roomCode, String requestingPlayerId, Long requestingUserId) {
        String codeUpper = roomCode.toUpperCase().trim();
        ActiveRoomState roomState = activeRoomStore.getRoom(codeUpper)
                .orElseThrow(() -> new ResourceNotFoundException("Active room not found: " + codeUpper));

        boolean isHostByPlayerId = (requestingPlayerId != null && requestingPlayerId.equals(roomState.getHostPlayerId()));
        boolean isHostByUserId = (requestingUserId != null && roomState.getHostUserId() != null && requestingUserId.equals(roomState.getHostUserId()));

        Room dbRoom = null;
        boolean isHostInDb = false;
        if (!isHostByPlayerId && !isHostByUserId) {
            dbRoom = roomRepository.findByRoomCode(codeUpper).orElse(null);
            if (dbRoom != null && playerRepository != null) {
                if (roomState.getHostUserId() == null) {
                    playerRepository.findByRoomIdOrderByJoinedAtAsc(dbRoom.getId()).stream()
                            .filter(Player::isHost)
                            .findFirst()
                            .ifPresent(hostP -> {
                                if (hostP.getUserId() != null) {
                                    roomState.setHostUserId(hostP.getUserId());
                                }
                            });
                }
                if (requestingUserId != null) {
                    isHostInDb = playerRepository.findByRoomIdOrderByJoinedAtAsc(dbRoom.getId()).stream()
                            .anyMatch(p -> p.isHost() && requestingUserId.equals(p.getUserId()));
                }
                if (!isHostInDb && requestingPlayerId != null) {
                    isHostInDb = playerRepository.findByPlayerId(requestingPlayerId)
                            .map(Player::isHost)
                            .orElse(false);
                }
            }
        }

        if (!isHostByPlayerId && !isHostByUserId && !isHostInDb) {
            String safeCode = codeUpper.replaceAll("[\\r\\n\\t]", "_");
            String safeReqPlayer = requestingPlayerId != null ? requestingPlayerId.replaceAll("[\\r\\n\\t]", "_") : "null";
            log.warn("Unauthorized startRace attempt for room {}: requestingPlayerId={}, requestingUserId={}, hostPlayerId={}, hostUserId={}",
                    safeCode, safeReqPlayer, requestingUserId, roomState.getHostPlayerId(), roomState.getHostUserId());
            throw new BusinessException("Only the room host can initiate race start");
        }

        if (roomState.getCurrentPlayerCount() < 2) {
            throw new BusinessException("At least 2 players are required to start a race");
        }

        if (roomState.getStatus() == RoomStatus.RUNNING) {
            throw new BusinessException("Race is already in progress");
        }

        Room room = (dbRoom != null) ? dbRoom : roomRepository.findByRoomCode(codeUpper)
                .orElseThrow(() -> new ResourceNotFoundException("Database room not found: " + codeUpper));

        // 1. Select shared sentence
        Sentence sentence = sentenceService.getRandomSentence();

        // 2. Persist race entity
        Race race = new Race(room.getId(), sentence.getId());
        race.setStatus(RaceStatus.RUNNING);
        race.setStartedAt(LocalDateTime.now());
        Race savedRace = raceRepository.save(race);

        // 3. Update room state
        room.setStatus(RoomStatus.RUNNING);
        roomRepository.save(room);
        roomState.setStatus(RoomStatus.RUNNING);

        // 4. Initialize ActiveRaceState
        ActiveRaceState activeRace = new ActiveRaceState(savedRace.getId(), room.getId(), codeUpper, sentence.getContent());
        for (Map.Entry<String, String> entry : roomState.getPlayerDisplayNames().entrySet()) {
            String pId = entry.getKey();
            String pName = entry.getValue();
            Long pUserId = roomState.getPlayerUserId(pId);
            if (pUserId == null && playerRepository != null) {
                pUserId = playerRepository.findByPlayerId(pId).map(Player::getUserId).orElse(null);
            }
            activeRace.addPlayer(pId, pName, pUserId);
        }
        activeRace.startRace(LocalDateTime.now());

        roomState.setActiveRaceState(activeRace);
        activeRoomStore.registerRace(activeRace);

        // 5. Broadcast RACE_START event with complete participants list
        RaceStartMessage startMessage = new RaceStartMessage(
                activeRace.getRaceId(),
                codeUpper,
                sentence.getContent(),
                sentence.getCharacterCount(),
                3, // 3 seconds visual countdown
                roomState.getParticipants()
        );
        broadcastService.broadcastToRoom(codeUpper, startMessage);

        String safeCode = codeUpper.replaceAll("[\\r\\n\\t]", "_");
        log.info("Race started for room {} (Race ID: {}, Sentence Length: {})",
                safeCode, savedRace.getId(), sentence.getCharacterCount());

        return activeRace;
    }

    /**
     * Processes live typing input from a participant.
     */
    public void processTypingInput(String playerId, TypingInputMessage message) {
        if (message == null || message.getRaceId() == null) {
            return;
        }

        ActiveRaceState raceState = activeRoomStore.getRace(message.getRaceId()).orElse(null);
        if (raceState == null || !raceState.isRunning()) {
            log.debug("Typing input ignored: Race {} is not running", message.getRaceId());
            return;
        }

        ActivePlayerRaceState playerState = raceState.getPlayerState(playerId);
        if (playerState == null || playerState.isFinished()) {
            return;
        }

        // Sequence deduplication
        if (message.getSequence() > 0 && message.getSequence() <= playerState.getLastSequence()) {
            log.debug("Duplicate or out-of-order keystroke ignored for player {}", playerId);
            return;
        }

        String targetSentence = raceState.getSentence();
        int currentCorrect = playerState.getCorrectCharacters();
        boolean isCorrect;
        int newCorrect;
        boolean isCompleted;

        if ("BUFFER".equalsIgnoreCase(message.getAction())) {
            var validation = typingValidator.validateTextBuffer(targetSentence, message.getValue());
            isCorrect = validation.isCharacterCorrect();
            newCorrect = validation.updatedCorrectCharacters();
            isCompleted = validation.isCompleted();
        } else {
            char typedChar = (message.getValue() != null && !message.getValue().isEmpty())
                    ? message.getValue().charAt(0) : '\0';
            var validation = typingValidator.validateCharacter(targetSentence, currentCorrect, typedChar);
            isCorrect = validation.isCharacterCorrect();
            newCorrect = validation.updatedCorrectCharacters();
            isCompleted = validation.isCompleted();
        }

        LocalDateTime now = LocalDateTime.now();
        double progress = progressCalculator.calculateProgress(newCorrect, targetSentence.length());
        double wpm = progressCalculator.calculateWpm(newCorrect, raceState.getStartedAt(), now);
        int totalKeys = playerState.getTotalKeystrokes() + 1;
        int correctKeys = isCorrect ? (playerState.getTotalKeystrokes() - playerState.getErrorKeystrokes() + 1)
                : (playerState.getTotalKeystrokes() - playerState.getErrorKeystrokes());
        double accuracy = progressCalculator.calculateAccuracy(correctKeys, totalKeys);

        playerState.recordKeyStroke(isCorrect, newCorrect, progress, wpm, accuracy, message.getSequence());

        // Broadcast progress update to all racers in room
        PlayerProgressMessage progressMessage = new PlayerProgressMessage(
                playerId,
                playerState.getDisplayName(),
                newCorrect,
                targetSentence.length(),
                progress,
                wpm,
                accuracy
        );
        broadcastService.broadcastToRoom(raceState.getRoomCode(), progressMessage);

        // Check if finished
        if (isCompleted || progress >= 1.0) {
            handlePlayerFinish(raceState, playerId, playerState);
        }
    }

    /**
     * Concurrency-safe atomic race termination.
     */
    private void handlePlayerFinish(ActiveRaceState raceState, String playerId, ActivePlayerRaceState playerState) {
        LocalDateTime finishTime = LocalDateTime.now();

        // Atomically transition from RUNNING -> FINISHED
        boolean won = raceState.tryFinishRace(playerId, finishTime);
        if (won) {
            log.info("Player {} won race {} in room {}", playerId, raceState.getRaceId(), raceState.getRoomCode());
            finalizeRace(raceState, playerId);
        }
    }

    @Transactional
    public void finalizeRace(ActiveRaceState raceState, String winnerPlayerId) {
        try {
            // Update race persistence
            raceRepository.findById(raceState.getRaceId()).ifPresent(race -> {
                race.setStatus(RaceStatus.FINISHED);
                race.setFinishedAt(LocalDateTime.now());
                race.setWinnerPlayerId(winnerPlayerId);
                raceRepository.save(race);
            });

            // Update room persistence
            roomRepository.findByRoomCode(raceState.getRoomCode()).ifPresent(room -> {
                room.setStatus(RoomStatus.FINISHED);
                roomRepository.save(room);
            });

            // Freeze and persist results
            resultService.saveRaceResults(raceState);

            // Fetch formatted standings
            RaceResultResponse standings = resultService.getRaceResults(raceState.getRaceId(), raceState.getRoomCode());

            // Broadcast RACE_FINISHED
            RaceFinishedMessage finishedMessage = new RaceFinishedMessage(
                    raceState.getRaceId(),
                    raceState.getRoomCode(),
                    winnerPlayerId,
                    standings.getWinnerDisplayName(),
                    standings.getStandings()
            );
            broadcastService.broadcastToRoom(raceState.getRoomCode(), finishedMessage);

            // Update active room status
            activeRoomStore.getRoom(raceState.getRoomCode()).ifPresent(r -> r.setStatus(RoomStatus.FINISHED));

        } catch (Exception e) {
            log.error("Error finalizing race {}: ", raceState.getRaceId(), e);
        }
    }
}