package com.team2.examscheduler;

import com.team2.examscheduler.constraints.ConstraintChecker;
import com.team2.examscheduler.io.CsvImporter;
import com.team2.examscheduler.model.*;
import com.team2.examscheduler.scheduler.ExamScheduler;
import com.team2.examscheduler.scheduler.ExamScheduler.Goal;

import java.nio.file.*;
import java.util.*;

/**
 * Tests of the constraint checker, the scheduling algorithm and the data store (no JUnit needed).
 * The import tests are in ImportTests. Run: java -cp out:testout com.team2.examscheduler.TestRunner [sampleDataDir]
 */
public class TestRunner {
    static int passed, failed;
    static Path dir;

    static void check(String name, boolean ok) {
        if (ok) passed++; else failed++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + name);
    }

    static Course course(String code, String... students) {
        Course c = new Course(code);
        for (String s : students) c.addStudent(s);
        return c;
    }

    static Path find(String part) throws Exception {
        try (java.util.stream.Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().toLowerCase().contains(part.toLowerCase()))
                    .findFirst().orElseThrow(() -> new IllegalStateException("missing " + part));
        }
    }

    public static void main(String[] args) throws Exception {
        dir = Paths.get(args.length > 0 ? args[0] : "sampleData");
        List<Classroom> rooms = CsvImporter.readClassrooms(find("Classroom"));
        List<Course> courses = CsvImporter.readRegistrations(find("Attendance"));
        ExamScheduler sch = new ExamScheduler();
        // generation on sample data
        for (int[] pd : new int[][]{{10, 4}, {7, 5}, {8, 5}}) {
            ExamPeriod p = new ExamPeriod(pd[0], pd[1]);
            ExamScheduler.Result r = sch.generate(courses, rooms, p, Goal.NONE, 20000);
            boolean ok = r.isSuccess() && r.getSchedule().size() == 20
                    && ConstraintChecker.check(r.getSchedule(), courses, rooms).isEmpty();
            check("generate sample " + p + " valid", ok);
        }
        ExamScheduler.Result r54 = sch.generate(courses, rooms, new ExamPeriod(5, 4), Goal.NONE, 5000);
        check("5x4 on sample: no schedule, explained", !r54.isSuccess() && r54.getMessage().contains("at least"));
        // Check 1 names the alphabetically smallest student among those with the most exams (Section 3.3)
        ExamScheduler.Result r14 = sch.generate(courses, rooms, new ExamPeriod(1, 4), Goal.NONE, 5000);
        check("1x4 on sample: Check 1 names Std_ID_121", !r14.isSuccess() && r14.getMessage().contains("student Std_ID_121 "));
        ExamScheduler.Result tiny = sch.generate(courses, rooms, new ExamPeriod(1, 1), Goal.NONE, 5000);
        check("1x1: no schedule", !tiny.isSuccess());

        ExamScheduler.Result fd = sch.generate(courses, rooms, new ExamPeriod(12, 4), Goal.FEWEST_DAYS, 20000);
        int used = 0;
        if (fd.isSuccess()) for (ExamAssignment a : fd.getSchedule().getAssignments()) used = Math.max(used, a.getDay());
        check("FEWEST_DAYS: valid and uses <=12 days", fd.isSuccess() && used <= 12
                && ConstraintChecker.check(fd.getSchedule(), courses, rooms).isEmpty());
        // FEWEST_DAYS must not fail where NONE succeeds, even if a shorter period is hard to check (issue #6):
        // 80 courses, every student in 2 random courses, a short time limit
        java.util.Random rnd = new java.util.Random(7);
        List<Course> rc = new ArrayList<>();
        for (int i = 0; i < 80; i++) rc.add(new Course(String.format("C%03d", i)));
        for (int st = 1; st <= 400; st++) {
            int a = rnd.nextInt(80), b = rnd.nextInt(79);
            if (b >= a) b++;
            rc.get(a).addStudent("S" + st);
            rc.get(b).addStudent("S" + st);
        }
        rc.removeIf(c -> c.size() == 0);
        List<Classroom> rr = new ArrayList<>();
        for (int i = 1; i <= 20; i++) rr.add(new Classroom("R" + i, 40));
        ExamScheduler.Result rn = sch.generate(rc, rr, new ExamPeriod(10, 4), Goal.NONE, 3000);
        ExamScheduler.Result rf = sch.generate(rc, rr, new ExamPeriod(10, 4), Goal.FEWEST_DAYS, 3000);
        int lastN = 0, lastF = 0;
        if (rn.isSuccess()) for (ExamAssignment a : rn.getSchedule().getAssignments()) lastN = Math.max(lastN, a.getDay());
        if (rf.isSuccess()) for (ExamAssignment a : rf.getSchedule().getAssignments()) lastF = Math.max(lastF, a.getDay());
        check("FEWEST_DAYS: succeeds where NONE succeeds and uses no more days", !rn.isSuccess()
                || (rf.isSuccess() && lastF <= lastN && ConstraintChecker.check(rf.getSchedule(), rc, rr).isEmpty()));
        ExamScheduler.Result sp = sch.generate(courses, rooms, new ExamPeriod(12, 4), Goal.SPREAD_EVENLY, 20000);
        check("SPREAD_EVENLY: valid", sp.isSuccess() && ConstraintChecker.check(sp.getSchedule(), courses, rooms).isEmpty());

        // capacity too small
        List<Classroom> small = Arrays.asList(new Classroom("S", 10));
        ExamScheduler.Result cap = sch.generate(courses, small, new ExamPeriod(10, 4), Goal.NONE, 3000);
        check("capacity: course larger than every room -> failure", !cap.isSuccess());

        // checker negative cases
        List<Classroom> rs = Arrays.asList(new Classroom("R1", 10), new Classroom("R2", 10));
        List<Course> cs = Arrays.asList(course("A", "s1", "s2"), course("B", "s1"), course("C", "s1"), course("D", "s9"));
        ExamPeriod per = new ExamPeriod(2, 4);
        Schedule ok = new Schedule(per);
        ok.assign(new ExamAssignment("A", 1, 1, "R1"));
        ok.assign(new ExamAssignment("B", 1, 3, "R1"));
        ok.assign(new ExamAssignment("C", 2, 1, "R1"));
        ok.assign(new ExamAssignment("D", 1, 1, "R2"));
        check("checker: valid schedule has no violations", ConstraintChecker.check(ok, cs, rs).isEmpty());

        Schedule consec = new Schedule(per);
        consec.assign(new ExamAssignment("A", 1, 1, "R1")); consec.assign(new ExamAssignment("B", 1, 2, "R1"));
        consec.assign(new ExamAssignment("C", 2, 1, "R1")); consec.assign(new ExamAssignment("D", 2, 3, "R1"));
        check("checker: consecutive slots detected", !ConstraintChecker.check(consec, cs, rs).isEmpty());

        Schedule same = new Schedule(per);
        same.assign(new ExamAssignment("A", 1, 1, "R1")); same.assign(new ExamAssignment("B", 1, 1, "R2"));
        same.assign(new ExamAssignment("C", 2, 1, "R1")); same.assign(new ExamAssignment("D", 2, 3, "R1"));
        check("checker: same slot detected", !ConstraintChecker.check(same, cs, rs).isEmpty());

        List<Classroom> r3 = Arrays.asList(new Classroom("R1", 10));
        Schedule three = new Schedule(new ExamPeriod(1, 6));
        three.assign(new ExamAssignment("A", 1, 1, "R1")); three.assign(new ExamAssignment("B", 1, 3, "R1"));
        three.assign(new ExamAssignment("C", 1, 5, "R1")); three.assign(new ExamAssignment("D", 1, 2, "R1"));
        check("checker: >2 exams/day detected", !ConstraintChecker.check(three, cs, r3).isEmpty());

        Schedule clash = new Schedule(per);
        clash.assign(new ExamAssignment("A", 1, 1, "R1")); clash.assign(new ExamAssignment("D", 1, 1, "R1"));
        clash.assign(new ExamAssignment("B", 2, 1, "R1")); clash.assign(new ExamAssignment("C", 2, 3, "R1"));
        check("checker: room double-booked detected", !ConstraintChecker.check(clash, cs, rs).isEmpty());

        List<Classroom> tinyRooms = Arrays.asList(new Classroom("R1", 1), new Classroom("R2", 10));
        Schedule cp = new Schedule(per);
        cp.assign(new ExamAssignment("A", 1, 1, "R1")); cp.assign(new ExamAssignment("B", 1, 3, "R1"));
        cp.assign(new ExamAssignment("C", 2, 1, "R1")); cp.assign(new ExamAssignment("D", 1, 1, "R2"));
        check("checker: capacity exceeded detected", !ConstraintChecker.check(cp, cs, tinyRooms).isEmpty());

        Schedule missingCourse = new Schedule(per);
        missingCourse.assign(new ExamAssignment("A", 1, 1, "R1"));
        check("checker: unscheduled courses detected", !ConstraintChecker.check(missingCourse, cs, rs).isEmpty());

        // data store
        DataStore ds = new DataStore();
        ds.addClassroom(new Classroom("X", 5));
        boolean dup = false; try { ds.addClassroom(new Classroom("X", 6)); } catch (RuntimeException e) { dup = true; }
        check("datastore: duplicate classroom rejected", dup);
        ds.renameClassroom("X", "Y", 7);
        check("datastore: rename classroom", ds.getClassrooms().size() == 1 && ds.getClassrooms().get(0).getName().equals("Y"));
        check("datastore: remove classroom", ds.removeClassroom("Y") && ds.getClassrooms().isEmpty());
        Course c1 = course("C1", "a");
        check("course: duplicate student not added", !c1.addStudent("a") && c1.size() == 1);

        System.out.println("\n" + passed + " passed, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

}
