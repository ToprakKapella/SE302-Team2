package com.team2.examscheduler.io;

import com.team2.examscheduler.model.Classroom;
import com.team2.examscheduler.model.Course;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Reads the three kinds of input files. A file that is malformed or inconsistent is rejected with an
 * {@link ImportException} whose message names the line and the problem; nothing is imported in that case.
 *
 * <ul>
 *   <li>classrooms: one "name;capacity" per line (a title line at the top is allowed)</li>
 *   <li>registrations: a line with the course code, followed by a line like ['Std_1', 'Std_2'], blank lines between</li>
 *   <li>student list: one student ID per line (a title line at the top is allowed)</li>
 * </ul>
 */
public final class CsvImporter {
    private CsvImporter() { }

    private static List<String> readLines(Path file) throws ImportException {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ImportException("The file " + file.getFileName() + " could not be read: " + e.getMessage(), e);
        }
        List<String> clean = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String l = lines.get(i);
            if (i == 0 && l.startsWith("﻿")) l = l.substring(1);
            clean.add(l.replace("\r", ""));
        }
        return clean;
    }

    public static List<Classroom> readClassrooms(Path file) throws ImportException {
        List<String> lines = readLines(file);
        List<Classroom> result = new ArrayList<>();
        Set<String> names = new LinkedHashSet<>();
        boolean first = true;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) continue;
            String[] parts = line.split("[;,]");
            boolean valid = parts.length == 2 && !parts[0].trim().isEmpty() && isInteger(parts[1].trim());
            if (!valid) {
                if (first && isTitleLine(line)) { first = false; continue; } // title line (Section 3.1.1)
                throw new ImportException("Line " + (i + 1) + " of the classroom file is not in the form "
                        + "'name;capacity': \"" + line + "\".");
            }
            first = false;
            String name = parts[0].trim();
            int cap = Integer.parseInt(parts[1].trim());
            if (cap <= 0) {
                throw new ImportException("Line " + (i + 1) + ": the capacity of " + name + " must be positive.");
            }
            if (!names.add(name)) {
                throw new ImportException("Line " + (i + 1) + ": the classroom " + name + " appears more than once.");
            }
            result.add(new Classroom(name, cap));
        }
        if (result.isEmpty()) throw new ImportException("The classroom file does not contain any classroom.");
        return result;
    }

    public static List<Course> readRegistrations(Path file) throws ImportException {
        List<String> lines = readLines(file);
        Map<String, Course> courses = new LinkedHashMap<>();
        String currentCode = null;
        int codeLine = 0;
        boolean listSeen = false;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("[")) {
                if (currentCode == null || listSeen) {
                    throw new ImportException("Line " + (i + 1) + ": a student list was found without a course code before it.");
                }
                if (!line.endsWith("]")) {
                    throw new ImportException("Line " + (i + 1) + ": the student list of " + currentCode + " is not closed with ']'.");
                }
                Course course = new Course(currentCode);
                String inner = line.substring(1, line.length() - 1).trim();
                if (!inner.isEmpty()) {
                    for (String token : inner.split(",")) {
                        String id = stripQuotes(token.trim());
                        if (id.isEmpty()) {
                            throw new ImportException("Line " + (i + 1) + ": the student list of " + currentCode
                                    + " contains an empty student ID.");
                        }
                        if (!course.addStudent(id)) {
                            throw new ImportException("Line " + (i + 1) + ": the student " + id
                                    + " is registered twice to " + currentCode + ".");
                        }
                    }
                }
                if (course.size() == 0) {
                    throw new ImportException("Line " + (i + 1) + ": the course " + currentCode + " has no registered students.");
                }
                courses.put(currentCode, course);
                listSeen = true;
            } else {
                if (currentCode != null && !listSeen) {
                    throw new ImportException("Line " + codeLine + ": the course " + currentCode + " has no student list.");
                }
                if (courses.containsKey(line)) {
                    throw new ImportException("Line " + (i + 1) + ": the course " + line + " appears more than once.");
                }
                currentCode = line;
                codeLine = i + 1;
                listSeen = false;
            }
        }
        if (currentCode != null && !listSeen) {
            throw new ImportException("Line " + codeLine + ": the course " + currentCode + " has no student list.");
        }
        if (courses.isEmpty()) throw new ImportException("The registration file does not contain any course.");
        return new ArrayList<>(courses.values());
    }

    public static Set<String> readStudentList(Path file) throws ImportException {
        List<String> lines = readLines(file);
        Set<String> ids = new LinkedHashSet<>();
        boolean first = true;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) continue;
            if (line.contains(" ") || line.contains(";")) {
                if (first) { first = false; continue; } // title line
                throw new ImportException("Line " + (i + 1) + " of the student file is not a single student ID: \"" + line + "\".");
            }
            first = false;
            if (!ids.add(line)) {
                throw new ImportException("Line " + (i + 1) + ": the student " + line + " appears more than once.");
            }
        }
        if (ids.isEmpty()) throw new ImportException("The student file does not contain any student.");
        return ids;
    }

    /**
     * Title-line rule of the classroom file (design document, Section 3.1.1): only the first non-empty line may be a
     * title, and only if it contains at least one letter after its first ';' or ',' (or at least one letter at all
     * when it has no separator). So "Classroom_01;" or "Classroom_01;-5" is rejected instead of being skipped.
     */
    private static boolean isTitleLine(String line) {
        int sep = -1;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == ';' || c == ',') { sep = i; break; }
        }
        String rest = sep < 0 ? line : line.substring(sep + 1);
        for (int i = 0; i < rest.length(); i++) if (Character.isLetter(rest.charAt(i))) return true;
        return false;
    }

    private static boolean isInteger(String s) {
        if (s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return false;
        return s.length() <= 9;
    }

    private static String stripQuotes(String s) {
        if (s.length() >= 2 && ((s.startsWith("'") && s.endsWith("'")) || (s.startsWith("\"") && s.endsWith("\"")))) {
            return s.substring(1, s.length() - 1).trim();
        }
        return s;
    }
}
