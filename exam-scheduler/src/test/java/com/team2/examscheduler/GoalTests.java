package com.team2.examscheduler;

import com.team2.examscheduler.constraints.ConstraintChecker;
import com.team2.examscheduler.io.CsvImporter;
import com.team2.examscheduler.model.*;
import com.team2.examscheduler.scheduler.ExamScheduler;
import com.team2.examscheduler.scheduler.ExamScheduler.Goal;

import java.nio.file.*;
import java.util.*;

/**
 * Tests of the optional goals (Functional Requirement 23) on the sample data: every goal keeps the schedule valid,
 * SPREAD_EVENLY uses the whole exam period evenly and FEWEST_DAYS finishes on the smallest possible day.
 * Prints the number of exams per day for each goal. Run: java -cp out:testout com.team2.examscheduler.GoalTests [sampleDataDir]
 */
public class GoalTests {
    static int passed, failed;

    static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    /** Number of exams on each day 1..D. */
    static int[] perDay(Schedule s, int days) {
        int[] n = new int[days];
        for (ExamAssignment a : s.getAssignments()) n[a.getDay() - 1]++;
        return n;
    }

    static int lastDay(Schedule s) {
        int last = 0;
        for (ExamAssignment a : s.getAssignments()) last = Math.max(last, a.getDay());
        return last;
    }

    public static void main(String[] args) throws Exception {
        Path dir = Paths.get(args.length > 0 ? args[0] : "sampleData");
        List<Classroom> rooms = CsvImporter.readClassrooms(dir.resolve("sampleData_AllClassroomsAndTheirCapacities.csv"));
        List<Course> courses = CsvImporter.readRegistrations(dir.resolve("sampleData_AllAttendanceLists.csv"));
        ExamScheduler sch = new ExamScheduler();

        for (int days : new int[]{12, 15, 20}) {
            ExamPeriod p = new ExamPeriod(days, 4);
            Map<Goal, Schedule> result = new EnumMap<>(Goal.class);
            for (Goal g : Goal.values()) {
                ExamScheduler.Result r = sch.generate(courses, rooms, p, g, 20000);
                boolean valid = r.isSuccess() && ConstraintChecker.check(r.getSchedule(), courses, rooms).isEmpty();
                check(p + " " + g.name() + ": valid schedule", valid);
                if (!valid) continue;
                result.put(g, r.getSchedule());
                System.out.println("      exams per day: " + Arrays.toString(perDay(r.getSchedule(), days)));
            }
            if (result.size() < 3) continue;
            int[] none = perDay(result.get(Goal.NONE), days);
            int[] spread = perDay(result.get(Goal.SPREAD_EVENLY), days);
            int emptyNone = 0, emptySpread = 0, maxS = 0, minS = Integer.MAX_VALUE;
            for (int d = 0; d < days; d++) {
                if (none[d] == 0) emptyNone++;
                if (spread[d] == 0) emptySpread++;
                maxS = Math.max(maxS, spread[d]);
                minS = Math.min(minS, spread[d]);
            }
            check(p + " SPREAD_EVENLY: no empty day and at most one exam difference between days",
                    emptySpread == 0 && maxS - minS <= 1);
            check(p + " SPREAD_EVENLY improves on NONE (NONE leaves " + emptyNone + " empty day(s))",
                    emptySpread < emptyNone || emptyNone == 0);
            // 20 courses share students pairwise and only 2 fit on a 4-slot day, so 10 days is the minimum (Section 3.3)
            check(p + " FEWEST_DAYS: finishes on day 10, the smallest possible",
                    lastDay(result.get(Goal.FEWEST_DAYS)) == 10);
        }

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }
}
