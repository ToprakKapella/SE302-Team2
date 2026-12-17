# User test with the sample data (TPS 36)

Tester: Claude (AI assistant) for Gökberk Erken · Date: 17.12.2026 · Version: source of commit 6a7d507 (same code as the installer of Actions run #2), built with JDK 21 + JavaFX 11 and run on Linux (virtual screen). The Windows installer itself was not used in this run; it is tested separately in docs/M3/InstallerTest.md.

Goal: use the program like the customer would, with only the Help window as guide (Non-functional Requirement 1),
and record every problem as a GitHub Issue (Issues > New issue; title = short problem, body = steps, expected, seen).

## Tasks
| # | Task (using only Help > Help contents) | Done without help? | Time | Notes |
|---|----------------------------------------|--------------------|------|-------|
| 1 | Import the classroom and registration sample files | Yes (Help 1, Quick start) | n/a | File > Import classrooms... / Import registrations...; 10 classrooms and 20 courses (40 students each) appear in the tables. The message "Imported sampleData_AllAttendanceLists.csv." is only visible on the Schedule tab. |
| 2 | Generate a schedule for 10 days x 4 slots | Yes | n/a | Days 10, Slots 4 are the default values. "A valid schedule was found: 20 exams in 10 days x 4 slots. Open the Views tab to see it." |
| 3 | Find the exams of student Std_ID_121 | Yes (Help 5) | n/a | View "By student"; the Item box already contains Std_ID_001, so it must be cleared before typing 121. Typing 121 filters the list to Std_ID_121; Enter shows 8 exams (CourseCode_02, 08, 09, 10, 12, 15, 18, 20), the same 8 courses as in the registration file. |
| 4 | Find the day, slot and classroom of CourseCode_07 | Yes | n/a | View "By course": CourseCode_07 - day 4, slot 1, Classroom_01. |
| 5 | Show all exams of Day 3 | Yes | n/a | View "By day", Item "Day 3": slot 1 CourseCode_05, slot 3 CourseCode_06, both in Classroom_01. |
| 6 | Show all exams in Classroom_05 | Yes | n/a | Empty table ("No content in table"). Correct: with "No optimization" all 20 exams were placed in Classroom_01 (allowed, every room has 40 seats). |
| 7 | Try 5 days x 4 slots and explain the message in your own words | Yes | n/a | "No valid schedule exists for 5 days x 4 slots: 20 of the courses share students pairwise ... at least 10 days are needed." In my words: every course shares students with every other course, so no two exams can be in the same slot or in consecutive slots; at most 2 exams fit on a day, so 20 exams need at least 10 days. After this message the Views tab still showed the previous 10-day schedule (Issue 1). |
| 8 | Add a classroom, rename a course, remove a student, then generate again | Yes, with one extra click | n/a | Added Classroom_11 (60); renamed CourseCode_01 to CourseCode_01A; removed Std_ID_005 from CourseCode_02 (40 -> 39). After each change the status says "Data changed - generate the schedule again." and Views shows "No schedule generated yet". After a rename or removal the course is no longer selected, so the next "Remove student" first shows "Select a course first." / "Select a course and a student." (Issue 2). Generate with 10 x 4 found a valid schedule; the renamed course and the new room are used. |
| 9 | Try both goals and describe the difference | Yes (Help 4) | n/a | With 10 days every goal needs all 10 days (minimum), so 15 days were used. "Spread the exams evenly": 20 exams on all 15 days (1 or 2 per day). "Finish the exams in the fewest days": "20 exams in 10 day(s) of the 15 available", the day list shows only Day 1 - Day 10. |

## Check of the views (manual)
Schedule: 15 days x 4 slots, goal "Finish the exams in the fewest days", after the changes of task 8.
Std_ID_121 (8 exams) and Std_ID_181 (8 exams, including CourseCode_01A): every row of the student view has the same day, slot and classroom as the course in the course view, and the course lists match the registration file. Result: correct for both students. No student has two exams in consecutive slots or more than two exams on a day.

## Issues opened
1. After "No valid schedule", the Views tab still shows the previous schedule (bug, design Figure "state diagram": Generating -> DataReady).
2. Courses tab: the selected course is lost after Rename or Remove student (usability).
