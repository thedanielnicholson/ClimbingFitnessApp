package com.dannicholson.climbingfitnessapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;
import java.util.List;

@Dao
public interface WorkoutSessionDao {
    @Insert long insert(WorkoutSessionEntity session);
    @Update int update(WorkoutSessionEntity session);

    // Read each session with all its exercises in one consistent snapshot.
    @Transaction
    @Query("SELECT * FROM workout_sessions ORDER BY loggedDate DESC, id DESC")
    List<WorkoutSessionWithExercises> getAll();

    // The foreign key removes only exercises belonging to this session.
    @Query("DELETE FROM workout_sessions WHERE id = :id")
    int delete(long id);

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE loggedDate >= :start AND loggedDate < :end")
    int countLoggedBetween(String start, String end);
}
