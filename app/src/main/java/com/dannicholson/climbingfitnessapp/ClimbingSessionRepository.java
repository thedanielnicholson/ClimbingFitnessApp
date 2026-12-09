package com.dannicholson.climbingfitnessapp;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

// Save a session and its climbs together, rolling everything back on failure.
public class ClimbingSessionRepository {
    private final ClimbDatabase database;

    public ClimbingSessionRepository(ClimbDatabase database) { this.database = database; }

    public void save(long id, String name, String date, List<ClimbEntity> climbs) {
        // Reuse the same climb validation as individual logging.
        if (name.trim().isEmpty() || climbs.isEmpty()) {
            throw new IllegalArgumentException("Enter a session name and at least one climb");
        }
        LocalDate.parse(date);
        for (ClimbEntity entry : climbs) {
            Climb checked = new Climb(entry.grade, entry.attempts, entry.notes);
            entry.grade = checked.getGrade();
            entry.notes = checked.getNotes();
        }
        database.runInTransaction(() -> {
            ClimbingSessionEntity session = new ClimbingSessionEntity(name.trim(), date);
            session.id = id > 0 ? id : 0;
            if (id > 0) {
                if (database.climbingSessionDao().update(session) != 1) {
                    throw new IllegalStateException("Climbing session no longer exists");
                }
            } else {
                session.id = database.climbingSessionDao().insert(session);
            }

            // Only update or remove climbs that belong to this session.
            List<ClimbEntity> previous = database.climbDao().getForSession(session.id);
            Set<Long> existing = new HashSet<>();
            for (ClimbEntity entry : previous) existing.add(entry.id);
            Set<Long> kept = new HashSet<>();
            for (ClimbEntity entry : climbs) {
                entry.sessionId = session.id;
                entry.loggedDate = date;
                if (entry.id > 0) {
                    if (!existing.contains(entry.id) || !kept.add(entry.id)
                            || database.climbDao().updateEntry(entry) != 1) {
                        throw new IllegalStateException("Climb no longer belongs to this session");
                    }
                } else {
                    database.climbDao().insert(entry);
                }
            }
            for (ClimbEntity entry : previous) {
                if (!kept.contains(entry.id)) database.climbDao().deleteById(entry.id);
            }
        });
    }
}
