package com.dannicholson.climbingfitnessapp;

import androidx.room.Embedded;
import androidx.room.Relation;
import java.util.List;

// Room reads a climbing session and its climbs together for the history screen.
public class ClimbingSessionWithClimbs {
    @Embedded public ClimbingSessionEntity session;
    @Relation(parentColumn = "id", entityColumn = "sessionId")
    public List<ClimbEntity> climbs;
}
