#!/usr/bin/env bash
# CHIOS Stage 10F - compile all CHIOS gates and run them in order.
#
# Stage 10F adds ChiosProjectConfiguration and
# ChiosProjectConfigurationPersistenceService, replaces the implicit
# defaultVPW300Alignment() production fallback in
# ChiosGuiWorkflowController.runPreviewFromCurrentProject() with an
# explicit ChiosProjectConfiguration field, and adds the gate:
#   ChiosProjectConfigurationWorkflowTest
#
# The script also verifies (via grep) that the production controller no
# longer calls defaultVPW300Alignment() from runPreviewFromCurrentProject().
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
CLASS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/chios-stage10f-classes.XXXXXX")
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
    JAG3D/src/${CHIOS_PKG}/ChiosProjectConfiguration.java \
    JAG3D/src/${CHIOS_PKG}/ChiosProjectConfigurationPersistenceService.java \
    JAG3D/src/${CHIOS_PKG}/ChiosProjectConfigurationWorkflowTest.java \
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
    "ChiosProjectConfigurationWorkflowTest"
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
echo "  CHECKING: no implicit VPW300 fallback in production controller"
echo "========================================="
CONTROLLER_FILE="JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java"

# The exact line that constituted the implicit production fallback must be gone.
# The method definition of defaultVPW300Alignment() is still permitted as a
# fixture/test helper; only the call from runPreviewFromCurrentProject() is banned.
if grep -q "this.preview(rawNetwork, true, defaultVPW300Alignment())" "$CONTROLLER_FILE"; then
    echo ""
    echo "  FAIL: implicit VPW300 fallback still present in runPreviewFromCurrentProject()"
    echo "        Found: this.preview(rawNetwork, true, defaultVPW300Alignment())"
    exit 1
fi
echo "  PASS: no implicit VPW300 fallback call in runPreviewFromCurrentProject()"
echo ""
echo "  Grep evidence (defaultVPW300Alignment occurrences in controller):"
grep -n "defaultVPW300Alignment" "$CONTROLLER_FILE" || true
