package com.dannicholson.climbingfitnessapp;

import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/*
 * Describes one row in the climbs table.
 * Room reads and writes these fields.
 */
@Entity(tableName = "climbs",
        foreignKeys = @ForeignKey(entity = ClimbingSessionEntity.class,
                parentColumns = "id", childColumns = "sessionId", onDelete = ForeignKey.CASCADE),
        indices = @Index("sessionId"))
public class ClimbEntity {

    // Each saved climb gets its own ID, even if its details match another.
    @PrimaryKey(autoGenerate = true)
    public long id;
    // ISO date, such as 2026-11-07. Older entries have no recorded date.
    public String loggedDate;
    // Null means an individual climb, including logs saved before sessions existed.
    public Long sessionId;
    public String grade;
    public int attempts;
    public String notes;

    public ClimbEntity(String grade, int attempts, String notes) {
        this.grade = grade;
        this.attempts = attempts;
        this.notes = notes;
    }
}