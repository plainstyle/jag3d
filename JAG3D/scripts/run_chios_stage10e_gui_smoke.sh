#!/usr/bin/env bash
# CHIOS Stage 10E - GUI launch smoke gate.
#
# Runs all 19 Stage 10D gates plus the Stage 10E GUI launch smoke gate
# (ChiosGuiLaunchSmokeTest) that verifies the real launchable GUI wiring:
#   - MenuItemType carries CHIOS_PREVIEW and CHIOS_WRITE_BACK
#   - ChiosGuiWorkflowController.getInstance() is identity-stable
#   - defaultVPW300Alignment() returns VPW300-named alignment
#   - writeBackPendingResult() guard without prior preview throws
#   - VPW300 fixture preview produces a READY result model
#   - VPW300 fixture writeback satisfies the CHIOS convention
#     JAG3D X = Northing, JAG3D Y = Easting
#
# GUI launch command (requires compiled module or pre-built jag3d.jar):
#   java --enable-native-access=javafx.graphics \
#        --module-path "<javafx-lib>:<jag3d-jar>:<lib>" \
#        --module org.applied_geodesy.jag3d/org.applied_geodesy.jag3d.ui.JAG3D
#
# Manual smoke-test steps are printed at the end of this script.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
CLASS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/chios-stage10e-classes.XXXXXX")
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}

cleanup() { rm -rf "$CLASS_DIR"; }
trap cleanup EXIT

cd "$ROOT_DIR"

CHIOS_PKG=org/applied_geodesy/adjustment/network/chios

javac \
    --module-path "JAG3D/lib:${JAVAFX_LIB}" \
    --add-modules javafx.controls,javafx.swing \
    -sourcepath "JAG3D/src:JAG3D/resources" \
    -d "$CLASS_DIR" \
    JAG3D/src/${CHIOS_PKG}/ChiosVPW300ConventionTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosJacobianTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosLiveWiringTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosLiveAssemblyScatterTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosEstimateModelSmokeTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosStraightProjectFactoryTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosReadOnlyAdapterTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosVPW300AdjustmentSolveTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosResultWriteBackTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosStraightProjectFactorySolvableTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosResultPersistenceTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosEndToEndVPW300WorkflowTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosEndToEndInvalidSyntaxTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosVPW300FixtureAdapterTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosReadWriteAdapterWorkflowTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosChainageObservationModelTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosLiveChainageAssemblyTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosGuiResultTableModelTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosGuiWorkflowService.java \
    JAG3D/src/${CHIOS_PKG}/ChiosGuiWorkflowIntegrationTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosGuiLaunchSmokeTest.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosResultDisplayPane.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/resultpane/UIGlobalResultPaneBuilder.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/menu/MenuItemType.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/menu/MenuEventHandler.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/menu/UIMenuBuilder.java

CP="$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*"

GATES=(
    "ChiosVPW300ConventionTest"
    "ChiosJacobianTest"
    "ChiosLiveWiringTest"
    "ChiosLiveAssemblyScatterTest"
    "ChiosEstimateModelSmokeTest"
    "ChiosStraightProjectFactoryTest"
    "ChiosReadOnlyAdapterTest"
    "ChiosVPW300AdjustmentSolveTest"
    "ChiosResultWriteBackTest"
    "ChiosStraightProjectFactorySolvableTest"
    "ChiosResultPersistenceTest"
    "ChiosEndToEndVPW300WorkflowTest"
    "ChiosEndToEndInvalidSyntaxTest"
    "ChiosVPW300FixtureAdapterTest"
    "ChiosReadWriteAdapterWorkflowTest"
    "ChiosChainageObservationModelTest"
    "ChiosLiveChainageAssemblyTest"
    "ChiosGuiResultTableModelTest"
    "ChiosGuiWorkflowIntegrationTest"
    "ChiosGuiLaunchSmokeTest"
)

FAILED=0
for GATE in "${GATES[@]}"; do
    echo ""
    echo "========================================="
    echo "  GATE: $GATE"
    echo "========================================="
    if java --class-path "$CP" \
            org.applied_geodesy.adjustment.network.chios."$GATE"; then
        echo "  -> PASSED"
    else
        echo "  -> FAILED"
        FAILED=$((FAILED + 1))
    fi
done

echo ""
echo "========================================="
if [ "$FAILED" -eq 0 ]; then
    echo "  ALL ${#GATES[@]} CHIOS GATES PASSED"
else
    echo "  $FAILED GATE(S) FAILED"
    exit 1
fi

echo ""
echo "========================================="
echo "  GUI LAUNCH COMMAND"
echo "========================================="
echo ""
echo "  To launch the full JAG3D GUI with CHIOS support, first build"
echo "  the project into a module JAR (jag3d.jar), then run:"
echo ""
echo "    java \\"
echo "      --enable-native-access=javafx.graphics \\"
echo "      --sun-misc-unsafe-memory-access=allow \\"
echo "      -Xms500m -Xmx1000m \\"
echo "      --class-path 'JAG3D/resources' \\"
echo "      --module-path 'jag3d.jar:JAG3D/lib:${JAVAFX_LIB}' \\"
echo "      --module org.applied_geodesy.jag3d/org.applied_geodesy.jag3d.ui.JAG3D"
echo ""
echo "  Or from the chios project root using the class tree (headless compile):"
echo ""
echo "    java --class-path \"\$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*\" \\"
echo "         org.applied_geodesy.jag3d.ui.JAG3D"
echo ""
echo "  NOTE: A display (DISPLAY env var) and JavaFX native libraries are"
echo "  required for the GUI to open. Use a real desktop session or Xvfb."
echo ""
echo "========================================="
echo "  MANUAL SMOKE-TEST STEPS"
echo "========================================="
echo ""
echo "  VPW300 test dataset: JAG3D/resources/org/applied_geodesy/adjustment/network/chios/vpw300_fixture.csv"
echo "  Dynamic point names use the CHIOS convention: VPW300(module,side,easting)"
echo "  Examples: VPW300(4,N,589)  VPW300(4,N,612)"
echo ""
echo "  Step 1: Launch JAG3D (see GUI launch command above)."
echo "  Step 2: Create or open a JAG3D project containing at least:"
echo "          - Two stable (datum) 2D points named VPW300-A and VPW300-B"
echo "            with the real VPW300 coordinates from vpw300_fixture.csv."
echo "          - Two dynamic 2D points named VPW300(4,N,589) and VPW300(4,N,612)"
echo "            with approximate Easting coordinates 266198 and 266030."
echo "          - Direction and horizontal-distance observations connecting them."
echo "  Step 3: In the menu bar, go to  Analysis > CHIOS preview."
echo "          Expected: an information dialog confirming preview success;"
echo "          the CHIOS result tab shows a table with 2 rows and the header"
echo "          'JAG3D X = Northing, JAG3D Y = Easting'."
echo "  Step 4: Click OK. Then go to  Analysis > CHIOS writeback."
echo "          Expected: a confirmation dialog listing 2 dynamic point(s)."
echo "  Step 5: Confirm writeback. Check the raw-point coordinates:"
echo "          - Dynamic points X (Northing) and Y (Easting) are updated."
echo "          - Stable points VPW300-A and VPW300-B are unchanged."
echo "          - All original direction/distance observations are unchanged."
echo "  Step 6: Close project without saving. Re-open. Run CHIOS writeback"
echo "          WITHOUT running preview first."
echo "          Expected: a warning dialog 'No CHIOS preview result';"
echo "          no raw-network mutation occurs."
echo ""
echo "  TEST DATASET REUSE:"
echo "  The vpw300_fixture.csv provides the canonical minimal dataset."
echo "  Import it into JAG3D as a 2D network, name the stable points"
echo "  VPW300-A / VPW300-B and the dynamic points using the CHIOS"
echo "  parenthesis syntax shown above."
