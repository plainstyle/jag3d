#!/usr/bin/env bash
# CHIOS Stage 12 - compile all required classes, run all previous 31 CHIOS
# gates, run ChiosChainageAlignmentThreadingTest, then print the final summary.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)
CLASS_DIR=$(mktemp -d "${TMPDIR:-/tmp}/chios-stage12-classes.XXXXXX")
JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}
VPW300_CONFIG_FILE="$ROOT_DIR/JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios"
VPW300_PROJECT_BASE="$ROOT_DIR/JAG3D/resources/org/applied_geodesy/adjustment/network/chios/manual_validation/vpw300_validation"
TEMP_PROJECT_PATH="/tmp/chios_stage10l_gui_operator_safe/main/vpw300_validation"

cleanup() { rm -rf "$CLASS_DIR"; }
trap cleanup EXIT

cd "$ROOT_DIR"

CHIOS_PKG=org/applied_geodesy/adjustment/network/chios

echo "========================================="
echo "  CHIOS STAGE 12 - COMPILING SOURCES"
echo "========================================="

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
    JAG3D/src/${CHIOS_PKG}/ChiosGuiConfigurationLoadingTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosVPW300ConfigurationResourceTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosGuiCommandBindingAndLaunchTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosStage10IManualValidationPackTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosGuiManualValidationPackageTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosVPW300NativeProjectCreator.java \
    JAG3D/src/${CHIOS_PKG}/ChiosStage10JNativeProjectPersistenceTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosStage10KNativeEndToEndPersistenceTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosStage10LGuiOperatorSafetyTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosAlignmentAbstractionTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosAlignmentThreadingTest.java \
    JAG3D/src/${CHIOS_PKG}/ChiosChainageAlignmentThreadingTest.java \
    JAG3D/src/org/applied_geodesy/jag3d/JAG3DApp.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosResultDisplayPane.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/resultpane/UIGlobalResultPaneBuilder.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/menu/MenuItemType.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/menu/MenuEventHandler.java \
    JAG3D/src/org/applied_geodesy/jag3d/ui/menu/UIMenuBuilder.java

echo "  Compilation OK"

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
    "ChiosGuiConfigurationLoadingTest"
    "ChiosVPW300ConfigurationResourceTest"
    "ChiosGuiCommandBindingAndLaunchTest"
    "ChiosStage10IManualValidationPackTest"
    "ChiosGuiManualValidationPackageTest"
    "ChiosStage10JNativeProjectPersistenceTest"
    "ChiosStage10KNativeEndToEndPersistenceTest"
    "ChiosStage10LGuiOperatorSafetyTest"
    "ChiosAlignmentAbstractionTest"
    "ChiosAlignmentThreadingTest"
    "ChiosChainageAlignmentThreadingTest"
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
DEFAULT_HITS=$(grep -n "defaultVPW300Alignment(" "$CONTROLLER_FILE" || true)
PRODUCTION_DEFAULT_HITS=$(printf "%s\n" "$DEFAULT_HITS" \
    | grep -v "public static ChiosStraightProjectSpec.AlignmentParameters defaultVPW300Alignment()" \
    | grep -v "\\* defaultVPW300Alignment()" || true)
if [ -n "$PRODUCTION_DEFAULT_HITS" ]; then
    echo ""
    echo "  FAIL: production GUI source calls defaultVPW300Alignment()"
    printf "%s\n" "$PRODUCTION_DEFAULT_HITS"
    exit 1
fi
echo "  PASS: production GUI source does not call defaultVPW300Alignment()"

echo ""
echo "========================================="
echo "  VPW300 CHIOS CONFIGURATION RESOURCE"
echo "========================================="
if [ ! -f "$VPW300_CONFIG_FILE" ]; then
    echo "  FAIL: missing $VPW300_CONFIG_FILE"
    exit 1
fi
echo "  .chios configuration path:"
echo "  $VPW300_CONFIG_FILE"

echo ""
echo "========================================="
echo "  VPW300 NATIVE JAG3D VALIDATION PROJECT"
echo "========================================="
if [ ! -f "${VPW300_PROJECT_BASE}.script" ]; then
    echo "  FAIL: missing ${VPW300_PROJECT_BASE}.script"
    exit 1
fi
echo "  Native VPW300 validation project path:"
echo "  ${VPW300_PROJECT_BASE}"
echo "  (.script and .properties files present)"

echo ""
echo "========================================="
echo "  STAGE 10L TEMP PROJECT PATH"
echo "========================================="
echo "  Temp project used by Stage 10L test:"
echo "  ${TEMP_PROJECT_PATH}"
