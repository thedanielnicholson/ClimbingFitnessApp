package com.dannicholson.climbingfitnessapp;

import androidx.room.Embedded;
import androidx.room.Relation;
import java.util.List;

// Room reads a workout and its exercises together for the history screen.
public class WorkoutSessionWithExercises {
    @Embedded public WorkoutSessionEntity session;
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    public List<WorkoutEntity> exercises;
}
