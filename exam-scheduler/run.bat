@echo off
rem Starts the Exam Scheduler GUI. Needs Java 17+ and the JavaFX SDK "lib" folder next to this file (folder name: javafx-lib).
java --module-path "%~dp0javafx-lib" --add-modules javafx.controls,javafx.web -jar "%~dp0exam-scheduler.jar"
