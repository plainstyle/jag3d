#!/usr/bin/env bash
# CHIOS Stage 14H — run all previous 42 CHIOS gates, compile the circular
# arc backend production writeback service and its gate test, run the gate,
# then print the final summary.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
CLASS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/chios-stage14h-classes.XXXXXX")
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}

cleanup() { rm -rf "$CLASS_DIR"; }
trap cleanup EXIT

cd "$ROOT_DIR"

CHIOS_PKG=org/applied_geodesy/adjustment/network/chios

echo "========================================="
echo "  CHIOS STAGE 14H - PREVIOUS 42 GATES"
echo "========================================="
"$SCRIPT_DIR/run_chios_stage14g_all_gates.sh"

echo ""
echo "========================================="
echo "  CHIOS STAGE 14H - COMPILING"
echo "========================================="

javac \
    --module-path "JAG3D/lib:${JAVAFX_LIB}" \
    --add-modules javafx.controls,javafx.swing \
    -sourcepath "JAG3D/src:JAG3D/resources" \
    -d "$CLASS_DIR" \
    JAG3D/src/${CHIOS_PKG}/ChiosCircularArcBackendProductionWorkflowService.java \
    JAG3D/src/${CHIOS_PKG}/ChiosCircularArcBackendProductionWriteBackGuardTest.java

echo "  Compilation OK"

CP="$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*"

echo ""
echo "========================================="
echo "  GATE: ChiosCircularArcBackendProductionWriteBackGuardTest"
echo "========================================="
java --class-path "$CP" \
    org.applied_geodesy.adjustment.network.chios.ChiosCircularArcBackendProductionWriteBackGuardTest
echo "  -> PASSED"

echo ""
echo "========================================="
echo "ALL 43 CHIOS GATES PASSED"
