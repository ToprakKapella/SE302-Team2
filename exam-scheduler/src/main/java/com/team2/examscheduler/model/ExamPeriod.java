package com.team2.examscheduler.model;

/** The exam period: a number of days, each having the same number of slots. */
public final class ExamPeriod {
    private final int days;
    private final int slotsPerDay;

    public ExamPeriod(int days, int slotsPerDay) {
        if (days < 1) throw new IllegalArgumentException("The exam period must have at least one day.");
        if (slotsPerDay < 1) throw new IllegalArgumentException("A day must have at least one slot.");
        this.days = days;
        this.slotsPerDay = slotsPerDay;
    }

    public int getDays() { return days; }

    public int getSlotsPerDay() { return slotsPerDay; }

    public int totalSlots() { return days * slotsPerDay; }

    @Override
    public String toString() { return days + " days x " + slotsPerDay + " slots"; }
}
