package com.team2.examscheduler;

import com.team2.examscheduler.constraints.ConstraintChecker;
import com.team2.examscheduler.io.CsvImporter;
import com.team2.examscheduler.io.ImportException;
import com.team2.examscheduler.model.DataStore;
import com.team2.examscheduler.model.ExamPeriod;
import com.team2.examscheduler.scheduler.ExamScheduler;
import com.team2.examscheduler.views.ScheduleViews;

import java.nio.file.Paths;
import java.util.List;

/**
 * Entry point. Without arguments the graphical application opens. With arguments a schedule is produced on the
 * command line (used to test the core without the graphical interface):
 * <pre>--classrooms FILE --registrations FILE --days N --slots N [--goal NONE|SPREAD_EVENLY|FEWEST_DAYS]</pre>
 */
public final class Main {
    private Main() { }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            com.team2.examscheduler.gui.MainFrame.launch();
            return;
        }
        String rooms = null, regs = null;
        int days = 5, slots = 4;
        long limit = 20_000;
        ExamScheduler.Goal goal = ExamScheduler.Goal.NONE;
        for (int i = 0; i + 1 < args.length; i += 2) {
            switch (args[i]) {
                case "--classrooms": rooms = args[i + 1]; break;
                case "--registrations": regs = args[i + 1]; break;
                case "--days": days = Integer.parseInt(args[i + 1]); break;
                case "--slots": slots = Integer.parseInt(args[i + 1]); break;
                case "--limit": limit = Long.parseLong(args[i + 1]); break;
                case "--goal": goal = ExamScheduler.Goal.valueOf(args[i + 1]); break;
                default: throw new IllegalArgumentException("Unknown option " + args[i]);
            }
        }
        DataStore store = new DataStore();
        try {
            store.replaceClassrooms(CsvImporter.readClassrooms(Paths.get(rooms)));
            store.replaceCourses(CsvImporter.readRegistrations(Paths.get(regs)));
        } catch (ImportException e) {
            System.out.println("IMPORT ERROR: " + e.getMessage());
            System.exit(2);
        }
        ExamScheduler.Result r = new ExamScheduler().generate(store.getCourses(), store.getClassrooms(),
                new ExamPeriod(days, slots), goal, limit);
        System.out.println(r.getMessage());
        if (!r.isSuccess()) System.exit(1);
        List<String> problems = ConstraintChecker.check(r.getSchedule(), store.getCourses(), store.getClassrooms());
        System.out.println("Constraint check: " + (problems.isEmpty() ? "OK" : problems));
        System.out.print(ScheduleViews.toText(ScheduleViews.COURSE_COLUMNS, ScheduleViews.forCourses(r.getSchedule())));
    }
}
