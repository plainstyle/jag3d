#!/usr/bin/env bash
# CHIOS Stage 13B - run all previous 33 CHIOS gates, compile the circular
# arc configuration registry gate, run it, then print the final summary.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
CLASS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/chios-stage13b-classes.XXXXXX")
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}

cleanup() { rm -rf "$CLASS_DIR"; }
trap cleanup EXIT

cd "$ROOT_DIR"

CHIOS_PKG=org/applied_geodesy/adjustment/network/chios

echo "========================================="
echo "  CHIOS STAGE 13B - PREVIOUS 33 GATES"
echo "========================================="
"$SCRIPT_DIR/run_chios_stage13a_all_gates.sh"

echo ""
echo "========================================="
echo "  CHIOS STAGE 13B - COMPILING REGISTRY GATE"
echo "========================================="

javac \
    --module-path "JAG3D/lib:${JAVAFX_LIB}" \
    --add-modules javafx.controls,javafx.swing \
    -sourcepath "JAG3D/src:JAG3D/resources" \
    -d "$CLASS_DIR" \
    JAG3D/src/${CHIOS_PKG}/ChiosCircularArcConfigurationRegistryTest.java

echo "  Compilation OK"

CP="$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*"

echo ""
echo "========================================="
echo "  GATE: ChiosCircularArcConfigurationRegistryTest"
echo "========================================="
java --class-path "$CP" \
    org.applied_geodesy.adjustment.network.chios.ChiosCircularArcConfigurationRegistryTest
echo "  -> PASSED"

echo ""
echo "========================================="
echo "ALL 34 CHIOS GATES PASSED"
