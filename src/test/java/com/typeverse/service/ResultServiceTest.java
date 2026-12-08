package com.typeverse.service;

import com.typeverse.dto.RaceResultResponse;
import com.typeverse.entity.RaceResult;
import com.typeverse.repository.RaceResultRepository;
import com.typeverse.runtime.ActiveRaceState;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ResultServiceTest {

    @Mock
    private RaceResultRepository raceResultRepository;

    private ResultService resultService;

    @BeforeEach
    void setUp() {
        resultService = new ResultService(raceResultRepository);
    }

    @Test
    @DisplayName("Should save race results snapshot for each participant")
    void shouldSaveRaceResults() {
        ActiveRaceState activeRace = new ActiveRaceState(50L, 1L, "TR5555", "Hello");
        activeRace.addPlayer("p-1", "Alice");
        activeRace.addPlayer("p-2", "Bob");
        activeRace.startRace(LocalDateTime.now());
        activeRace.tryFinishRace("p-1", LocalDateTime.now());

        when(raceResultRepository.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));

        List<RaceResult> saved = resultService.saveRaceResults(activeRace);

        assertEquals(2, saved.size());
        verify(raceResultRepository, times(1)).saveAll(anyList());
    }

    @Test
    @DisplayName("Should format and return race standings")
    void shouldGetRaceResults() {
        RaceResult r1 = new RaceResult(50L, "p-1", "Alice", 5, 1.0, 60.0, 100.0, true);
        RaceResult r2 = new RaceResult(50L, "p-2", "Bob", 3, 0.6, 35.0, 90.0, false);

        when(raceResultRepository.findByRaceIdOrderByFinishRankAsc(50L)).thenReturn(List.of(r1, r2));

        RaceResultResponse response = resultService.getRaceResults(50L, "TR5555");

        assertNotNull(response);
        assertEquals("p-1", response.getWinnerPlayerId());
        assertEquals("Alice", response.getWinnerDisplayName());
        assertEquals(2, response.getStandings().size());
        assertTrue(response.getStandings().get(0).isWinner());
    }
}
