package com.typeverse.service;

import com.typeverse.repository.RoomRepository;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;

@Component
public class RoomCodeGenerator {

    private static final String CHARACTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // Omit ambiguous 0, O, 1, I
    private static final int CODE_LENGTH = 6;
    private final SecureRandom random = new SecureRandom();
    private final RoomRepository roomRepository;

    public RoomCodeGenerator(RoomRepository roomRepository) {
        this.roomRepository = roomRepository;
    }

    /**
     * Generates a collision-resistant unique room code.
     */
    public String generateUniqueRoomCode() {
        int attempts = 0;
        while (attempts < 20) {
            String code = generateCode();
            if (!roomRepository.existsByRoomCode(code)) {
                return code;
            }
            attempts++;
        }
        // Fallback with timestamp prefix in the extremely rare collision loop
        return "TR" + (System.currentTimeMillis() % 10000);
    }

    private String generateCode() {
        StringBuilder sb = new StringBuilder(CODE_LENGTH);
        sb.append("TR"); // Fixed project prefix
        for (int i = 0; i < CODE_LENGTH - 2; i++) {
            int index = random.nextInt(CHARACTERS.length());
            sb.append(CHARACTERS.charAt(index));
        }
        return sb.toString();
    }
}