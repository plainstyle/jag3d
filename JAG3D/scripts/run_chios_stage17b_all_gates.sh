#!/usr/bin/env bash
# CHIOS Stage 17B — run all previous 53 CHIOS gates, compile the Pyrichios
# result pane layout polish gate test, run the gate, then print the final
# summary.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
CLASS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/chios-stage17b-classes.XXXXXX")
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}

cleanup() { rm -rf "$CLASS_DIR"; }
trap cleanup EXIT

cd "$ROOT_DIR"

CHIOS_PKG=org/applied_geodesy/adjustment/network/chios

echo "========================================="
echo "  CHIOS STAGE 17B - PREVIOUS 53 GATES"
echo "========================================="
"$SCRIPT_DIR/run_chios_stage17a_all_gates.sh"

echo ""
echo "========================================="
echo "  CHIOS STAGE 17B - COMPILING"
echo "========================================="

javac \
    -encoding UTF-8 \
    --module-path "JAG3D/lib:${JAVAFX_LIB}" \
    --add-modules javafx.controls,javafx.swing \
    -sourcepath "JAG3D/src:JAG3D/resources" \
    -d "$CLASS_DIR" \
    JAG3D/src/${CHIOS_PKG}/ChiosStage17BPyrichiosResultPaneLayoutTest.java

echo "  Compilation OK"

CP="$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*"

echo ""
echo "========================================="
echo "  GATE: ChiosStage17BPyrichiosResultPaneLayoutTest"
echo "========================================="
java --class-path "$CP" \
    org.applied_geodesy.adjustment.network.chios.ChiosStage17BPyrichiosResultPaneLayoutTest
echo "  -> PASSED"

echo ""
echo "========================================="
echo "ALL 54 CHIOS GATES PASSED"
