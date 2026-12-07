package com.typeverse.service;

import com.typeverse.dto.UserProfileResponse;
import com.typeverse.dto.UserRaceHistoryResponse;
import com.typeverse.entity.RaceResult;
import com.typeverse.entity.User;
import com.typeverse.exception.ResourceNotFoundException;
import com.typeverse.repository.RaceResultRepository;
import com.typeverse.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RaceResultRepository raceResultRepository;

    public UserService(UserRepository userRepository,
                       RaceResultRepository raceResultRepository) {
        this.userRepository = userRepository;
        this.raceResultRepository = raceResultRepository;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getUserProfile(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        int losses = Math.max(0, user.getTotalRaces() - user.getTotalWins());

        return new UserProfileResponse(
                user.getId(),
                user.getUsername(),
                user.getUsername(),
                user.getEmail(),
                user.getTotalRaces(),
                user.getTotalWins(),
                losses,
                user.getAvgWpm(),
                user.getBestWpm(),
                user.getAvgAccuracy()
        );
    }

    @Transactional(readOnly = true)
    public List<UserRaceHistoryResponse> getUserHistory(Long userId) {
        List<RaceResult> results = raceResultRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return results.stream().map(r -> new UserRaceHistoryResponse(
                r.getUserId(),
                r.getRaceId(),
                r.getFinishRank() != null ? r.getFinishRank() : (r.isWinner() ? 1 : 2),
                r.getWpm(),
                r.getAccuracy(),
                r.getProgress(),
                r.isWinner(),
                r.isCompleted(),
                r.getCompletedAt() != null ? r.getCompletedAt() : r.getCreatedAt(),
                r.getCreatedAt()
        )).collect(Collectors.toList());
    }

    @Transactional
    public void updateUserRaceStats(Long userId, double wpm, double accuracy, boolean won) {
        if (userId == null) {
            return;
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        int newTotal = user.getTotalRaces() + 1;
        int newWins = won ? user.getTotalWins() + 1 : user.getTotalWins();
        double newBestWpm = Math.max(user.getBestWpm(), wpm);

        double newAvgWpm = ((user.getAvgWpm() * user.getTotalRaces()) + wpm) / newTotal;
        double newAvgAcc = ((user.getAvgAccuracy() * user.getTotalRaces()) + accuracy) / newTotal;

        user.setTotalRaces(newTotal);
        user.setTotalWins(newWins);
        user.setBestWpm(Math.round(newBestWpm * 10.0) / 10.0);
        user.setAvgWpm(Math.round(newAvgWpm * 10.0) / 10.0);
        user.setAvgAccuracy(Math.round(newAvgAcc * 10.0) / 10.0);

        userRepository.save(user);
    }
}