package com.dannicholson.climbingfitnessapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Update;
import androidx.room.Query;

import java.util.List;

/*
 * Lists the operations we can perform on saved climbs.
 * Room generates the code that carries them out.
 */
@Dao
public interface ClimbDao {

    // Save a row and return its generated ID.
    @Insert
    long insert(ClimbEntity climb);

    // Sort by training date; undated rows come last. IDs break same-date ties.
    @Query("SELECT * FROM climbs ORDER BY loggedDate DESC, id DESC")
    List<ClimbEntity> getAll();

    // Keep individual climbs separate from grouped sessions in history.
    @Query("SELECT * FROM climbs WHERE sessionId IS NULL ORDER BY loggedDate DESC, id DESC")
    List<ClimbEntity> getIndividual();

    @Query("SELECT * FROM climbs WHERE sessionId = :sessionId ORDER BY id")
    List<ClimbEntity> getForSession(long sessionId);

    // Session editing keeps each existing climb's ID.
    @Update
    int updateEntry(ClimbEntity climb);

    // Update only the row with the selected climb's ID.
    @Query("UPDATE climbs SET grade = :grade, attempts = :attempts, "
            + "notes = :notes WHERE id = :id")
    int update(long id, String grade, int attempts, String notes);

    // Update the date without changing the entry's ID.
    @Query("UPDATE climbs SET loggedDate = :loggedDate WHERE id = :id")
    int updateLoggedDate(long id, String loggedDate);

    // Delete only the row with the selected climb's ID.
    @Query("DELETE FROM climbs WHERE id = :id")
    int deleteById(long id);

    @Query("SELECT COUNT(*) FROM climbs "
            + "WHERE loggedDate >= :startDate AND loggedDate < :endDate")
    int countLoggedBetween(String startDate, String endDate);
}