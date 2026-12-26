#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
mkdir -p build.tests
java com.sun.tools.javac.Main -encoding UTF-8 -d build.tests app/src/main/java/vn/netgt/camera/Tone.java tests/ToneTest.java
java -cp build.tests vn.netgt.camera.ToneTest
set -o pipefail
java com.sun.tools.javac.Main -encoding UTF-8 -d build.tests app/src/main/java/vn/netgt/camera/FilmCube.java tests/ColorParity.java
node tests/reference.mjs | java -cp build.tests vn.netgt.camera.ColorParity
java com.sun.tools.javac.Main -encoding UTF-8 -cp build.tests -d build.tests app/src/main/java/vn/netgt/camera/Optics.java tests/OpticsTest.java tests/SceneTest.java
java -cp build.tests vn.netgt.camera.OpticsTest
java -Djava.awt.headless=true -cp build.tests vn.netgt.camera.SceneTest
