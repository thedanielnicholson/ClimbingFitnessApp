package com.dannicholson.climbingfitnessapp;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

// Decide whether an entry belongs in the selected history period.
public enum HistoryPeriod {
    ALL, THIS_WEEK, LAST_WEEK;

    public boolean includes(String loggedDate, LocalDate today) {
        if (this == ALL) return true;
        // Older undated entries appear only in All.
        if (loggedDate == null) return false;
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (this == LAST_WEEK) monday = monday.minusWeeks(1);
        // Include Monday through Sunday, stopping before the next Monday.
        LocalDate date = LocalDate.parse(loggedDate);
        return !date.isBefore(monday) && date.isBefore(monday.plusWeeks(1));
    }
}
