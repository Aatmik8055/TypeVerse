package com.typeverse.repository;

import com.typeverse.entity.Room;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface RoomRepository extends JpaRepository<Room, Long> {

    // 1. Used when players enter a room code in the UI to join
    Optional<Room> findByRoomCode(String roomCode);

    // 2. Used when generating new room codes to ensure zero collisions
    boolean existsByRoomCode(String roomCode);

    // 3. Cancel active/waiting rooms that have zero players left in DB
    @Modifying
    @Query("UPDATE Room r SET r.status = com.typeverse.entity.RoomStatus.CANCELLED " +
            "WHERE r.status IN (com.typeverse.entity.RoomStatus.WAITING, com.typeverse.entity.RoomStatus.READY, com.typeverse.entity.RoomStatus.RUNNING) " +
            "AND NOT EXISTS (SELECT p.id FROM Player p WHERE p.roomId = r.id)")
    int cancelEmptyRooms();

    // 4. Cancel abandoned non-finished rooms older than cutoff across server restarts
    @Modifying
    @Query("UPDATE Room r SET r.status = com.typeverse.entity.RoomStatus.CANCELLED " +
            "WHERE r.status IN (com.typeverse.entity.RoomStatus.WAITING, com.typeverse.entity.RoomStatus.READY, com.typeverse.entity.RoomStatus.RUNNING) " +
            "AND r.createdAt < :cutoff")
    int cancelStaleRoomsBefore(@Param("cutoff") LocalDateTime cutoff);
}
