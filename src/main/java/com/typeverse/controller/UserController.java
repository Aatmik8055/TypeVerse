package com.typeverse.controller;

import com.typeverse.dto.UserProfileResponse;
import com.typeverse.dto.UserRaceHistoryResponse;
import com.typeverse.entity.User;
import com.typeverse.repository.UserRepository;
import com.typeverse.security.JwtService;
import com.typeverse.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public UserController(UserService userService) {
        this(userService, null, null);
    }

    @Autowired
    public UserController(UserService userService, JwtService jwtService, UserRepository userRepository) {
        this.userService = userService;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @GetMapping({"/profile", "/me/profile", "/me/stats"})
    public ResponseEntity<UserProfileResponse> getProfile(
            @AuthenticationPrincipal User user,
            HttpServletRequest request) {
        User effectiveUser = resolveUser(user, request);
        if (effectiveUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        UserProfileResponse profile = userService.getUserProfile(effectiveUser.getId());
        return ResponseEntity.ok(profile);
    }

    @GetMapping({"/history", "/me/history"})
    public ResponseEntity<List<UserRaceHistoryResponse>> getHistory(
            @AuthenticationPrincipal User user,
            HttpServletRequest request) {
        User effectiveUser = resolveUser(user, request);
        if (effectiveUser == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        List<UserRaceHistoryResponse> history = userService.getUserHistory(effectiveUser.getId());
        return ResponseEntity.ok(history);
    }

    private User resolveUser(User user, HttpServletRequest request) {
        if (user != null) {
            return user;
        }
        if (request != null && jwtService != null && userRepository != null) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                String token = authHeader.substring(7).trim();
                String username = jwtService.extractUsername(token);
                if (username != null) {
                    return userRepository.findByUsernameIgnoreCase(username).orElse(null);
                }
            }
        }
        return null;
    }
}