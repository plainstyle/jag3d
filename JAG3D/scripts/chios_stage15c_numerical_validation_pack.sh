#!/usr/bin/env bash
# CHIOS Stage 15C numerical validation evidence pack helper.
#
# Prints:
#   - current branch and commit
#   - tags at HEAD
#   - exact full gate command
#   - path to Stage 15C report
#   - path to Stage 15C evidence file
#   - VPW300 config path
#   - VPW300 fixture path
#   - external validation sign-off statement
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)

cd "$ROOT_DIR"

echo "==========================================="
echo "  CHIOS STAGE 15C NUMERICAL VALIDATION PACK"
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

echo "--- Stage 15C gate command ---"
echo "  javac --module-path \"JAG3D/lib:\${JAVAFX_LIB:-/usr/share/openjfx/lib}\" \\"
echo "        --add-modules javafx.controls,javafx.swing \\"
echo "        -sourcepath \"JAG3D/src:JAG3D/resources\" \\"
echo "        -d \"\$CLASS_DIR\" \\"
echo "        JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosStage15CNumericalValidationPackTest.java"
echo ""
echo "  java --class-path \"\$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:\${JAVAFX_LIB:-/usr/share/openjfx/lib}/*\" \\"
echo "       org.applied_geodesy.adjustment.network.chios.ChiosStage15CNumericalValidationPackTest"
echo ""

echo "--- Stage 15C report ---"
echo "  Resource path : org/applied_geodesy/adjustment/network/chios/audit/STAGE15C_NUMERICAL_VALIDATION.md"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15C_NUMERICAL_VALIDATION.md"
echo ""

echo "--- Stage 15C evidence file ---"
echo "  Resource path : org/applied_geodesy/adjustment/network/chios/audit/chios_numerical_validation_stage15c.txt"
echo "  File path     : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/chios_numerical_validation_stage15c.txt"
echo ""

echo "--- VPW300 configuration ---"
echo "  Config class  : org/applied_geodesy/adjustment/network/chios/ChiosStraightProjectFactory.java"
echo "  Config path   : JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosStraightProjectFactory.java"
echo ""

echo "--- VPW300 fixture ---"
echo "  Fixture path  : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/vpw300_fixture.csv"
echo ""

echo "--- External validation sign-off ---"
echo "  NOTICE: External Excel/manual validation of the circular arc preview"
echo "  is a SEPARATE sign-off item and has NOT been completed."
echo "  Stage 15C gates prove mathematical and structural correctness only."
echo "  A field-data comparison or independent Excel/solver comparison must"
echo "  be explicitly supplied and recorded before circular arc GUI writeback"
echo "  is enabled.  This script does not constitute that sign-off."
echo ""

echo "==========================================="
echo "  END OF CHIOS STAGE 15C VALIDATION PACK"
echo "==========================================="
