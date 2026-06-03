#!/usr/bin/env bash
# CHIOS Stage 15E — run all previous 47 CHIOS gates, compile the build and
# release packaging gate test, run the gate, then print the final summary.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
CLASS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/chios-stage15e-classes.XXXXXX")
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}

cleanup() { rm -rf "$CLASS_DIR"; }
trap cleanup EXIT

cd "$ROOT_DIR"

CHIOS_PKG=org/applied_geodesy/adjustment/network/chios

echo "========================================="
echo "  CHIOS STAGE 15E - PREVIOUS 47 GATES"
echo "========================================="
"$SCRIPT_DIR/run_chios_stage15d_all_gates.sh"

echo ""
echo "========================================="
echo "  CHIOS STAGE 15E - COMPILING"
echo "========================================="

javac \
    --module-path "JAG3D/lib:${JAVAFX_LIB}" \
    --add-modules javafx.controls,javafx.swing \
    -sourcepath "JAG3D/src:JAG3D/resources" \
    -d "$CLASS_DIR" \
    JAG3D/src/${CHIOS_PKG}/ChiosStage15EBuildReleasePackagingTest.java

echo "  Compilation OK"

CP="$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*"

echo ""
echo "========================================="
echo "  GATE: ChiosStage15EBuildReleasePackagingTest"
echo "========================================="
java --class-path "$CP" \
    org.applied_geodesy.adjustment.network.chios.ChiosStage15EBuildReleasePackagingTest
echo "  -> PASSED"

echo ""
echo "========================================="
echo "ALL 48 CHIOS GATES PASSED"
