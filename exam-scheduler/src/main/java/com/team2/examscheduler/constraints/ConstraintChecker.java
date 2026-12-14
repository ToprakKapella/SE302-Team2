package com.team2.examscheduler.constraints;

import com.team2.examscheduler.model.Classroom;
import com.team2.examscheduler.model.Course;
import com.team2.examscheduler.model.ExamAssignment;
import com.team2.examscheduler.model.ExamPeriod;
import com.team2.examscheduler.model.Schedule;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Checks a schedule against all rules of the requirements document and returns the list of
 * violations (an empty list means the schedule is valid). The scheduler never relies on this class
 * to produce a schedule; it is used to verify the result independently.
 */
public final class ConstraintChecker {
    public static final int MAX_EXAMS_PER_DAY = 2;

    private ConstraintChecker() { }

    public static List<String> check(Schedule schedule, List<Course> courses, List<Classroom> rooms) {
        List<String> problems = new ArrayList<>();
        ExamPeriod period = schedule.getPeriod();
        Map<String, Classroom> roomByName = new HashMap<>();
        for (Classroom r : rooms) roomByName.put(r.getName(), r);
        Map<String, Course> courseByCode = new HashMap<>();
        for (Course c : courses) courseByCode.put(c.getCode(), c);

        // FR20: every course exactly once, and nothing else
        for (Course c : courses) {
            if (schedule.get(c.getCode()) == null) problems.add("Course " + c.getCode() + " has no exam.");
        }
        for (ExamAssignment a : schedule.getAssignments()) {
            if (!courseByCode.containsKey(a.getCourseCode())) {
                problems.add("The schedule contains an exam for the unknown course " + a.getCourseCode() + ".");
            }
        }

        Map<String, String> roomUse = new HashMap<>(); // day|slot|room -> course
        for (ExamAssignment a : schedule.getAssignments()) {
            Course course = courseByCode.get(a.getCourseCode());
            if (course == null) continue;
            if (a.getDay() < 1 || a.getDay() > period.getDays() || a.getSlot() < 1 || a.getSlot() > period.getSlotsPerDay()) {
                problems.add("The exam of " + a.getCourseCode() + " is outside the exam period (day " + a.getDay()
                        + ", slot " + a.getSlot() + ").");
            }
            Classroom room = roomByName.get(a.getClassroom());
            if (room == null) {
                problems.add("The exam of " + a.getCourseCode() + " is in the unknown classroom " + a.getClassroom() + ".");
            } else if (room.getCapacity() < course.size()) { // FR21
                problems.add("Classroom " + room.getName() + " (" + room.getCapacity() + " seats) is too small for "
                        + course.getCode() + " (" + course.size() + " students).");
            }
            String key = a.getDay() + "|" + a.getSlot() + "|" + a.getClassroom(); // FR19
            String other = roomUse.put(key, a.getCourseCode());
            if (other != null) {
                problems.add("Classroom " + a.getClassroom() + " hosts " + other + " and " + a.getCourseCode()
                        + " in day " + a.getDay() + ", slot " + a.getSlot() + ".");
            }
        }

        // FR16, FR17, FR18: rules per student
        Map<String, List<ExamAssignment>> perStudent = new HashMap<>();
        for (Course c : courses) {
            ExamAssignment a = schedule.get(c.getCode());
            if (a == null) continue;
            for (String s : c.getStudents()) perStudent.computeIfAbsent(s, k -> new ArrayList<>()).add(a);
        }
        for (Map.Entry<String, List<ExamAssignment>> e : perStudent.entrySet()) {
            List<ExamAssignment> list = e.getValue();
            Map<Integer, Integer> perDay = new HashMap<>();
            Set<String> reported = new HashSet<>();
            for (ExamAssignment a : list) perDay.merge(a.getDay(), 1, Integer::sum);
            for (Map.Entry<Integer, Integer> d : perDay.entrySet()) {
                if (d.getValue() > MAX_EXAMS_PER_DAY) {
                    problems.add("Student " + e.getKey() + " has " + d.getValue() + " exams on day " + d.getKey() + ".");
                }
            }
            for (int i = 0; i < list.size(); i++) {
                for (int j = i + 1; j < list.size(); j++) {
                    ExamAssignment x = list.get(i);
                    ExamAssignment y = list.get(j);
                    if (x.getDay() != y.getDay()) continue;
                    int diff = Math.abs(x.getSlot() - y.getSlot());
                    String pair = x.getCourseCode() + "/" + y.getCourseCode();
                    if (diff == 0 && reported.add(pair)) {
                        problems.add("Student " + e.getKey() + " has " + x.getCourseCode() + " and " + y.getCourseCode()
                                + " in the same slot (day " + x.getDay() + ", slot " + x.getSlot() + ").");
                    } else if (diff == 1 && reported.add(pair)) {
                        problems.add("Student " + e.getKey() + " has " + x.getCourseCode() + " and " + y.getCourseCode()
                                + " in consecutive slots (day " + x.getDay() + ").");
                    }
                }
            }
        }
        return problems;
    }
}
