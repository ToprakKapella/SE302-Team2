@echo off
rem Starts Exam Scheduler with the Java runtime that was installed with it (folder runtime).
rem Use it if Windows blocks ExamScheduler.exe: the launcher made by jpackage is not code-signed,
rem and Smart App Control or an App Control (Device Guard) policy may block unsigned programs.
start "" "%~dp0..\runtime\bin\javaw.exe" -jar "%~dp0exam-scheduler.jar"
