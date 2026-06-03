#!/usr/bin/env bash
# CHIOS Stage 15D demonstration package helper.
#
# Prints:
#   - current branch and commit
#   - tags at HEAD
#   - full gate command
#   - demo guide path
#   - demo script path
#   - expected outputs path
#   - Stage 15A audit path
#   - Stage 15B reconciliation path
#   - Stage 15C numerical validation path
#   - statement that circular arc GUI writeback is disabled
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)

cd "$ROOT_DIR"

echo "==========================================="
echo "  CHIOS STAGE 15D DEMONSTRATION PACK"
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
echo "  bash JAG3D/scripts/run_chios_stage15d_all_gates.sh"
echo "  Expected: ALL 47 CHIOS GATES PASSED"
echo ""

echo "--- Demo guide ---"
echo "  Resource path : org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_CHIOS_DEMO_GUIDE.md"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_CHIOS_DEMO_GUIDE.md"
echo ""

echo "--- Demo script ---"
echo "  Resource path : org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_DEMO_SCRIPT.md"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_DEMO_SCRIPT.md"
echo ""

echo "--- Expected outputs ---"
echo "  Resource path : org/applied_geodesy/adjustment/network/chios/demo/chios_demo_expected_outputs_stage15d.txt"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/chios_demo_expected_outputs_stage15d.txt"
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

echo "--- Capability status ---"
echo "  CIRCULAR ARC GUI WRITEBACK: DISABLED"
echo "  ChiosAlignmentCapability.supportsWriteback(arc)      = false"
echo "  ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false"
echo "  Reason: pending Panos theory sign-off and external Excel/manual validation."
echo ""

echo "--- External validation sign-off ---"
echo "  NOTICE: External Excel/manual validation of the circular arc preview"
echo "  is a SEPARATE sign-off item and has NOT been completed."
echo "  Stage 15D does not constitute that sign-off."
echo ""

echo "==========================================="
echo "  END OF CHIOS STAGE 15D DEMO PACK"
echo "==========================================="
