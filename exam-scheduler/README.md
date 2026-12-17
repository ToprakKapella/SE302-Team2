# Exam Scheduler – Team 2 (SE302, Section 2)

Windows desktop application (Java 17+, JavaFX) that creates an exam schedule from a classroom file and a course
registration file. Design: `docs/M2_DesignDocument/SE302_DesignDocument_2_2.pdf`.

## Build and test
Needs JDK 17+ and the JavaFX SDK (17+). No Maven or Gradle.

    FX=<JavaFX SDK lib folder> sh build.sh test

`build.sh` compiles `src/main/java` into `exam-scheduler.jar`; with `test` it also runs `ImportTests` (CSV import)
and `TestRunner` (constraints, algorithm, data store) on `sampleData/`.

## Run
- GUI: put the JavaFX SDK `lib` files into a folder `javafx-lib` next to the jar and start `run.bat`.
- Command line (no JavaFX needed):
  `java -jar exam-scheduler.jar --classrooms A.csv --registrations B.csv --days 10 --slots 4 [--goal FEWEST_DAYS] [--limit 20000]`

## Installer
GitHub Actions > "Windows installer" > Run workflow builds a Windows installer (.exe) with Java and JavaFX bundled.
Pushing a tag such as `v1.0` attaches the installer to the GitHub Release of that tag.

If Windows does not start ExamScheduler.exe (it closes at once, or the command line says it "was blocked by your
organization's Device Guard policy"), Windows is blocking the start program because it is not code-signed
(Smart App Control or an App Control policy). The program itself is fine: open the installation folder
(default `C:\Program Files\ExamScheduler`), then the folder `app`, and double-click `ExamScheduler.bat`. It starts the
same program with the Java runtime installed with it (`runtime\bin\javaw.exe`, signed by the Eclipse Foundation).

The sample data needs at least 10 days x 4 slots or 7 days x 5 slots; for 5 x 4 there is no schedule and the
program explains why.
