package com.typeverse.controller;

import com.typeverse.dto.*;
import com.typeverse.entity.User;
import com.typeverse.repository.UserRepository;
import com.typeverse.runtime.ActiveRaceState;
import com.typeverse.security.GuestTokenService;
import com.typeverse.security.JwtService;
import com.typeverse.security.PlayerAuthenticationInterceptor;
import com.typeverse.service.RaceService;
import com.typeverse.service.RoomService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;
    private final RaceService raceService;
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public RoomController(RoomService roomService,
                          RaceService raceService,
                          JwtService jwtService,
                          UserRepository userRepository) {
        this.roomService = roomService;
        this.raceService = raceService;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<CreateRoomResponse> createRoom(
            @AuthenticationPrincipal User currentUser,
            HttpServletRequest request,
            @Valid @RequestBody CreateRoomRequest body) {
        Long userId = resolveUserId(currentUser, request);
        CreateRoomResponse response = roomService.createRoom(body, userId);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/{roomCode}/join")
    public ResponseEntity<JoinRoomResponse> joinRoom(
            @PathVariable String roomCode,
            @AuthenticationPrincipal User currentUser,
            HttpServletRequest request,
            @Valid @RequestBody JoinRoomRequest body) {
        Long userId = resolveUserId(currentUser, request);
        JoinRoomResponse response = roomService.joinRoom(roomCode, body, userId);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{roomCode}")
    public ResponseEntity<RoomDetailsResponse> getRoomDetails(@PathVariable String roomCode) {
        RoomDetailsResponse response = roomService.getRoomDetails(roomCode);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{roomCode}/leave")
    public ResponseEntity<Map<String, Object>> leaveRoom(
            @PathVariable String roomCode,
            HttpServletRequest request,
            @AuthenticationPrincipal User currentUser) {
        GuestTokenService.GuestPrincipal principal =
                (GuestTokenService.GuestPrincipal) request.getAttribute(PlayerAuthenticationInterceptor.PLAYER_PRINCIPAL_ATTR);

        String requestingPlayerId = (principal != null) ? principal.playerId() : null;
        Long requestingUserId = resolveUserId(currentUser, request);
        if (requestingUserId == null && principal != null) {
            requestingUserId = principal.userId();
        }

        roomService.leaveRoom(roomCode, requestingPlayerId, requestingUserId);

        return ResponseEntity.ok(Map.of(
                "message", "Left room successfully",
                "roomCode", roomCode.toUpperCase()
        ));
    }

    @PostMapping("/{roomCode}/start")
    public ResponseEntity<Map<String, Object>> startRace(
            @PathVariable String roomCode,
            HttpServletRequest request,
            @AuthenticationPrincipal User currentUser) {
        GuestTokenService.GuestPrincipal principal =
                (GuestTokenService.GuestPrincipal) request.getAttribute(PlayerAuthenticationInterceptor.PLAYER_PRINCIPAL_ATTR);

        String requestingPlayerId = (principal != null) ? principal.playerId() : null;
        Long requestingUserId = resolveUserId(currentUser, request);
        if (requestingUserId == null && principal != null) {
            requestingUserId = principal.userId();
        }

        ActiveRaceState activeRace = raceService.startRace(roomCode, requestingPlayerId, requestingUserId);

        return ResponseEntity.ok(Map.of(
                "message", "Race started successfully",
                "raceId", activeRace.getRaceId(),
                "roomCode", activeRace.getRoomCode(),
                "sentenceLength", activeRace.getSentence().length()
        ));
    }

    private Long resolveUserId(User currentUser, HttpServletRequest request) {
        if (currentUser != null && currentUser.getId() != null) {
            return currentUser.getId();
        }
        if (request != null && jwtService != null) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7).trim();
                Long extractedId = jwtService.extractUserId(token);
                if (extractedId != null) {
                    return extractedId;
                }
                String username = jwtService.extractUsername(token);
                if (username != null && userRepository != null) {
                    return userRepository.findByUsernameIgnoreCase(username)
                            .map(User::getId)
                            .orElse(null);
                }
            }
        }
        return null;
    }
}