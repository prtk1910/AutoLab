#!/bin/sh
# Host tests. Needs a JDK; the Android classes are replaced by the desktop ones in tests/desktop.
set -eu
cd "$(dirname "$0")"
out=build/test
rm -rf "$out" && mkdir -p "$out"
src=src/main/java/org/openpmca/autolab
javac -nowarn -d "$out" tests/desktop/android/graphics/*.java \
    $src/Pupil.java tests/PupilTest.java $src/Ink.java $src/Goal.java $src/Exposure.java $src/Coach.java $src/Icons.java $src/Auto.java tests/AutoLabTest.java
java -ea -Djava.awt.headless=true -cp "$out" org.openpmca.autolab.AutoLabTest
java -ea -cp "$out" org.openpmca.autolab.PupilTest
