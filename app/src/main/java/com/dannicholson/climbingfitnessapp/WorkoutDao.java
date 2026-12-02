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

    @Update
    int update(WorkoutEntity workout);

    @Delete
    int delete(WorkoutEntity workout);

    @Query("SELECT COUNT(*) FROM workouts "
            + "WHERE loggedDate >= :startDate AND loggedDate < :endDate")
    int countLoggedBetween(String startDate, String endDate);
}