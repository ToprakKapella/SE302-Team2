# Integration test with the sample data (TPS 28)

Tester: Arda Korkmaz - Date: 17.12.2026 - Version: commit `e36d4cf` (e36d4cf10fe8a2e5d38992c751a44c519aed8f76) - Computer: Ubuntu 24.04.5 LTS (Linux) sandbox, OpenJDK 21.0.13.1 -- the GUI was driven under a virtual display (Xvfb + openbox), not on a Windows machine

Run the application (`run.bat`, or the installer when it is ready) and fill in the "Result" column.
Write what you actually saw; open a GitHub Issue for every problem and put its number in the table.

| # | Step | Expected | Result |
|---|------|----------|--------|
| 1 | File > Import classrooms: `sampleData_AllClassroomsAndTheirCapacities.csv` | 10 classrooms in the Classrooms tab | Pass. Classroom_01-Classroom_10 appeared, capacity 40 each. |
| 2 | File > Import registrations: `sampleData_AllAttendanceLists.csv` | 20 courses, 40 students each | Pass. CourseCode_01-CourseCode_20, 40 students each. |
| 3 | File > Import student list: `sampleData_AllStudents.csv` | no warning (all 239 registered students are in the list) | Pass. No warning dialog appeared. |
| 4 | Schedule tab: Days 10, Slots per day 4, Goal "No optimization", Generate | "A valid schedule was found: 20 exams in 10 days x 4 slots." | Pass. Message shown exactly. |
| 5 | Views: By classroom / By student / By course / By day | every view shows rows; By course shows 20 rows | Pass. All four views showed rows; By course listed CourseCode_01-20 (20 rows). |
| 6 | Views > By student: type `121` | the list is filtered to Std_ID_121 | Pass. |
| 7 | Days 5, Slots 4, Generate | "No valid schedule exists for 5 days x 4 slots: ... at least 10 days are needed." | Pass. Full message: "No valid schedule exists for 5 days x 4 slots: 20 of the courses share students pairwise, so they need different slots, and with 4 slots per day at most 2 of them fit on one day (no two in consecutive slots); at least 10 days are needed. The mandatory constraints cannot be relaxed; increase the number of days (or slots) and try again." Also observed: the Views tab correctly went back to "No schedule generated yet" (the previous valid schedule from step 4 was discarded, not left stale). |
| 8 | Days 7, Slots 5, Generate | valid schedule | Pass. "A valid schedule was found: 20 exams in 7 days x 5 slots." |
| 9 | Goal "Finish the exams in the fewest days", Days 12 | valid schedule that ends on day 10 | Valid schedule found, but it ended on **day 7**, not day 10: "A valid schedule was found: 20 exams in 7 day(s) of the 12 available." This is not a bug -- step 8 leaves Slots per day at 5 and this step does not say to change it back to 4, so the program (correctly) optimized for 5 slots/day, where 7 days is enough. Re-running this step with Slots per day set back to 4 does give exactly "ends on day 10" (also confirmed by the project's own GoalTests: "12 days x 4 slots FEWEST_DAYS: finishes on day 10, the smallest possible"). Note for whoever maintains this checklist: step 9 should probably say "Slots 4" explicitly. |
| 10 | Goal "Spread the exams evenly over the days", Days 20 | one exam on every day | Pass. "A valid schedule was found: 20 exams in 20 days x 5 slots." Checked By day view for Day 1 and Day 10: exactly 1 exam on each. |
| 11 | Classrooms: Add "Lab_1" with capacity 0 | error "Capacity of a classroom must be positive." | Pass. Exact message shown. |
| 12 | Courses: select CourseCode_01, Add student `Std_ID_170` | error "Student already registered." | Pass. Exact message shown. |
| 13 | Change a classroom capacity in the CSV, import it again, Generate | new data used, new schedule | Pass. Set Classroom_01 to 50 in the CSV, re-imported: Classrooms tab showed 50; Generate produced a new valid schedule using the updated data. |
| 14 | Import a classroom file whose second line is `Classroom_01;` | import fails with the line number, data unchanged | Pass. "Import failed (nothing was changed): Line 2 of the classroom file is not in the form 'name;capacity': "Classroom_01;"." Classrooms tab confirmed unchanged afterward. |
| 15 | Help > Help contents | help window opens | Pass. A "Exam Scheduler - Help" window opened with a quick-start guide and file-format reference. |

Command line check (no window): `java -jar exam-scheduler.jar --classrooms sampleData/sampleData_AllClassroomsAndTheirCapacities.csv --registrations sampleData/sampleData_AllAttendanceLists.csv --days 10 --slots 4`
Result: `A valid schedule was found: 20 exams in 10 days x 4 slots.` / `Constraint check: OK`

Also ran the full automated test suite (`sh build.sh test`): **70/70 passed** (32 ImportTests + 20 TestRunner + 18 GoalTests), 0 failed.

Issues opened: none. Everything behaved as expected except the one noted ambiguity in step 9 of this checklist (not a program defect -- see the Result cell above).
