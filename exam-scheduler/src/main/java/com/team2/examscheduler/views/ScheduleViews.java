package com.team2.examscheduler.views;

import com.team2.examscheduler.model.Course;
import com.team2.examscheduler.model.ExamAssignment;
import com.team2.examscheduler.model.Schedule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** The four views of a schedule. Every view returns table rows; the column titles are given by the *Columns methods. */
public final class ScheduleViews {
    private ScheduleViews() { }

    public static final String[] CLASSROOM_COLUMNS = {"Day", "Slot", "Course"};
    public static final String[] STUDENT_COLUMNS = {"Day", "Slot", "Course", "Classroom"};
    public static final String[] COURSE_COLUMNS = {"Course", "Day", "Slot", "Classroom"};
    public static final String[] DAY_COLUMNS = {"Slot", "Course", "Classroom"};

    private static final Comparator<ExamAssignment> BY_TIME = Comparator
            .comparingInt(ExamAssignment::getDay)
            .thenComparingInt(ExamAssignment::getSlot)
            .thenComparing(ExamAssignment::getCourseCode);

    /** FR10: the exams held in one classroom. */
    public static List<String[]> forClassroom(Schedule schedule, String classroom) {
        List<String[]> rows = new ArrayList<>();
        List<ExamAssignment> list = new ArrayList<>(schedule.getAssignments());
        list.sort(BY_TIME);
        for (ExamAssignment a : list) {
            if (a.getClassroom().equals(classroom)) {
                rows.add(new String[]{String.valueOf(a.getDay()), String.valueOf(a.getSlot()), a.getCourseCode()});
            }
        }
        return rows;
    }

    /** FR11: the exam schedule of one student. */
    public static List<String[]> forStudent(Schedule schedule, List<Course> courses, String studentId) {
        List<ExamAssignment> list = new ArrayList<>();
        for (Course c : courses) {
            if (c.getStudents().contains(studentId)) {
                ExamAssignment a = schedule.get(c.getCode());
                if (a != null) list.add(a);
            }
        }
        list.sort(BY_TIME);
        List<String[]> rows = new ArrayList<>();
        for (ExamAssignment a : list) {
            rows.add(new String[]{String.valueOf(a.getDay()), String.valueOf(a.getSlot()), a.getCourseCode(), a.getClassroom()});
        }
        return rows;
    }

    /** FR12: the day, slot and classroom of the exam of every course. */
    public static List<String[]> forCourses(Schedule schedule) {
        List<ExamAssignment> list = new ArrayList<>(schedule.getAssignments());
        list.sort(Comparator.comparing(ExamAssignment::getCourseCode));
        List<String[]> rows = new ArrayList<>();
        for (ExamAssignment a : list) {
            rows.add(new String[]{a.getCourseCode(), String.valueOf(a.getDay()), String.valueOf(a.getSlot()), a.getClassroom()});
        }
        return rows;
    }

    /** FR13: the exams of one day, slot by slot. */
    public static List<String[]> forDay(Schedule schedule, int day) {
        List<ExamAssignment> list = new ArrayList<>(schedule.getAssignments());
        list.sort(BY_TIME);
        List<String[]> rows = new ArrayList<>();
        for (ExamAssignment a : list) {
            if (a.getDay() == day) {
                rows.add(new String[]{String.valueOf(a.getSlot()), a.getCourseCode(), a.getClassroom()});
            }
        }
        return rows;
    }

    /** Formats rows as plain text (used by the command line and the tests). */
    public static String toText(String[] columns, List<String[]> rows) {
        StringBuilder sb = new StringBuilder(String.join(" | ", columns)).append('\n');
        for (String[] r : rows) sb.append(String.join(" | ", r)).append('\n');
        return sb.toString();
    }
}
