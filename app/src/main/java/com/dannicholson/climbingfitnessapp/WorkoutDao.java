package com.dannicholson.climbingfitnessapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Delete;
import androidx.room.Update;
import java.util.List;

@Dao
public interface WorkoutDao {

    @Insert
    long insert(WorkoutEntity workout);

    // Sort by training date; undated rows come last. IDs break same-date ties.
    @Query("SELECT * FROM workouts ORDER BY loggedDate DESC, id DESC")
    List<WorkoutEntity> getAll();

    // Individual logs keep their existing behaviour and appear separately.
    @Query("SELECT * FROM workouts WHERE sessionId IS NULL ORDER BY loggedDate DESC, id DESC")
    List<WorkoutEntity> getIndividual();

    @Query("SELECT * FROM workouts WHERE sessionId = :sessionId ORDER BY id")
    List<WorkoutEntity> getForSession(long sessionId);

    @Update
    int update(WorkoutEntity workout);

    @Delete
    int delete(WorkoutEntity workout);

    @Query("SELECT COUNT(*) FROM workouts "
            + "WHERE loggedDate >= :startDate AND loggedDate < :endDate")
    int countLoggedBetween(String startDate, String endDate);
}