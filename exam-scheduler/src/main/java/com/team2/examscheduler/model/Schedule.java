package com.team2.examscheduler.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A produced exam schedule: one {@link ExamAssignment} per course. */
public final class Schedule {
    private final ExamPeriod period;
    private final Map<String, ExamAssignment> byCourse = new LinkedHashMap<>();

    public Schedule(ExamPeriod period) {
        this.period = period;
    }

    public ExamPeriod getPeriod() { return period; }

    public void assign(ExamAssignment assignment) {
        byCourse.put(assignment.getCourseCode(), assignment);
    }

    public ExamAssignment get(String courseCode) { return byCourse.get(courseCode); }

    public List<ExamAssignment> getAssignments() {
        return Collections.unmodifiableList(new ArrayList<>(byCourse.values()));
    }

    public int size() { return byCourse.size(); }
}
