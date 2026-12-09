package com.dannicholson.climbingfitnessapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;
import java.util.List;

@Dao
public interface ClimbingSessionDao {
    @Insert long insert(ClimbingSessionEntity session);
    @Update int update(ClimbingSessionEntity session);

    // Read each session with all its climbs in one consistent snapshot.
    @Transaction
    @Query("SELECT * FROM climbing_sessions ORDER BY loggedDate DESC, id DESC")
    List<ClimbingSessionWithClimbs> getAll();

    // The foreign key removes only climbs belonging to this session.
    @Query("DELETE FROM climbing_sessions WHERE id = :id")
    int delete(long id);

    @Query("SELECT COUNT(*) FROM climbing_sessions WHERE loggedDate >= :start AND loggedDate < :end")
    int countLoggedBetween(String start, String end);
}
