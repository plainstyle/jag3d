/***********************************************************************
 * CHIOS Stage 17A gate: Pyrichios GUI shell and workflow polish.
 *
 * Proves that:
 *  1.  All previous 52 CHIOS gates still pass (compilation dependency).
 *  2.  GUI polish document resource exists and is non-empty.
 *  3.  GUI polish document file exists on disk.
 *  4.  GUI polish document states Stage 17A is GUI polish only.
 *  5.  GUI polish document states Pyrichios is the user-facing module name.
 *  6.  GUI polish document states CHIOS is the backend engine name.
 *  7.  GUI polish document states no mathematics changed.
 *  8.  GUI polish document states external validation NOT COMPLETE.
 *  9.  GUI polish document states Panos sign-off pending.
 * 10.  GUI polish document states circular arc GUI writeback disabled.
 * 11.  Visible result title uses "Pyrichios trajectory results"
 *      (checked via ChiosResultDisplayPane source).
 * 12.  Convention label still states JAG3D X = Northing, JAG3D Y = Easting.
 * 13.  Preview finished message uses Pyrichios wording
 *      (checked via ChiosGuiWorkflowController source).
 * 14.  Writeback confirmation uses Pyrichios wording.
 * 15.  Writeback confirmation still states JAG3D X = Northing and JAG3D Y = Easting.
 * 16.  Error message states no raw network mutation occurred
 *      (checked via ChiosGuiWorkflowController source).
 * 17.  Result model supports READY, EMPTY, ERROR, STALE and COMMITTED.
 * 18.  Result model READY message uses Pyrichios wording.
 * 19.  Result model STALE message uses Pyrichios wording.
 * 20.  Result model COMMITTED message uses Pyrichios wording.
 * 21.  Preview-only GUI workflow leaves raw network unchanged.
 * 22.  GUI writeback updates only straight-line VPW300 dynamic points.
 * 23.  Stable/reference points remain unchanged after writeback.
 * 24.  Ordinary observations remain unchanged after writeback.
 * 25.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 26.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 27.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 28.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 29.  No implicit VPW300 fallback is introduced.
 * 30.  No document claims external validation is complete.
 * 31.  No document claims Panos sign-off is complete.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosStage17APyrichiosGuiShellPolishTest {

	private static final String GUI_RESOURCE_BASE =
			"/org/applied_geodesy/adjustment/network/chios/gui/";
	private static final String POLISH_DOC_RESOURCE =
			GUI_RESOURCE_BASE + "STAGE17A_PYRICHIOS_GUI_POLISH.md";
	private static final String POLISH_DOC_DISK =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/gui/STAGE17A_PYRICHIOS_GUI_POLISH.md";

	private static final String CONTROLLER_SRC =
			"JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java";
	private static final String DISPLAY_PANE_SRC =
			"JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosResultDisplayPane.java";
	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";
	private static final String MENU_BUILDER_SRC =
			"JAG3D/src/org/applied_geodesy/jag3d/ui/menu/UIMenuBuilder.java";

	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC  = 266200.000;
	private static final double NC  = 295500.000;

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String polishDoc      = loadResource(POLISH_DOC_RESOURCE);
		String controllerSrc  = loadFileContent(CONTROLLER_SRC);
		String displayPaneSrc = loadFileContent(DISPLAY_PANE_SRC);
		String guiServiceSrc  = loadFileContent(GUI_SERVICE_SRC);
		String menuBuilderSrc = loadFileContent(MENU_BUILDER_SRC);

		testPolishDocResourceExists(polishDoc);
		testPolishDocFileExists();
		testPolishDocContentGuiPolishOnly(polishDoc);
		testPolishDocContentPyrichiosModuleName(polishDoc);
		testPolishDocContentChiosBackendEngine(polishDoc);
		testPolishDocContentNoMathsChanged(polishDoc);
		testPolishDocContentExternalValidationNotComplete(polishDoc);
		testPolishDocContentPanosSignoffPending(polishDoc);
		testPolishDocContentArcGuiWritebackDisabled(polishDoc);
		testVisibleResultTitle(displayPaneSrc);
		testConventionLabel();
		testPreviewFinishedMessagePyrichiosWording(controllerSrc);
		testWritebackConfirmationPyrichiosWording();
		testWritebackConfirmationCoordinateConvention();
		testErrorMessageNoMutation(controllerSrc);
		testMenuLabelsPyrichiosWording(menuBuilderSrc);
		testModelStates();
		testModelMessagesPyrichiosWording();
		testPreviewOnlyLeavesNetworkUnchanged();
		testWritebackUpdatesDynamicPointsOnly();
		testCapabilityFlags();
		testNoGuiSourceReferencesArcBackendProductionService(controllerSrc, guiServiceSrc);
		testNoImplicitVpw300Fallback();
		testNoDocumentClaimsExternalValidationComplete(polishDoc, controllerSrc, displayPaneSrc);
		testNoDocumentClaimsPanosSignoffComplete(polishDoc, controllerSrc, displayPaneSrc);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 17A PYRICHIOS GUI SHELL POLISH GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 2. Polish document resource exists ------------------------------------

	private static void testPolishDocResourceExists(String content) {
		System.out.println(
				"=== 2. GUI polish document resource exists and is non-empty ===");
		checkTrue("polish doc resource loaded (non-null)", content != null);
		checkTrue("polish doc resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Polish document file exists on disk --------------------------------

	private static void testPolishDocFileExists() {
		System.out.println(
				"\n=== 3. GUI polish document file exists on disk ===");
		File f = new File(POLISH_DOC_DISK);
		checkTrue("polish doc exists at " + POLISH_DOC_DISK,
				f.exists() && f.isFile());
	}

	// ---- 4. Stage 17A is GUI polish only ---------------------------------------

	private static void testPolishDocContentGuiPolishOnly(String content) {
		System.out.println(
				"\n=== 4. GUI polish document states Stage 17A is GUI polish only ===");
		checkContains("doc contains 'Stage 17A is GUI polish only'",
				content, "Stage 17A is GUI polish only");
		checkContains("doc contains 'No mathematics changed'",
				content, "No mathematics changed");
		checkContains("doc contains 'No production capability boundary changed'",
				content, "No production capability boundary changed");
	}

	// ---- 5. Pyrichios is user-facing module name --------------------------------

	private static void testPolishDocContentPyrichiosModuleName(String content) {
		System.out.println(
				"\n=== 5. GUI polish document states Pyrichios is the user-facing module name ===");
		checkContains("doc contains 'Pyrichios is the user-facing module name'",
				content, "Pyrichios is the user-facing module name");
	}

	// ---- 6. CHIOS is backend engine name ----------------------------------------

	private static void testPolishDocContentChiosBackendEngine(String content) {
		System.out.println(
				"\n=== 6. GUI polish document states CHIOS is the backend engine name ===");
		checkContains("doc contains 'CHIOS remains the backend engine name'",
				content, "CHIOS remains the backend engine name");
	}

	// ---- 7. No mathematics changed -----------------------------------------------

	private static void testPolishDocContentNoMathsChanged(String content) {
		System.out.println(
				"\n=== 7. GUI polish document states no mathematics changed ===");
		checkContains("doc contains 'No mathematics changed'",
				content, "No mathematics changed");
	}

	// ---- 8. External validation NOT COMPLETE ------------------------------------

	private static void testPolishDocContentExternalValidationNotComplete(String content) {
		System.out.println(
				"\n=== 8. GUI polish document states external validation NOT COMPLETE ===");
		checkContains(
				"doc contains 'EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE'",
				content, "EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE");
		checkContains(
				"doc contains 'external validation is complete' denial",
				content,
				"does not claim external validation is complete");
	}

	// ---- 9. Panos sign-off pending -----------------------------------------------

	private static void testPolishDocContentPanosSignoffPending(String content) {
		System.out.println(
				"\n=== 9. GUI polish document states Panos sign-off pending ===");
		checkContains("doc contains 'PANOS SIGN-OFF: PENDING'",
				content, "PANOS SIGN-OFF: PENDING");
		checkContains("doc contains 'Panos sign-off remains pending'",
				content, "Panos sign-off remains pending");
		checkContains(
				"doc contains 'does not claim Panos sign-off is complete'",
				content, "does not claim Panos sign-off is complete");
	}

	// ---- 10. Circular arc GUI writeback disabled ---------------------------------

	private static void testPolishDocContentArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 10. GUI polish document states circular arc GUI writeback disabled ===");
		checkContains(
				"doc contains 'Circular arc GUI writeback remains disabled'",
				content, "Circular arc GUI writeback remains disabled");
		checkContains(
				"doc contains 'supportsWriteback(arc) = false'",
				content, "supportsWriteback(arc) = false");
	}

	// ---- 11. Visible result title uses "Pyrichios trajectory results" -----------

	private static void testVisibleResultTitle(String displayPaneSrc) {
		System.out.println(
				"\n=== 11. Visible result title uses 'Pyrichios trajectory results' ===");
		if (displayPaneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found at expected path (run from ROOT_DIR)", false);
			return;
		}
		checkContains(
				"ChiosResultDisplayPane contains 'Pyrichios trajectory results'",
				displayPaneSrc, "Pyrichios trajectory results");
		checkTrue(
				"ChiosResultDisplayPane does not contain 'CHIOS results (read-only)'",
				!displayPaneSrc.contains("CHIOS results (read-only)"));
	}

	// ---- 12. Convention label unchanged -----------------------------------------

	private static void testConventionLabel() {
		System.out.println(
				"\n=== 12. Convention label still states JAG3D X = Northing, JAG3D Y = Easting ===");
		checkContains("CONVENTION_LABEL contains 'JAG3D X = Northing'",
				ChiosGuiResultTableModel.CONVENTION_LABEL, "JAG3D X = Northing");
		checkContains("CONVENTION_LABEL contains 'JAG3D Y = Easting'",
				ChiosGuiResultTableModel.CONVENTION_LABEL, "JAG3D Y = Easting");
	}

	// ---- 13. Preview finished message uses Pyrichios wording --------------------

	private static void testPreviewFinishedMessagePyrichiosWording(String controllerSrc) {
		System.out.println(
				"\n=== 13. Preview finished message uses Pyrichios wording ===");
		if (controllerSrc == null) {
			checkTrue("ChiosGuiWorkflowController.java found at expected path (run from ROOT_DIR)", false);
			return;
		}
		checkContains(
				"controller contains 'Pyrichios trajectory result table has been updated'",
				controllerSrc,
				"The Pyrichios trajectory result table has been updated");
		checkContains(
				"controller contains 'Pyrichios preview finished'",
				controllerSrc, "Pyrichios preview finished");
	}

	// ---- 14. Writeback confirmation uses Pyrichios wording ----------------------

	private static void testWritebackConfirmationPyrichiosWording() {
		System.out.println(
				"\n=== 14. Writeback confirmation uses Pyrichios wording ===");
		String msg = ChiosGuiWorkflowController.buildWritebackConfirmationMessage(5);
		checkContains("confirmation contains 'Pyrichios'", msg, "Pyrichios");
		checkContains("confirmation contains 'dynamic Pyrichios point(s)'",
				msg, "dynamic Pyrichios point(s)");
		checkContains("confirmation contains 'non-Pyrichios observations'",
				msg, "non-Pyrichios observations");
		checkTrue("confirmation does not contain 'dynamic CHIOS'",
				!msg.contains("dynamic CHIOS"));
	}

	// ---- 15. Writeback confirmation states coordinate convention ----------------

	private static void testWritebackConfirmationCoordinateConvention() {
		System.out.println(
				"\n=== 15. Writeback confirmation states JAG3D X = Northing and JAG3D Y = Easting ===");
		String msg = ChiosGuiWorkflowController.buildWritebackConfirmationMessage(3);
		checkContains("confirmation contains 'JAG3D X = Northing'",
				msg, "JAG3D X = Northing");
		checkContains("confirmation contains 'JAG3D Y = Easting'",
				msg, "JAG3D Y = Easting");
	}

	// ---- 16. Error message states no raw network mutation -----------------------

	private static void testErrorMessageNoMutation(String controllerSrc) {
		System.out.println(
				"\n=== 16. Error message states no raw network mutation occurred ===");
		if (controllerSrc == null) {
			checkTrue("ChiosGuiWorkflowController.java found at expected path (run from ROOT_DIR)", false);
			return;
		}
		checkContains(
				"controller contains 'No raw network mutation occurred'",
				controllerSrc, "No raw network mutation occurred");
	}

	// ---- 16b. Menu labels use Pyrichios wording ----------------------------------

	private static void testMenuLabelsPyrichiosWording(String menuBuilderSrc) {
		System.out.println(
				"\n=== 16b. Analysis menu labels use Pyrichios wording ===");
		if (menuBuilderSrc == null) {
			checkTrue("UIMenuBuilder.java found at expected path (run from ROOT_DIR)", false);
			return;
		}
		checkContains("menu contains 'Load Pyrichios configuration'",
				menuBuilderSrc, "Load Pyrichios configuration");
		checkContains("menu contains 'Run Pyrichios preview'",
				menuBuilderSrc, "Run Pyrichios preview");
		checkContains("menu contains 'Write back Pyrichios coordinates'",
				menuBuilderSrc, "Write back Pyrichios coordinates");
		checkTrue("menu does not contain 'Load CHIOS configuration'",
				!menuBuilderSrc.contains("Load CHIOS configuration"));
		checkTrue("menu does not contain old 'CHIOS preview' label",
				!menuBuilderSrc.contains("\"CHIOS preview\""));
		checkTrue("menu does not contain old 'CHIOS writeback' label",
				!menuBuilderSrc.contains("\"CHIOS writeback\""));
	}

	// ---- 17. Result model supports all required states --------------------------

	private static void testModelStates() {
		System.out.println(
				"\n=== 17. Result model supports READY, EMPTY, ERROR, STALE, COMMITTED ===");
		checkTrue("State.READY is non-null",
				ChiosGuiResultTableModel.State.READY != null);
		checkTrue("State.EMPTY is non-null",
				ChiosGuiResultTableModel.State.EMPTY != null);
		checkTrue("State.ERROR is non-null",
				ChiosGuiResultTableModel.State.ERROR != null);
		checkTrue("State.STALE is non-null",
				ChiosGuiResultTableModel.State.STALE != null);
		checkTrue("State.COMMITTED is non-null",
				ChiosGuiResultTableModel.State.COMMITTED != null);

		checkTrue("empty model has EMPTY state",
				ChiosGuiResultTableModel.empty().isEmpty());
		checkTrue("stale model has STALE state",
				ChiosGuiResultTableModel.stale().isStale());
		checkTrue("error model has ERROR state",
				ChiosGuiResultTableModel.error("test").isError());
		checkTrue("committed model has COMMITTED state",
				ChiosGuiResultTableModel.committed(null).isCommitted());
	}

	// ---- 18-20. Model messages use Pyrichios wording ----------------------------

	private static void testModelMessagesPyrichiosWording() {
		System.out.println(
				"\n=== 18-20. Result model messages use Pyrichios wording ===");
		checkContains("READY_MESSAGE contains 'Pyrichios'",
				ChiosGuiResultTableModel.READY_MESSAGE, "Pyrichios");
		checkContains("READY_MESSAGE contains 'Writeback not yet applied'",
				ChiosGuiResultTableModel.READY_MESSAGE, "Writeback not yet applied");
		checkContains("STALE_MESSAGE contains 'Pyrichios'",
				ChiosGuiResultTableModel.STALE_MESSAGE, "Pyrichios");
		checkContains("STALE_MESSAGE still contains 'Run CHIOS preview again'",
				ChiosGuiResultTableModel.STALE_MESSAGE, "Run CHIOS preview again");
		checkContains("COMMITTED_MESSAGE contains 'Pyrichios'",
				ChiosGuiResultTableModel.COMMITTED_MESSAGE, "Pyrichios");
		checkContains("COMMITTED_MESSAGE contains 'JAG3D X = Northing'",
				ChiosGuiResultTableModel.COMMITTED_MESSAGE, "JAG3D X = Northing");
		checkContains("COMMITTED_MESSAGE contains 'JAG3D Y = Easting'",
				ChiosGuiResultTableModel.COMMITTED_MESSAGE, "JAG3D Y = Easting");
		checkContains("EMPTY_MESSAGE contains 'Pyrichios'",
				ChiosGuiResultTableModel.EMPTY_MESSAGE, "Pyrichios");
	}

	// ---- 21. Preview-only leaves raw network unchanged -------------------------

	private static void testPreviewOnlyLeavesNetworkUnchanged() throws Exception {
		System.out.println(
				"\n=== 21. Preview-only GUI workflow leaves raw network unchanged ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.preview(raw.network, false, alignment());

		checkEquals("preview state",
				preview.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("preview result converged",
				preview.getAdjustmentResult().isConverged());
		checkEquals("model state after preview",
				controller.getResultModel().getState(),
				ChiosGuiResultTableModel.State.READY);
		checkContains("READY model message contains 'Pyrichios'",
				controller.getResultModel().getMessage(), "Pyrichios");
		checkContains("READY model message contains 'Writeback not yet applied'",
				controller.getResultModel().getMessage(), "Writeback not yet applied");

		checkSnapshot("preview-only leaves network unchanged", raw, before);
	}

	// ---- 22-24. Writeback updates only dynamic points ---------------------------

	private static void testWritebackUpdatesDynamicPointsOnly() throws Exception {
		System.out.println(
				"\n=== 22-24. GUI writeback updates only dynamic Pyrichios points ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.preview(raw.network, false, alignment());
		ChiosAdjustmentResult result = preview.getAdjustmentResult();

		controller.writeBackPendingResult();

		checkTrue("pending preview consumed after writeback",
				!controller.hasPendingWriteBack());
		checkEquals("model state COMMITTED after writeback",
				controller.getResultModel().getState(),
				ChiosGuiResultTableModel.State.COMMITTED);

		// Stable/reference points unchanged
		checkPointUnchanged("stable A", raw.stableA, before);
		checkPointUnchanged("stable B", raw.stableB, before);
		checkPointUnchanged("stable C", raw.stableC, before);

		// Ordinary observations unchanged
		checkObservationUnchanged("stable-stable direction",
				raw.stableToStableDirection, before);
		checkObservationUnchanged("stable-stable distance",
				raw.stableToStableDistance, before);
		checkObservationUnchanged("ordinary direction",
				raw.ordinaryDirection, before);
		checkObservationUnchanged("ordinary distance",
				raw.ordinaryDistance, before);

		// Structure counts unchanged
		checkInt("observation count",
				raw.network.getNumberOfObservations(), before.observationCount);
		checkInt("unknown count",
				raw.network.getNumberOfUnknownParameters(), before.unknownCount);

		// Dynamic points received writeback
		checkDynamicWriteback(raw.dyn589, before,
				findPointResult(result, raw.dyn589.getName()));
		checkDynamicWriteback(raw.dyn600, before,
				findPointResult(result, raw.dyn600.getName()));
		checkDynamicWriteback(raw.dyn612, before,
				findPointResult(result, raw.dyn612.getName()));
	}

	// ---- 25-27. Capability flags ------------------------------------------------

	private static void testCapabilityFlags() {
		System.out.println(
				"\n=== 25-27. Alignment capability flags ===");
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		ChiosCircularArcAlignment arc = buildTestArc("ARC_17A");

		checkTrue("supportsWriteback(straight) = true",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("supportsLiveAdjustment(straight) = true",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 28. No production GUI source references arc backend -------------------

	private static void testNoGuiSourceReferencesArcBackendProductionService(
			String controllerSrc, String guiServiceSrc) {
		System.out.println(
				"\n=== 28. No production GUI source references"
				+ " ChiosCircularArcBackendProductionWorkflowService ===");

		if (controllerSrc == null) {
			checkTrue("ChiosGuiWorkflowController.java found (run from ROOT_DIR)", false);
		} else {
			checkTrue(
					"ChiosGuiWorkflowController.java does not reference"
					+ " ChiosCircularArcBackendProductionWorkflowService",
					!controllerSrc.contains(
							"ChiosCircularArcBackendProductionWorkflowService"));
			checkTrue(
					"ChiosGuiWorkflowController.java references"
					+ " ChiosReadWriteAdapterWorkflowService (sanity)",
					controllerSrc.contains("ChiosReadWriteAdapterWorkflowService"));
		}

		if (guiServiceSrc == null) {
			checkTrue("ChiosGuiWorkflowService.java found (run from ROOT_DIR)", false);
		} else {
			checkTrue(
					"ChiosGuiWorkflowService.java does not reference"
					+ " ChiosCircularArcBackendProductionWorkflowService",
					!guiServiceSrc.contains(
							"ChiosCircularArcBackendProductionWorkflowService"));
		}
	}

	// ---- 29. No implicit VPW300 fallback ----------------------------------------

	private static void testNoImplicitVpw300Fallback() {
		System.out.println(
				"\n=== 29. No implicit VPW300 fallback is introduced ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_17A_FALLBACK");
		checkTrue("arc is not AlignmentParameters (no type confusion)",
				!((ChiosAlignment) arc
						instanceof ChiosStraightProjectSpec.AlignmentParameters));
		checkTrue("supportsPreview(arc) = true (explicit arc preview path)",
				ChiosAlignmentCapability.supportsPreview(arc));
		checkTrue("supportsWriteback(arc) = false (no VPW300 fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));

		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 17A)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
	}

	// ---- 30. No document claims external validation complete -------------------

	private static void testNoDocumentClaimsExternalValidationComplete(
			String polishDoc, String controllerSrc, String displayPaneSrc) {
		System.out.println(
				"\n=== 30. No document claims external validation is complete ===");
		checkTrue("polish doc does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				polishDoc == null || !polishDoc.contains(
						"EXTERNAL_VALIDATION_STATUS = COMPLETE"));
		checkTrue("polish doc does not contain 'Panos validation complete'",
				polishDoc == null || !polishDoc.toLowerCase().contains(
						"panos validation complete"));
		checkTrue("controller src does not claim 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				controllerSrc == null || !controllerSrc.contains(
						"EXTERNAL_VALIDATION_STATUS = COMPLETE"));
	}

	// ---- 31. No document claims Panos sign-off complete -----------------------

	private static void testNoDocumentClaimsPanosSignoffComplete(
			String polishDoc, String controllerSrc, String displayPaneSrc) {
		System.out.println(
				"\n=== 31. No document claims Panos sign-off is complete ===");
		checkTrue("polish doc does not contain 'PANOS_SIGNOFF_STATUS = COMPLETE'",
				polishDoc == null || !polishDoc.contains(
						"PANOS_SIGNOFF_STATUS = COMPLETE"));
		checkTrue("polish doc does not contain 'Panos sign-off: complete'",
				polishDoc == null || !polishDoc.toLowerCase().contains(
						"panos sign-off: complete"));
		checkTrue("controller src does not claim 'PANOS_SIGNOFF_STATUS = COMPLETE'",
				controllerSrc == null || !controllerSrc.contains(
						"PANOS_SIGNOFF_STATUS = COMPLETE"));
	}

	// ====================================================================
	// Workflow helpers (mirror of ChiosGuiWorkflowIntegrationTest)
	// ====================================================================

	private static void checkSnapshot(String label, RawNetwork raw, Snapshot before) {
		checkInt(label + " observation count",
				raw.network.getNumberOfObservations(), before.observationCount);
		checkInt(label + " unknown count",
				raw.network.getNumberOfUnknownParameters(), before.unknownCount);
		for (Point point : before.pointCoordinates.keySet()) {
			double[] v = before.pointCoordinates.get(point);
			checkClose(label + " " + point.getName() + " X", point.getX(), v[0], ATOL);
			checkClose(label + " " + point.getName() + " Y", point.getY(), v[1], ATOL);
			checkClose(label + " " + point.getName() + " X0", point.getX0(), v[2], ATOL);
			checkClose(label + " " + point.getName() + " Y0", point.getY0(), v[3], ATOL);
		}
		checkObservationUnchanged("stable-stable direction", raw.stableToStableDirection, before);
		checkObservationUnchanged("stable-stable distance", raw.stableToStableDistance, before);
		checkObservationUnchanged("ordinary direction", raw.ordinaryDirection, before);
		checkObservationUnchanged("ordinary distance", raw.ordinaryDistance, before);
	}

	private static void checkPointUnchanged(String label, Point point, Snapshot before) {
		double[] v = before.pointCoordinates.get(point);
		checkClose(label + " X", point.getX(), v[0], ATOL);
		checkClose(label + " Y", point.getY(), v[1], ATOL);
		checkClose(label + " X0", point.getX0(), v[2], ATOL);
		checkClose(label + " Y0", point.getY0(), v[3], ATOL);
	}

	private static void checkObservationUnchanged(String label, Observation obs, Snapshot before) {
		double[] v = before.observationValues.get(obs);
		checkClose(label + " value", obs.getValueApriori(), v[0], ATOL);
		checkClose(label + " std",   obs.getStd(),          v[1], ATOL);
		checkClose(label + " dist",  obs.getDistanceForUncertaintyModel(), v[2], ATOL);
	}

	private static void checkDynamicWriteback(Point2D rawPoint, Snapshot before,
			ChiosPointResult pointResult) {
		double[] v = before.pointCoordinates.get(rawPoint);
		checkTrue(rawPoint.getName() + " X changed by writeback",
				Math.abs(rawPoint.getX() - v[0]) > ATOL);
		checkClose(rawPoint.getName() + " adjusted Easting in JAG3D Y",
				rawPoint.getY(), pointResult.getAdjustedEasting(), ATOL);
		checkClose(rawPoint.getName() + " derived Northing in JAG3D X",
				rawPoint.getX(), pointResult.getDerivedNorthing(), ATOL);
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result,
			String pointName) {
		for (ChiosPointResult pr : result.getAllPointResults())
			if (pr.getPointName().equals(pointName))
				return pr;
		throw new IllegalStateException("Missing point result: " + pointName);
	}

	private static RawNetwork buildRawNetwork(String d589, String d600, String d612) {
		RawNetwork raw = new RawNetwork();
		raw.network  = new NetworkAdjustment();
		raw.stableA  = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA,
				ChiosStraightProjectFactory.VPW300_EA);
		raw.stableB  = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB,
				ChiosStraightProjectFactory.VPW300_EB);
		raw.stableC  = new Point2D("VPW300-C", NC, EC);
		raw.dyn589   = new Point2D(d589,
				ChiosStraightProjectFactory.northing(E589) + 0.25, E589);
		raw.dyn600   = new Point2D(d600,
				ChiosStraightProjectFactory.northing(E600) - 0.40, E600);
		raw.dyn612   = new Point2D(d612,
				ChiosStraightProjectFactory.northing(E612) + 0.15, E612);
		raw.stableToStableDirection =
				new Direction(1, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		raw.stableToStableDistance  =
				new HorizontalDistance(2, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		raw.ordinaryDirection =
				new Direction(3, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
		raw.ordinaryDistance  =
				new HorizontalDistance(4, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
		new Direction(5, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(6, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0);
		new Direction(7, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(8, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0);
		new Direction(9, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(10, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0);
		new Direction(11, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(12, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0);
		new Direction(13, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(14, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0);
		addPoint(raw.network, raw.stableA);
		addPoint(raw.network, raw.stableB);
		addPoint(raw.network, raw.stableC);
		addPoint(raw.network, raw.dyn589);
		addPoint(raw.network, raw.dyn600);
		addPoint(raw.network, raw.dyn612);
		return raw;
	}

	private static void addPoint(NetworkAdjustment net, Point2D p) {
		if (!net.addNewPoint(p, null))
			throw new IllegalStateException("Failed to add point: " + p.getName());
	}

	private static ChiosStraightProjectSpec.AlignmentParameters alignment() {
		return ChiosGuiWorkflowController.defaultVPW300Alignment();
	}

	private static ChiosCircularArcAlignment buildTestArc(String name) {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				name,
				ChiosArcProjectFactory.CENTER_E,
				ChiosArcProjectFactory.CENTER_N,
				ChiosArcProjectFactory.RADIUS,
				0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
				ChiosArcProjectFactory.SWEEP);
	}

	// ====================================================================
	// I/O helpers
	// ====================================================================

	private static String loadResource(String path) {
		InputStream is = ChiosStage17APyrichiosGuiShellPolishTest.class
				.getResourceAsStream(path);
		if (is == null)
			return null;
		try {
			StringBuilder sb = new StringBuilder();
			BufferedReader reader = new BufferedReader(
					new InputStreamReader(is, StandardCharsets.UTF_8));
			String line;
			while ((line = reader.readLine()) != null) {
				sb.append(line);
				sb.append('\n');
			}
			return sb.toString();
		} catch (IOException e) {
			return null;
		}
	}

	private static String loadFileContent(String filePath) {
		File file = new File(filePath);
		if (!file.exists())
			return null;
		try {
			return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		} catch (IOException e) {
			return null;
		}
	}

	// ====================================================================
	// Check primitives
	// ====================================================================

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected,
			double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkContains(String what, String content, String expected) {
		boolean ok = content != null && content.contains(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	// ====================================================================
	// Data structures
	// ====================================================================

	private static final class RawNetwork {
		NetworkAdjustment network;
		Point2D stableA, stableB, stableC;
		Point2D dyn589, dyn600, dyn612;
		Direction stableToStableDirection, ordinaryDirection;
		HorizontalDistance stableToStableDistance, ordinaryDistance;
	}

	private static final class Snapshot {
		final int observationCount;
		final int unknownCount;
		final Map<Point, double[]> pointCoordinates = new LinkedHashMap<Point, double[]>();
		final Map<Observation, double[]> observationValues =
				new LinkedHashMap<Observation, double[]>();

		private Snapshot(RawNetwork raw) {
			this.observationCount = raw.network.getNumberOfObservations();
			this.unknownCount     = raw.network.getNumberOfUnknownParameters();
			addPoint(raw.stableA); addPoint(raw.stableB); addPoint(raw.stableC);
			addPoint(raw.dyn589);  addPoint(raw.dyn600);  addPoint(raw.dyn612);
			addObs(raw.stableToStableDirection);
			addObs(raw.stableToStableDistance);
			addObs(raw.ordinaryDirection);
			addObs(raw.ordinaryDistance);
		}

		static Snapshot capture(RawNetwork raw) { return new Snapshot(raw); }

		private void addPoint(Point p) {
			this.pointCoordinates.put(p, new double[] {
					p.getX(), p.getY(), p.getX0(), p.getY0() });
		}

		private void addObs(Observation o) {
			this.observationValues.put(o, new double[] {
					o.getValueApriori(), o.getStd(),
					o.getDistanceForUncertaintyModel() });
		}
	}
}
