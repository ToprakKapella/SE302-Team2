package com.team2.examscheduler.model;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** A course with its code and the IDs of the students registered to it. */
public final class Course {
    private String code;
    private final Set<String> students = new LinkedHashSet<>();

    public Course(String code) {
        setCode(code);
    }

    public String getCode() { return code; }

    public void setCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Course code must not be empty.");
        }
        this.code = code.trim();
    }

    /** Returns false when the student was already registered. */
    public boolean addStudent(String studentId) {
        if (studentId == null || studentId.trim().isEmpty()) {
            throw new IllegalArgumentException("Student ID must not be empty.");
        }
        return students.add(studentId.trim());
    }

    public boolean removeStudent(String studentId) { return students.remove(studentId); }

    public Set<String> getStudents() { return Collections.unmodifiableSet(students); }

    public int size() { return students.size(); }

    @Override
    public String toString() { return code + " (" + students.size() + " students)"; }
}
