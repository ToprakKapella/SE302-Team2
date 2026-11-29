package com.team2.examscheduler.model;

/** The exam of one course: its day, slot (both starting from 1) and classroom. */
public final class ExamAssignment {
    private final String courseCode;
    private final int day;
    private final int slot;
    private final String classroom;

    public ExamAssignment(String courseCode, int day, int slot, String classroom) {
        this.courseCode = courseCode;
        this.day = day;
        this.slot = slot;
        this.classroom = classroom;
    }

    public String getCourseCode() { return courseCode; }

    public int getDay() { return day; }

    public int getSlot() { return slot; }

    public String getClassroom() { return classroom; }

    @Override
    public String toString() {
        return courseCode + ": day " + day + ", slot " + slot + ", " + classroom;
    }
}
