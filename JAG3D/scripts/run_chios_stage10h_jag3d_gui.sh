#!/usr/bin/env bash
# CHIOS Stage 10H - build a launcher from the current source tree and run JAG3D.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}
CLASS_DIR=${CHIOS_STAGE10H_CLASS_DIR:-/tmp/chios-stage10h-jag3d-classes}

COMPILE_COMMAND="javac --module-path \"JAG3D/lib:${JAVAFX_LIB}\" --add-modules javafx.controls,javafx.swing -sourcepath \"JAG3D/src:JAG3D/resources\" -d \"${CLASS_DIR}\" JAG3D/src/org/applied_geodesy/jag3d/JAG3DApp.java"
LAUNCH_COMMAND="java --module-path \"JAG3D/lib:${JAVAFX_LIB}\" --add-modules javafx.controls,javafx.swing --class-path \"${CLASS_DIR}:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*\" org.applied_geodesy.jag3d.JAG3DApp"

if [ "${1:-}" = "--print-command" ]; then
    echo "COMPILE: ${COMPILE_COMMAND}"
    echo "LAUNCH:  ${LAUNCH_COMMAND}"
    exit 0
fi

cd "$ROOT_DIR"
rm -rf "$CLASS_DIR"
mkdir -p "$CLASS_DIR"

javac \
    --module-path "JAG3D/lib:${JAVAFX_LIB}" \
    --add-modules javafx.controls,javafx.swing \
    -sourcepath "JAG3D/src:JAG3D/resources" \
    -d "$CLASS_DIR" \
    JAG3D/src/org/applied_geodesy/jag3d/JAG3DApp.java

exec java \
    --module-path "JAG3D/lib:${JAVAFX_LIB}" \
    --add-modules javafx.controls,javafx.swing \
    --class-path "$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*" \
    org.applied_geodesy.jag3d.JAG3DApp "$@"
