#!/usr/bin/env python3
"""Run production gesture/area/idle logic with isolated Android event substitutes.

Uses kotlinc from PATH, or the Kotlin compiler shipped with a Gradle installation.
The fake android.* classes never enter the app or its standard JUnit classpath.
"""
import argparse
import os
from pathlib import Path
import shutil
import subprocess
import tempfile

here = Path(__file__).resolve().parent
root = here.parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--gradle-home', default=os.environ.get('GRADLE_HOME'))
args = parser.parse_args()
source = root / 'app/src/main/java/com/dps/droidpadmacos'
sources = [source/'touchpad/EnhancedGestureDetector.kt', source/'touchpad/TabletMode.kt',
           source/'bluetooth/IdleMouseReporter.kt', *here.glob('*.kt')]
java_home = os.environ.get('JAVA_HOME')
java = str(Path(java_home)/'bin/java') if java_home else shutil.which('java')
if not java:
    parser.error('Install a JDK or set JAVA_HOME.')
kotlinc = shutil.which('kotlinc')
with tempfile.TemporaryDirectory(prefix='droidpad-trackpad-checks-') as temp:
    jar = Path(temp)/'checks.jar'
    if args.gradle_home:
        lib = Path(args.gradle_home)/'lib'
        stdlib = next(lib.glob('kotlin-stdlib-*.jar'), None)
        if not stdlib:
            parser.error('--gradle-home must name a Gradle installation containing lib/kotlin-stdlib-*.jar.')
        compile_cmd = [java, '-cp', lib/'*', 'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler',
                       '-no-stdlib', '-no-reflect', '-classpath', stdlib, '-d', jar, *sources]
        classpath = str(jar) + os.pathsep + str(stdlib)
    elif kotlinc:
        compile_cmd = [kotlinc, *sources, '-include-runtime', '-d', jar]
        classpath = str(jar)
    else:
        parser.error('Install Kotlin, or use --gradle-home /path/to/gradle-8.13 (also accepts GRADLE_HOME).')
    subprocess.run([str(arg) for arg in compile_cmd], check=True)
    for main in ('GestureChecksKt', 'TabletModeChecksKt', 'IdleMouseChecksKt'):
        subprocess.run([java, '-cp', classpath, main], check=True)
