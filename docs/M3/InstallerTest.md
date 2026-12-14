# Installer test on a computer without development tools (TPS 18)

Tester: Toprak Ege Güldoğan · Date: <dd.mm.yyyy> · Installer: ExamScheduler-1.0.exe from workflow run <link>

Test computer: <Windows version> · Java installed? <no> · JDK/IDE installed? <no>

| # | Step | Expected | Result |
|---|------|----------|--------|
| 1 | Double-click the installer, choose the folder, finish | installs without asking for Java | |
| 2 | Start "ExamScheduler" from the Start menu / desktop shortcut | main window opens | |
| 3 | Import the two sample files, 10 days x 4 slots, Generate | valid schedule | |
| 4 | Open the four views | all show rows | |
| 5 | Help > Help contents | help opens without internet | |
| 6 | Uninstall from Windows settings | removed | |

Problems found: <GitHub Issue numbers, or "none">
