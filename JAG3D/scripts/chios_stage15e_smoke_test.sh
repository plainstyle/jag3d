#!/usr/bin/env bash
# CHIOS Stage 15E smoke test.
#
# Prints Java version, JavaFX path, verifies key release resources exist,
# and invokes the full Stage 15E gate suite.
# Fails fast if key resources are missing.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}

cd "$ROOT_DIR"

echo "==========================================="
echo "  CHIOS STAGE 15E SMOKE TEST"
echo "==========================================="
echo ""

echo "--- Environment ---"
echo "Java version:"
java -version 2>&1
echo ""
echo "JavaFX : ${JAVAFX_LIB}"
echo ""

echo "--- Key resource checks ---"

MISSING=0

check_resource() {
    local label="$1"
    local path="$2"
    if [ -f "$path" ]; then
        echo "  [OK]     $label"
        echo "           $path"
    else
        echo "  [MISSING] $label"
        echo "            $path"
        MISSING=$((MISSING + 1))
    fi
}

check_executable() {
    local label="$1"
    local path="$2"
    if [ -x "$path" ]; then
        echo "  [OK]     $label (executable)"
        echo "           $path"
    elif [ -f "$path" ]; then
        echo "  [WARN]   $label (exists but not executable)"
        echo "           $path"
    else
        echo "  [MISSING] $label"
        echo "            $path"
        MISSING=$((MISSING + 1))
    fi
}

check_resource "Release README" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/release/STAGE15E_RELEASE_README.md"

check_resource "Release manifest" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/release/chios_release_manifest_stage15e.txt"

check_executable "Release helper script" \
    "JAG3D/scripts/chios_stage15e_release_pack.sh"

check_executable "Smoke-test script" \
    "JAG3D/scripts/chios_stage15e_smoke_test.sh"

check_resource "Stage 15A technical audit" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15A_TECHNICAL_AUDIT.md"

check_resource "Stage 15B Panos reconciliation" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15B_PANOS_THEORY_RECONCILIATION.md"

check_resource "Stage 15C numerical validation" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15C_NUMERICAL_VALIDATION.md"

check_resource "Stage 15D demo guide" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_CHIOS_DEMO_GUIDE.md"

check_resource "VPW300 config" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios"

check_resource "VPW300 fixture" \
    "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/vpw300_fixture.csv"

echo ""

if [ "$MISSING" -gt 0 ]; then
    echo "SMOKE TEST FAILED: $MISSING key resource(s) missing — aborting gate run."
    exit 1
fi

echo "All key resources present."
echo ""

echo "--- Running full gate suite ---"
bash "$SCRIPT_DIR/run_chios_stage15e_all_gates.sh"
