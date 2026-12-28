#!/usr/bin/env bash
set -eu
cd "$(dirname "$0")/.."
mkdir -p build.tests
java com.sun.tools.javac.Main -encoding UTF-8 -d build.tests app/src/main/java/vn/netgt/camera/Tone.java tests/ToneTest.java
java -cp build.tests vn.netgt.camera.ToneTest
java com.sun.tools.javac.Main -encoding UTF-8 -d build.tests app/src/main/java/vn/netgt/camera/ZoomFlow.java app/src/main/java/vn/netgt/camera/ZoomFrames.java tests/ZoomFlowTest.java
java -cp build.tests vn.netgt.camera.ZoomFlowTest
set -o pipefail
java com.sun.tools.javac.Main -encoding UTF-8 -d build.tests app/src/main/java/vn/netgt/camera/Engine.java app/src/main/java/vn/netgt/camera/FilmCube.java tests/ColorParity.java
node tests/reference.mjs | java -cp build.tests vn.netgt.camera.ColorParity
java com.sun.tools.javac.Main -encoding UTF-8 -cp build.tests -d build.tests app/src/main/java/vn/netgt/camera/Optics.java app/src/main/java/vn/netgt/camera/Framing.java tests/AdaptiveTest.java tests/VeilParity.java tests/OpticsTest.java tests/SceneTest.java
java -cp build.tests vn.netgt.camera.OpticsTest
java -cp build.tests vn.netgt.camera.AdaptiveTest
node tests/veil.mjs | java -cp build.tests vn.netgt.camera.VeilParity
java -Djava.awt.headless=true -cp build.tests vn.netgt.camera.SceneTest
if [ -n "${NETGT_SAMPLES:-}" ]; then
    java com.sun.tools.javac.Main -encoding UTF-8 -cp build.tests -d build.tests tests/LaunchSamples.java
    java -Djava.awt.headless=true -cp build.tests vn.netgt.camera.LaunchSamples "$NETGT_SAMPLES"
fi
