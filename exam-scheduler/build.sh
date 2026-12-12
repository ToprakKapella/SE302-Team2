#!/bin/sh
# Builds out/ and exam-scheduler.jar. Needs JDK 17+ and the JavaFX SDK (JavaFX 17+).
# Set FX to the folder with the JavaFX jars, e.g. FX=/usr/share/openjfx/lib sh build.sh test
FX=${FX:-/usr/share/openjfx/lib}
set -e
rm -rf out && mkdir out
javac --release 17 --module-path "$FX" --add-modules javafx.controls,javafx.web -d out $(find src/main/java -name '*.java')
cp src/main/resources/help.html out/
printf 'Main-Class: com.team2.examscheduler.Main\n' > manifest.txt
jar cfm exam-scheduler.jar manifest.txt -C out .
rm manifest.txt
if [ "$1" = "test" ]; then
  rm -rf testout && mkdir testout
  javac --release 17 -cp out -d testout $(find src/test/java -name '*.java')
  java -cp out:testout com.team2.examscheduler.ImportTests sampleData
  java -cp out:testout com.team2.examscheduler.TestRunner sampleData
  java -cp out:testout com.team2.examscheduler.GoalTests sampleData
fi
