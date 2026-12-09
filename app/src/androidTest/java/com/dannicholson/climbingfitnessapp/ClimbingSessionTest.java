package com.dannicholson.climbingfitnessapp;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ClimbingSessionTest {
    private ClimbDatabase database;
    private ClimbingSessionRepository repository;

    @Before public void setUp() {
        database = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(),
                ClimbDatabase.class).build();
        repository = new ClimbingSessionRepository(database);
    }
    @After public void tearDown() { database.close(); }

    // Two climbs count as one session while retaining their own details.
    @Test public void savesSessionWithTwoClimbs() {
        repository.save(0, "Evening bouldering", "2026-11-15", Arrays.asList(
                new ClimbEntity("V3", 2, "Slab"), new ClimbEntity("V5", 4, "Overhang")));
        ClimbingSessionWithClimbs saved = database.climbingSessionDao().getAll().get(0);
        assertEquals(2, saved.climbs.size());
        assertTrue(database.climbDao().getIndividual().isEmpty());
        for (ClimbEntity entry : saved.climbs) {
            assertEquals(Long.valueOf(saved.session.id), entry.sessionId);
            assertEquals("2026-11-15", entry.loggedDate);
        }
        assertEquals(1, database.climbingSessionDao().countLoggedBetween("2026-11-09", "2026-11-16"));
        assertEquals(2, database.climbDao().countLoggedBetween("2026-11-09", "2026-11-16"));
    }

    // The retained climb keeps its ID; removing and adding climbs affects only this session.
    @Test public void editKeepsIdsAndMovesEveryClimbToNewDate() {
        repository.save(0, "Session", "2026-11-15", Arrays.asList(
                new ClimbEntity("V3", 2, "Slab"), new ClimbEntity("V5", 4, "Overhang")));
        ClimbingSessionWithClimbs original = database.climbingSessionDao().getAll().get(0);
        ClimbEntity kept = original.climbs.get(0);
        long keptId = kept.id;
        long removedId = original.climbs.get(1).id;
        kept.grade = "V4";
        repository.save(original.session.id, "Updated", "2026-11-08", Arrays.asList(
                kept, new ClimbEntity("V6", 5, "New climb")));
        ClimbingSessionWithClimbs saved = database.climbingSessionDao().getAll().get(0);
        assertEquals(original.session.id, saved.session.id);
        assertEquals("Updated", saved.session.name);
        assertEquals(2, saved.climbs.size());
        assertTrue(saved.climbs.stream().anyMatch(entry -> entry.id == keptId && entry.grade.equals("V4")));
        assertFalse(saved.climbs.stream().anyMatch(entry -> entry.id == removedId));
        for (ClimbEntity entry : saved.climbs) assertEquals("2026-11-08", entry.loggedDate);
        assertEquals(0, database.climbDao().countLoggedBetween("2026-11-09", "2026-11-16"));
    }

    // Trying to attach another session's climb must roll back the entire edit.
    @Test public void wrongClimbIdRollsBackTheSession() {
        repository.save(0, "First", "2026-11-15",
                Collections.singletonList(new ClimbEntity("V3", 2, "")));
        ClimbingSessionWithClimbs first = database.climbingSessionDao().getAll().get(0);
        repository.save(0, "Second", "2026-11-15",
                Collections.singletonList(new ClimbEntity("V5", 4, "")));
        ClimbEntity other = database.climbingSessionDao().getAll().get(0).climbs.get(0);
        try {
            repository.save(first.session.id, "Wrong", "2026-11-08", Collections.singletonList(other));
            fail("Expected ownership check to fail");
        } catch (IllegalStateException expected) { }
        List<ClimbingSessionWithClimbs> saved = database.climbingSessionDao().getAll();
        assertEquals(2, saved.size());
        assertTrue(saved.stream().anyMatch(session -> session.session.name.equals("First")
                && session.session.loggedDate.equals("2026-11-15")));
        assertEquals(1, database.climbDao().getForSession(first.session.id).size());
        assertEquals(2, database.climbDao().getAll().size());
    }

    // An empty or invalid draft must never leave an empty session behind.
    @Test public void invalidDraftDoesNotCreateSession() {
        try {
            repository.save(0, "Empty", "2026-11-15", Collections.emptyList());
            fail("Expected an empty session to be rejected");
        } catch (IllegalArgumentException expected) { }
        try {
            repository.save(0, "Invalid", "2026-11-15", Arrays.asList(
                    new ClimbEntity("V3", 1, ""), new ClimbEntity("V4", 0, "")));
            fail("Expected invalid attempts to be rejected");
        } catch (IllegalArgumentException expected) { }
        assertTrue(database.climbingSessionDao().getAll().isEmpty());
        assertTrue(database.climbDao().getAll().isEmpty());
    }

    // Session deletion must not touch other climbing sessions or individual climbs.
    @Test public void deleteLeavesOtherLogsIntact() {
        long individual = database.climbDao().insert(new ClimbEntity("V1", 1, "Individual"));
        repository.save(0, "First", "2026-11-15",
                Collections.singletonList(new ClimbEntity("V3", 2, "")));
        long first = database.climbingSessionDao().getAll().get(0).session.id;
        repository.save(0, "Second", "2026-11-15",
                Collections.singletonList(new ClimbEntity("V5", 4, "")));
        database.climbingSessionDao().delete(first);
        assertEquals(1, database.climbingSessionDao().getAll().size());
        assertEquals("Second", database.climbingSessionDao().getAll().get(0).session.name);
        assertEquals(2, database.climbDao().getAll().size());
        assertEquals(individual, database.climbDao().getIndividual().get(0).id);
        assertTrue(database.climbDao().getForSession(first).isEmpty());
    }
}
