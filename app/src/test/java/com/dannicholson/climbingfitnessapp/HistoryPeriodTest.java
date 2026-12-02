package com.dannicholson.climbingfitnessapp;

import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;

public class HistoryPeriodTest {
    private final LocalDate sunday = LocalDate.of(2026, 11, 15);

    // Monday and Sunday belong to this week; adjacent weeks do not.
    @Test public void thisWeek_includesBothBoundaries() {
        assertTrue(HistoryPeriod.THIS_WEEK.includes("2026-11-09", sunday));
        assertTrue(HistoryPeriod.THIS_WEEK.includes("2026-11-15", sunday));
        assertFalse(HistoryPeriod.THIS_WEEK.includes("2026-11-08", sunday));
        assertFalse(HistoryPeriod.THIS_WEEK.includes("2026-11-16", sunday));
    }

    // Previous-week filtering also works across a year boundary.
    @Test public void lastWeek_crossesYearBoundary() {
        LocalDate today = LocalDate.of(2027, 1, 4);
        assertTrue(HistoryPeriod.LAST_WEEK.includes("2026-12-28", today));
        assertTrue(HistoryPeriod.LAST_WEEK.includes("2027-01-03", today));
        assertFalse(HistoryPeriod.LAST_WEEK.includes("2026-12-27", today));
        assertFalse(HistoryPeriod.LAST_WEEK.includes("2027-01-04", today));
    }

    // Undated entries remain available without affecting either week filter.
    @Test public void unknownDates_onlyAppearInAll() {
        assertTrue(HistoryPeriod.ALL.includes(null, sunday));
        assertFalse(HistoryPeriod.THIS_WEEK.includes(null, sunday));
        assertFalse(HistoryPeriod.LAST_WEEK.includes(null, sunday));
    }
}
