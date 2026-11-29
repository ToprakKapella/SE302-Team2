package com.team2.examscheduler.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** All data of the application: classrooms, courses with registrations and the optional student list. */
public final class DataStore {
    private final Map<String, Classroom> classrooms = new LinkedHashMap<>();
    private final Map<String, Course> courses = new LinkedHashMap<>();
    private final Set<String> studentList = new LinkedHashSet<>();

    // ---- classrooms ----
    public void replaceClassrooms(List<Classroom> list) {
        classrooms.clear();
        for (Classroom c : list) classrooms.put(c.getName(), c);
    }

    public void addClassroom(Classroom c) {
        if (classrooms.containsKey(c.getName())) {
            throw new IllegalArgumentException("Classroom " + c.getName() + " already exists.");
        }
        classrooms.put(c.getName(), c);
    }

    public void renameClassroom(String oldName, String newName, int capacity) {
        Classroom c = classrooms.get(oldName);
        if (c == null) throw new IllegalArgumentException("Unknown classroom " + oldName);
        String n = newName == null ? "" : newName.trim();
        if (!n.equals(oldName) && classrooms.containsKey(n)) {
            throw new IllegalArgumentException("Classroom " + n + " already exists.");
        }
        Classroom updated = new Classroom(newName, capacity);
        Map<String, Classroom> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Classroom> e : classrooms.entrySet()) {
            if (e.getKey().equals(oldName)) copy.put(updated.getName(), updated);
            else copy.put(e.getKey(), e.getValue());
        }
        classrooms.clear();
        classrooms.putAll(copy);
    }

    public boolean removeClassroom(String name) { return classrooms.remove(name) != null; }

    public List<Classroom> getClassrooms() { return new ArrayList<>(classrooms.values()); }

    // ---- courses and registrations ----
    public void replaceCourses(List<Course> list) {
        courses.clear();
        for (Course c : list) courses.put(c.getCode(), c);
    }

    public void addCourse(Course c) {
        if (courses.containsKey(c.getCode())) {
            throw new IllegalArgumentException("Course " + c.getCode() + " already exists.");
        }
        courses.put(c.getCode(), c);
    }

    public void renameCourse(String oldCode, String newCode) {
        Course c = courses.get(oldCode);
        if (c == null) throw new IllegalArgumentException("Unknown course " + oldCode);
        String n = newCode == null ? "" : newCode.trim();
        if (!n.equals(oldCode) && courses.containsKey(n)) {
            throw new IllegalArgumentException("Course " + n + " already exists.");
        }
        c.setCode(newCode);
        Map<String, Course> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Course> e : courses.entrySet()) {
            if (e.getKey().equals(oldCode)) copy.put(c.getCode(), c);
            else copy.put(e.getKey(), e.getValue());
        }
        courses.clear();
        courses.putAll(copy);
    }

    public boolean removeCourse(String code) { return courses.remove(code) != null; }

    public Course getCourse(String code) { return courses.get(code); }

    public List<Course> getCourses() { return new ArrayList<>(courses.values()); }

    // ---- optional list of all students ----
    public void replaceStudentList(Set<String> ids) {
        studentList.clear();
        studentList.addAll(ids);
    }

    public Set<String> getStudentList() { return Collections.unmodifiableSet(studentList); }

    public boolean hasStudentList() { return !studentList.isEmpty(); }

    /** Returns the IDs of all students registered to at least one course. */
    public Set<String> registeredStudents() {
        Set<String> all = new LinkedHashSet<>();
        for (Course c : courses.values()) all.addAll(c.getStudents());
        return all;
    }

    /** When a student list was imported, lists the registered students that are not in it. */
    public List<String> unknownStudents() {
        List<String> unknown = new ArrayList<>();
        if (!hasStudentList()) return unknown;
        for (Course c : courses.values()) {
            for (String s : c.getStudents()) {
                if (!studentList.contains(s)) unknown.add(s + " (course " + c.getCode() + ")");
            }
        }
        return unknown;
    }
}
