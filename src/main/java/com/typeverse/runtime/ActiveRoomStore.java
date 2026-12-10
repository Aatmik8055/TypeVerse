package com.typeverse.runtime;

import com.typeverse.entity.RoomStatus;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ActiveRoomStore {

    private final Map<String, ActiveRoomState> activeRoomsByCode = new ConcurrentHashMap<>();
    private final Map<Long, ActiveRaceState> activeRacesById = new ConcurrentHashMap<>();

    public void registerRoom(ActiveRoomState roomState) {
        if (roomState != null && !roomState.isTerminated() && roomState.getStatus() != RoomStatus.CANCELLED) {
            activeRoomsByCode.put(roomState.getRoomCode().toUpperCase(), roomState);
        }
    }

    public Optional<ActiveRoomState> getRoom(String roomCode) {
        if (roomCode == null) {
            return Optional.empty();
        }
        String codeUpper = roomCode.toUpperCase();
        ActiveRoomState room = activeRoomsByCode.get(codeUpper);
        if (room != null && (room.isTerminated() || room.getStatus() == RoomStatus.CANCELLED || room.getCurrentPlayerCount() == 0)) {
            removeRoom(codeUpper);
            return Optional.empty();
        }
        return Optional.ofNullable(room);
    }

    public void registerRace(ActiveRaceState raceState) {
        activeRacesById.put(raceState.getRaceId(), raceState);
    }

    public Optional<ActiveRaceState> getRace(Long raceId) {
        if (raceId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(activeRacesById.get(raceId));
    }

    public void removeRoom(String roomCode) {
        if (roomCode != null) {
            ActiveRoomState removed = activeRoomsByCode.remove(roomCode.toUpperCase());
            if (removed != null && removed.getActiveRaceState() != null) {
                activeRacesById.remove(removed.getActiveRaceState().getRaceId());
            }
        }
    }

    public boolean roomExists(String roomCode) {
        return roomCode != null && getRoom(roomCode).isPresent();
    }

    public int countActiveRooms() {
        activeRoomsByCode.entrySet().removeIf(entry ->
                entry.getValue().isTerminated() ||
                        entry.getValue().getStatus() == RoomStatus.CANCELLED ||
                        entry.getValue().getCurrentPlayerCount() == 0
        );
        return activeRoomsByCode.size();
    }

    public Collection<ActiveRoomState> getAllRooms() {
        return List.copyOf(activeRoomsByCode.values());
    }
}