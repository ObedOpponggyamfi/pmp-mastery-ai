#!/bin/bash
# Compiles and tests the engine without Android Studio, using the Kotlin compiler that ships inside Gradle.
cd "$(dirname "$0")/.."; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS; G=${GRADLE_LIB:-/opt/gradle/lib}; O=${OUT:-/tmp/engine}; rm -rf $O; mkdir -p $O
KC=$(ls $G/kotlin-{compiler,daemon}-embeddable*.jar $G/kotlin-{stdlib,reflect,script-runtime}-2*.jar $G/kotlinx-coroutines*.jar $G/annotations-*.jar $G/trove*.jar 2>/dev/null | tr '\n' ':'); LIB=$(ls $G/kotlin-stdlib-2*.jar):$G/junit-4.13.2.jar:$(ls $G/hamcrest-core*.jar $G/plugins/hamcrest-core*.jar 2>/dev/null | head -1)
java -cp "$KC" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -jvm-target 17 -cp "$LIB" -d $O engine/src "$@" 2>&1 | grep -v '^warning' ; [ -d $O/com ] || exit 1
[ -d content ] && export CONTENT_DIR=$PWD/app/src/main/assets/content
java -cp "$O:$LIB" org.junit.runner.JUnitCore $(cd engine/src/test/kotlin && find . -name '*Test.kt' | sed 's#^\./##;s#/#.#g;s#\.kt$##') | grep -vE '^\s+at (org.junit|java|jdk|sun)' | tail -${LINES_MAX:-60}
