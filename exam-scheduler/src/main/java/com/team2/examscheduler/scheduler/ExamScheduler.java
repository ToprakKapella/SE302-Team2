package com.team2.examscheduler.scheduler;

import com.team2.examscheduler.model.Classroom;
import com.team2.examscheduler.model.Course;
import com.team2.examscheduler.model.ExamAssignment;
import com.team2.examscheduler.model.ExamPeriod;
import com.team2.examscheduler.model.Schedule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Produces an exam schedule with a backtracking search (always the course that has the fewest possible
 * positions is placed first). The mandatory constraints are checked while searching and are never relaxed:
 * no two exams of a student in the same slot or in consecutive slots of a day, at most two exams per day for a
 * student, one exam per classroom and slot, and a classroom that is large enough.
 */
public final class ExamScheduler {

    /** Optional goal that improves a valid schedule. */
    public enum Goal {
        NONE("No optimization"),
        SPREAD_EVENLY("Spread the exams evenly over the days"),
        FEWEST_DAYS("Finish the exams in the fewest days");

        private final String label;

        Goal(String label) { this.label = label; }

        public String getLabel() { return label; }

        @Override
        public String toString() { return label; }
    }

    /** The outcome of a scheduling run. */
    public static final class Result {
        private final boolean success;
        private final Schedule schedule;
        private final String message;

        Result(boolean success, Schedule schedule, String message) {
            this.success = success;
            this.schedule = schedule;
            this.message = message;
        }

        public boolean isSuccess() { return success; }

        /** The schedule, or null when no valid schedule was found. */
        public Schedule getSchedule() { return schedule; }

        public String getMessage() { return message; }
    }

    private enum Outcome { FOUND, EXHAUSTED, TIMEOUT }

    public Result generate(List<Course> courses, List<Classroom> rooms, ExamPeriod period, Goal goal, long timeLimitMillis) {
        if (courses.isEmpty()) return new Result(false, null, "There are no courses to schedule.");
        if (rooms.isEmpty()) return new Result(false, null, "There are no classrooms.");
        int maxCap = 0;
        for (Classroom r : rooms) maxCap = Math.max(maxCap, r.getCapacity());
        for (Course c : courses) {
            if (c.size() > maxCap) {
                return new Result(false, null, "No valid schedule exists: " + c.getCode() + " has " + c.size()
                        + " students but the largest classroom has only " + maxCap + " seats.");
            }
        }
        long deadline = System.nanoTime() + timeLimitMillis * 1_000_000L;
        Goal g = goal == null ? Goal.NONE : goal;

        if (g == Goal.FEWEST_DAYS) return fewestDays(courses, rooms, period, deadline);
        String quick = quickInfeasibility(courses, period);
        if (quick != null) {
            return new Result(false, null, "No valid schedule exists for " + period + ": " + quick
                    + " The mandatory constraints cannot be relaxed; increase the number of days (or slots) and try again.");
        }
        Search s = new Search(courses, rooms, period, g, deadline);
        Outcome o = s.run();
        if (o == Outcome.FOUND) {
            return new Result(true, s.toSchedule(), "A valid schedule was found: " + courses.size() + " exams in "
                    + period + ".");
        }
        return o == Outcome.TIMEOUT ? timeout(period) : noSolution(period);
    }

    /**
     * FEWEST_DAYS: first any valid schedule for the whole period, so this goal never fails where "No optimization"
     * succeeds; then the shorter periods d = 1, 2, ... below the last day of that schedule. Each trial gets an equal
     * share of the remaining time, so one hard trial cannot use up the time of the others. If a shorter period could
     * not be checked in its time, the message says so.
     */
    private Result fewestDays(List<Course> courses, List<Classroom> rooms, ExamPeriod period, long deadline) {
        String quick = quickInfeasibility(courses, period);
        if (quick != null) {
            return new Result(false, null, "No valid schedule exists for " + period + ": " + quick
                    + " The mandatory constraints cannot be relaxed; increase the number of days (or slots) and try again.");
        }
        Search full = new Search(courses, rooms, period, Goal.NONE, deadline);
        Outcome o = full.run();
        if (o != Outcome.FOUND) return o == Outcome.TIMEOUT ? timeout(period) : noSolution(period);
        Schedule best = shorten(full.toSchedule(), period.getSlotsPerDay());
        int bestDays = best.getPeriod().getDays();
        boolean proven = true;
        for (int d = 1; d < bestDays; d++) {
            ExamPeriod trial = new ExamPeriod(d, period.getSlotsPerDay());
            if (quickInfeasibility(courses, trial) != null) continue;
            long now = System.nanoTime();
            if (now >= deadline) { proven = false; break; }
            Search s = new Search(courses, rooms, trial, Goal.NONE, now + (deadline - now) / (bestDays - d));
            Outcome t = s.run();
            if (t == Outcome.FOUND) { best = s.toSchedule(); bestDays = d; break; }
            if (t == Outcome.TIMEOUT) proven = false;
        }
        return new Result(true, best, "A valid schedule was found: " + courses.size() + " exams in " + bestDays
                + " day(s) of the " + period.getDays() + " available"
                + (proven ? "." : " (fewer days could not be checked within the time limit)."));
    }

    /** The same schedule with the exam period ending on the last day that has an exam. */
    private static Schedule shorten(Schedule s, int slots) {
        int last = 1;
        for (ExamAssignment a : s.getAssignments()) last = Math.max(last, a.getDay());
        if (last == s.getPeriod().getDays()) return s;
        Schedule cut = new Schedule(new ExamPeriod(last, slots));
        for (ExamAssignment a : s.getAssignments()) cut.assign(a);
        return cut;
    }

    private static Result noSolution(ExamPeriod p) {
        return new Result(false, null, "No valid schedule exists for " + p + ". The mandatory constraints cannot be "
                + "relaxed; increase the number of days (or slots) and try again.");
    }

    private static Result timeout(ExamPeriod p) {
        return new Result(false, null, "No valid schedule was found for " + p + " within the time limit. Increase the "
                + "number of days (or slots) and try again.");
    }

    /**
     * Quick necessary conditions. Returns a message that explains why no valid schedule can exist, or null when
     * the conditions do not rule it out (a schedule may still not exist).
     * (1) A student with m exams needs at least ceil(m/2) days (at most two exams per day).
     * (2) Courses that pairwise share students (a clique) need different slots, and on one day no two of them may
     *     be in consecutive slots, so one day holds at most ceil(slots/2) of them.
     */
    static String quickInfeasibility(List<Course> courses, ExamPeriod period) {
        // TreeMap: students in alphabetical order, so on a tie the alphabetically smallest ID is named (Section 3.3)
        Map<String, Integer> perStudent = new java.util.TreeMap<>();
        for (Course c : courses) for (String s : c.getStudents()) perStudent.merge(s, 1, Integer::sum);
        int most = 0;
        String who = null;
        for (Map.Entry<String, Integer> e : perStudent.entrySet()) {
            if (e.getValue() > most) { most = e.getValue(); who = e.getKey(); }
        }
        int neededDays = (most + 1) / 2;
        if (neededDays > period.getDays()) {
            return "student " + who + " has " + most + " exams and at most two exams fit on a day, so at least "
                    + neededDays + " days are needed.";
        }
        int n = courses.size();
        boolean[][] conflict = new boolean[n][n];
        int[] degree = new int[n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                boolean shared = false;
                for (String s : courses.get(i).getStudents()) {
                    if (courses.get(j).getStudents().contains(s)) { shared = true; break; }
                }
                if (shared) { conflict[i][j] = true; conflict[j][i] = true; degree[i]++; degree[j]++; }
            }
        }
        int best = 0;
        for (int seed = 0; seed < n; seed++) {
            List<Integer> clique = new ArrayList<>();
            clique.add(seed);
            List<Integer> candidates = new ArrayList<>();
            for (int j = 0; j < n; j++) if (conflict[seed][j]) candidates.add(j);
            candidates.sort((a, b) -> degree[b] - degree[a]);
            for (int c : candidates) {
                boolean all = true;
                for (int m : clique) if (!conflict[c][m]) { all = false; break; }
                if (all) clique.add(c);
            }
            best = Math.max(best, clique.size());
        }
        int perDay = (period.getSlotsPerDay() + 1) / 2;
        if (best > period.getDays() * perDay) {
            int minDays = (best + perDay - 1) / perDay;
            return best + " of the courses share students pairwise, so they need different slots, and with "
                    + period.getSlotsPerDay() + " slots per day at most " + perDay + " of them fit on one day "
                    + "(no two in consecutive slots); at least " + minDays + " days are needed.";
        }
        return null;
    }

    /** One backtracking search over a fixed exam period. */
    private static final class Search {
        private final String[] codes;
        private final int[] sizes;
        private final int[][] neighbors;
        private final int[][] studentsOf;
        private final int n;
        private final int nStudents;
        private final int days;
        private final int slots;
        private final int positions;
        private final int[] caps; // descending
        private final String[] capNames;
        private final Goal goal;
        private final long deadline;

        private final int[] posOf;
        private final int[][] dayCount;
        private final int[][] posSizes;
        private final int[] posCount;
        private final int[] dayLoad;
        private long nodes;
        private boolean timedOut;

        Search(List<Course> courses, List<Classroom> rooms, ExamPeriod period, Goal goal, long deadline) {
            this.goal = goal;
            this.deadline = deadline;
            n = courses.size();
            codes = new String[n];
            sizes = new int[n];
            Map<String, Integer> studentIndex = new HashMap<>();
            studentsOf = new int[n][];
            for (int i = 0; i < n; i++) {
                Course c = courses.get(i);
                codes[i] = c.getCode();
                sizes[i] = c.size();
                int[] idx = new int[c.size()];
                int k = 0;
                for (String s : c.getStudents()) {
                    Integer id = studentIndex.get(s);
                    if (id == null) { id = studentIndex.size(); studentIndex.put(s, id); }
                    idx[k++] = id;
                }
                studentsOf[i] = idx;
            }
            nStudents = studentIndex.size();
            // courses that share at least one student
            List<List<Integer>> courseOfStudent = new ArrayList<>();
            for (int s = 0; s < nStudents; s++) courseOfStudent.add(new ArrayList<>());
            for (int i = 0; i < n; i++) for (int s : studentsOf[i]) courseOfStudent.get(s).add(i);
            boolean[][] conflict = new boolean[n][n];
            for (List<Integer> list : courseOfStudent) {
                for (int a : list) for (int b : list) if (a != b) conflict[a][b] = true;
            }
            neighbors = new int[n][];
            for (int i = 0; i < n; i++) {
                int cnt = 0;
                for (int j = 0; j < n; j++) if (conflict[i][j]) cnt++;
                neighbors[i] = new int[cnt];
                int k = 0;
                for (int j = 0; j < n; j++) if (conflict[i][j]) neighbors[i][k++] = j;
            }
            days = period.getDays();
            slots = period.getSlotsPerDay();
            positions = days * slots;
            List<Classroom> sorted = new ArrayList<>(rooms);
            sorted.sort(Comparator.comparingInt(Classroom::getCapacity).reversed().thenComparing(Classroom::getName));
            caps = new int[sorted.size()];
            capNames = new String[sorted.size()];
            for (int i = 0; i < caps.length; i++) {
                caps[i] = sorted.get(i).getCapacity();
                capNames[i] = sorted.get(i).getName();
            }
            posOf = new int[n];
            Arrays.fill(posOf, -1);
            dayCount = new int[nStudents][days];
            posSizes = new int[positions][n];
            posCount = new int[positions];
            dayLoad = new int[days];
        }

        Outcome run() {
            if (solve(0)) return Outcome.FOUND;
            return timedOut ? Outcome.TIMEOUT : Outcome.EXHAUSTED;
        }

        private boolean solve(int placed) {
            if (placed == n) return true;
            if ((++nodes & 1023) == 0 && System.nanoTime() > deadline) { timedOut = true; return false; }

            // choose the unplaced course with the fewest possible positions
            int best = -1;
            int bestCount = Integer.MAX_VALUE;
            List<Integer> bestPositions = null;
            for (int i = 0; i < n; i++) {
                if (posOf[i] >= 0) continue;
                List<Integer> ok = new ArrayList<>();
                for (int p = 0; p < positions; p++) if (canPlace(i, p)) ok.add(p);
                if (ok.isEmpty()) return false;
                boolean better = ok.size() < bestCount
                        || (ok.size() == bestCount && (neighbors[i].length > neighbors[best].length
                        || (neighbors[i].length == neighbors[best].length && sizes[i] > sizes[best])));
                if (better) { best = i; bestCount = ok.size(); bestPositions = ok; }
            }
            if (goal == Goal.SPREAD_EVENLY) {
                bestPositions.sort(Comparator.<Integer>comparingInt(p -> dayLoad[p / slots]).thenComparingInt(p -> p));
            }
            for (int p : bestPositions) {
                place(best, p);
                if (solve(placed + 1)) return true;
                unplace(best, p);
                if (timedOut) return false;
            }
            return false;
        }

        private boolean canPlace(int i, int p) {
            int d = p / slots;
            int sl = p % slots;
            for (int j : neighbors[i]) {
                int q = posOf[j];
                if (q < 0) continue;
                if (q == p) return false;
                if (q / slots == d && Math.abs(q % slots - sl) == 1) return false;
            }
            for (int s : studentsOf[i]) if (dayCount[s][d] >= 2) return false;
            // classroom check: sizes in this slot, largest first, must fit the largest rooms
            int cnt = posCount[p];
            if (cnt + 1 > caps.length) return false;
            int[] tmp = new int[cnt + 1];
            System.arraycopy(posSizes[p], 0, tmp, 0, cnt);
            tmp[cnt] = sizes[i];
            Arrays.sort(tmp);
            for (int k = 0; k <= cnt; k++) {
                if (tmp[cnt - k] > caps[k]) return false;
            }
            return true;
        }

        private void place(int i, int p) {
            int d = p / slots;
            posOf[i] = p;
            for (int s : studentsOf[i]) dayCount[s][d]++;
            posSizes[p][posCount[p]++] = sizes[i];
            dayLoad[d]++;
        }

        private void unplace(int i, int p) {
            int d = p / slots;
            posOf[i] = -1;
            for (int s : studentsOf[i]) dayCount[s][d]--;
            int cnt = posCount[p];
            for (int k = 0; k < cnt; k++) {
                if (posSizes[p][k] == sizes[i]) {
                    posSizes[p][k] = posSizes[p][cnt - 1];
                    break;
                }
            }
            posCount[p]--;
            dayLoad[d]--;
        }

        /** Builds the schedule; within a slot the largest courses get the largest classrooms. */
        Schedule toSchedule() {
            Schedule schedule = new Schedule(new ExamPeriod(days, slots));
            for (int p = 0; p < positions; p++) {
                List<Integer> inSlot = new ArrayList<>();
                for (int i = 0; i < n; i++) if (posOf[i] == p) inSlot.add(i);
                inSlot.sort(Comparator.<Integer>comparingInt(i -> -sizes[i]).thenComparing(i -> codes[i]));
                for (int k = 0; k < inSlot.size(); k++) {
                    int i = inSlot.get(k);
                    schedule.assign(new ExamAssignment(codes[i], p / slots + 1, p % slots + 1, capNames[k]));
                }
            }
            return schedule;
        }
    }
}
