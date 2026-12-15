package com.team2.examscheduler;

import com.team2.examscheduler.io.CsvImporter;
import com.team2.examscheduler.io.ImportException;
import com.team2.examscheduler.model.Classroom;
import com.team2.examscheduler.model.Course;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Tests of CsvImporter: the sample files and every error of Table "Import errors and messages" of the design document
 * (Section 3.1). No JUnit needed. Run: java -cp out:testout com.team2.examscheduler.ImportTests [sampleDataDir]
 */
public class ImportTests {
    static int passed, failed;
    static Path dir;

    static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    static Path tmp(String content) throws Exception {
        Path p = Files.createTempFile("es", ".csv");
        Files.write(p, content.getBytes(StandardCharsets.UTF_8));
        p.toFile().deleteOnExit();
        return p;
    }

    /** kind: 0 classrooms, 1 registrations, 2 student list. Returns the error message, or null if the file was accepted. */
    static String error(String content, int kind) {
        try {
            Path p = tmp(content);
            if (kind == 0) CsvImporter.readClassrooms(p);
            else if (kind == 1) CsvImporter.readRegistrations(p);
            else CsvImporter.readStudentList(p);
            return null;
        } catch (ImportException e) {
            return e.getMessage();
        } catch (Exception e) {
            return "UNEXPECTED " + e;
        }
    }

    static boolean says(String content, int kind, String expected) {
        String m = error(content, kind);
        return m != null && m.equals(expected);
    }

    static Path find(String part) throws Exception {
        try (java.util.stream.Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().toLowerCase().contains(part.toLowerCase()))
                    .findFirst().orElseThrow(() -> new IllegalStateException("missing " + part));
        }
    }

    public static void main(String[] args) throws Exception {
        dir = Paths.get(args.length > 0 ? args[0] : "sampleData");

        // sample files
        List<Classroom> rooms = CsvImporter.readClassrooms(find("Classroom"));
        List<Course> courses = CsvImporter.readRegistrations(find("Attendance"));
        check("sample: 10 classrooms, title line skipped", rooms.size() == 10 && rooms.get(0).getName().equals("Classroom_01"));
        check("sample: 20 courses", courses.size() == 20);
        boolean forty = true;
        for (Course c : courses) forty &= c.size() == 40;
        check("sample: 40 students per course", forty);
        Set<String> all = new HashSet<>();
        for (Course c : courses) all.addAll(c.getStudents());
        check("sample: 239 distinct registered students", all.size() == 239);
        Set<String> list = CsvImporter.readStudentList(find("AllStudents"));
        check("sample: student list has 250 IDs", list.size() == 250 && list.contains("Std_ID_001"));
        check("sample: every registered student is in the list", list.containsAll(all));

        // classroom file: title-line rule (Section 3.1.1)
        String notForm = "Line 1 of the classroom file is not in the form 'name;capacity': ";
        check("title: letters after the separator -> skipped", error("Rooms; and capacities\nA;10\n", 0) == null);
        check("title: no separator, letters -> skipped", error("CLASSROOMS\nA;10\n", 0) == null);
        check("title: 'Classroom_01;' is rejected, not a title", says("Classroom_01;\nA;10\n", 0, notForm + "\"Classroom_01;\"."));
        check("title: 'Classroom_01;-5' is rejected, not a title", says("Classroom_01;-5\nA;10\n", 0, notForm + "\"Classroom_01;-5\"."));
        check("title: only the first line may be a title",
                says("A;10\nSECOND TITLE\n", 0, "Line 2 of the classroom file is not in the form 'name;capacity': \"SECOND TITLE\"."));

        // classroom file errors
        check("classroom: missing capacity", says("Title\nA;\n", 0,
                "Line 2 of the classroom file is not in the form 'name;capacity': \"A;\"."));
        check("classroom: three fields", says("A;10;5\n", 0,
                "Line 1 of the classroom file is not in the form 'name;capacity': \"A;10;5\"."));
        check("classroom: capacity 0", says("A;0\n", 0, "Line 1: the capacity of A must be positive."));
        check("classroom: duplicate", says("A;10\nA;20\n", 0, "Line 2: the classroom A appears more than once."));
        check("classroom: empty file", says("", 0, "The classroom file does not contain any classroom."));
        check("classroom: comma separator accepted", error("A,10\nB,20\n", 0) == null);

        // registration file errors
        check("registrations: list without code", says("['a']\n", 1,
                "Line 1: a student list was found without a course code before it."));
        check("registrations: second list for one code", says("C1\n['a']\n['b']\n", 1,
                "Line 3: a student list was found without a course code before it."));
        check("registrations: list not closed", says("C1\n['a', 'b'\n", 1,
                "Line 2: the student list of C1 is not closed with ']'."));
        check("registrations: empty student ID", says("C1\n['a', '', 'b']\n", 1,
                "Line 2: the student list of C1 contains an empty student ID."));
        check("registrations: student twice", says("C1\n['a', 'a']\n", 1, "Line 2: the student a is registered twice to C1."));
        check("registrations: empty list", says("C1\n[]\n", 1, "Line 2: the course C1 has no registered students."));
        check("registrations: code without list", says("C1\n\nC2\n['a']\n", 1, "Line 1: the course C1 has no student list."));
        check("registrations: duplicate course", says("C1\n['a']\nC1\n['b']\n", 1, "Line 3: the course C1 appears more than once."));
        check("registrations: empty file", says("", 1, "The registration file does not contain any course."));
        check("registrations: double quotes accepted", error("C1\n[\"a\", \"b\"]\n", 1) == null);

        // student list errors
        check("students: title skipped", error("ALL STUDENTS\nS1\nS2\n", 2) == null);
        check("students: space after first line", says("S1\nS 2\n", 2,
                "Line 2 of the student file is not a single student ID: \"S 2\"."));
        check("students: duplicate", says("S1\nS1\n", 2, "Line 2: the student S1 appears more than once."));
        check("students: empty file", says("", 2, "The student file does not contain any student."));

        // unreadable file
        String m = null;
        try { CsvImporter.readClassrooms(Paths.get("/nonexistent/file.csv")); } catch (ImportException e) { m = e.getMessage(); }
        check("missing file: 'could not be read'", m != null && m.startsWith("The file file.csv could not be read:"));

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
