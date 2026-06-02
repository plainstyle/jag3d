#!/usr/bin/env bash
# CHIOS Stage 10I - print the manual production validation evidence pack.
# Run this script to obtain all paths and commands needed before starting
# the manual GUI validation session described in stage10i_manual_validation.md.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)

CHIOS_RES_DIR="$ROOT_DIR/JAG3D/resources/org/applied_geodesy/adjustment/network/chios"
VPW300_CONFIG_FILE="$CHIOS_RES_DIR/VPW300_chios_config.chios"
GUIDE_FILE="$CHIOS_RES_DIR/stage10i_manual_validation.md"
RECORD_FILE="$CHIOS_RES_DIR/stage10i_validation_record.md"
GATE_RUNNER="$ROOT_DIR/JAG3D/scripts/run_chios_stage10i_all_gates.sh"
GUI_LAUNCH_SCRIPT="$ROOT_DIR/JAG3D/scripts/run_chios_stage10h_jag3d_gui.sh"
EVIDENCE_DIR="/tmp/chios_stage10i_manual_validation"

echo "========================================="
echo "  CHIOS STAGE 10I MANUAL VALIDATION PACK"
echo "========================================="

echo ""
echo "--- Git identity ---"
cd "$ROOT_DIR"
echo "Branch : $(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo '(unknown)')"
echo "Commit : $(git rev-parse HEAD 2>/dev/null || echo '(unknown)')"
TAGS=$(git tag --points-at HEAD 2>/dev/null || true)
if [ -n "$TAGS" ]; then
    echo "Tags   : $TAGS"
else
    echo "Tags   : (none at HEAD)"
fi

echo ""
echo "--- Gate command ---"
echo "  bash $GATE_RUNNER 2>&1 | tee $EVIDENCE_DIR/gate_output.txt"

echo ""
echo "--- GUI launch command ---"
"$GUI_LAUNCH_SCRIPT" --print-command

echo ""
echo "--- File paths ---"
echo "VPW300 .chios config  : $VPW300_CONFIG_FILE"
echo "Manual validation guide: $GUIDE_FILE"
echo "Validation record     : $RECORD_FILE"

echo ""
echo "--- Recommended evidence output folder ---"
echo "  $EVIDENCE_DIR"
echo ""
echo "  To create it:"
echo "    mkdir -p $EVIDENCE_DIR"

echo ""
echo "--- Pre-flight checks ---"
FAIL=0
check_file() {
    if [ -f "$1" ]; then
        echo "  [OK ] $1"
    else
        echo "  [MISS] $1"
        FAIL=$((FAIL + 1))
    fi
}
check_file "$VPW300_CONFIG_FILE"
check_file "$GUIDE_FILE"
check_file "$RECORD_FILE"
check_file "$GATE_RUNNER"

if [ "$FAIL" -gt 0 ]; then
    echo ""
    echo "  $FAIL file(s) missing — resolve before starting manual validation."
    exit 1
fi
echo ""
echo "  All pre-flight files present. Proceed with stage10i_manual_validation.md."
