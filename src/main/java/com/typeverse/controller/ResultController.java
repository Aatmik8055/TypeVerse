package com.typeverse.controller;

import com.typeverse.dto.RaceResultResponse;
import com.typeverse.service.ResultService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/races")
public class ResultController {

    private final ResultService resultService;

    public ResultController(ResultService resultService) {
        this.resultService = resultService;
    }

    @GetMapping("/{raceId}/results")
    public ResponseEntity<RaceResultResponse> getRaceResults(
            @PathVariable Long raceId,
            @RequestParam(required = false) String roomCode) {
        RaceResultResponse response = resultService.getRaceResults(raceId, roomCode);
        return ResponseEntity.ok(response);
    }
}