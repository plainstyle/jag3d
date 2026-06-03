#!/usr/bin/env bash
# CHIOS Stage 15E release pack helper.
#
# Prints:
#   - current branch and commit
#   - tags at HEAD
#   - full gate command
#   - release README path
#   - release manifest path
#   - Stage 15A audit path
#   - Stage 15B reconciliation path
#   - Stage 15C numerical validation path
#   - Stage 15D demo guide path
#   - VPW300 config path
#   - VPW300 fixture path
#   - statement that circular arc GUI writeback is disabled
#   - statement that external Excel/manual validation is pending
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)

cd "$ROOT_DIR"

echo "==========================================="
echo "  CHIOS STAGE 15E RELEASE PACK"
echo "==========================================="
echo ""

echo "--- Git state ---"
echo "Branch : $(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo '(unknown)')"
echo "Commit : $(git rev-parse HEAD 2>/dev/null || echo '(unknown)')"
TAGS=$(git tag --points-at HEAD 2>/dev/null || true)
if [ -z "$TAGS" ]; then
    echo "Tags   : (none at HEAD)"
else
    echo "Tags   : $TAGS"
fi
echo ""

echo "--- Gate command ---"
echo "  bash JAG3D/scripts/run_chios_stage15e_all_gates.sh"
echo "  Expected: ALL 48 CHIOS GATES PASSED"
echo ""

echo "--- Release README ---"
echo "  Resource path : org/applied_geodesy/adjustment/network/chios/release/STAGE15E_RELEASE_README.md"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/release/STAGE15E_RELEASE_README.md"
echo ""

echo "--- Release manifest ---"
echo "  Resource path : org/applied_geodesy/adjustment/network/chios/release/chios_release_manifest_stage15e.txt"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/release/chios_release_manifest_stage15e.txt"
echo ""

echo "--- Stage 15A audit ---"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15A_TECHNICAL_AUDIT.md"
echo ""

echo "--- Stage 15B Panos reconciliation ---"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15B_PANOS_THEORY_RECONCILIATION.md"
echo "  Checklist     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15B_PANOS_REVIEW_CHECKLIST.md"
echo ""

echo "--- Stage 15C numerical validation ---"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15C_NUMERICAL_VALIDATION.md"
echo "  Evidence file : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/chios_numerical_validation_stage15c.txt"
echo ""

echo "--- Stage 15D demo guide ---"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_CHIOS_DEMO_GUIDE.md"
echo "  Script        : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_DEMO_SCRIPT.md"
echo ""

echo "--- VPW300 configuration ---"
echo "  Config path   : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios"
echo ""

echo "--- VPW300 fixture ---"
echo "  Fixture path  : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/vpw300_fixture.csv"
echo ""

echo "--- Capability status ---"
echo "  CIRCULAR ARC GUI WRITEBACK: DISABLED"
echo "  ChiosAlignmentCapability.supportsWriteback(arc)      = false"
echo "  ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false"
echo "  Reason: pending Panos theory sign-off and external Excel/manual validation."
echo ""

echo "--- External validation sign-off ---"
echo "  NOTICE: External Excel/manual validation of the circular arc preview"
echo "  is a SEPARATE sign-off item and has NOT been completed."
echo "  Stage 15E does not constitute that sign-off."
echo ""

echo "==========================================="
echo "  END OF CHIOS STAGE 15E RELEASE PACK"
echo "==========================================="
