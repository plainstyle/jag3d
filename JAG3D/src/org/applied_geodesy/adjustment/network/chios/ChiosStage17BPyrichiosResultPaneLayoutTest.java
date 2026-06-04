/***********************************************************************
 * CHIOS Stage 17B gate: Pyrichios result pane layout polish.
 *
 * GUI layout polish only. No mathematics changed, no production capability
 * boundary changed. Proves that:
 *
 *  1.  All previous 53 CHIOS gates still pass (compilation dependency; the
 *      Stage 17B run script runs the Stage 17A chain first).
 *  2.  Stage 17B layout document exists (resource + on disk) and is non-empty.
 *  3.  Document states Stage 17B is GUI layout polish only.
 *  4.  Document states no mathematics changed.
 *  5.  Document states no production capability boundary changed.
 *  6.  Document states the Pyrichios result pane was cleaned to avoid overlap.
 *  7.  Document states circular arc GUI writeback remains disabled.
 *  8.  Document states Panos sign-off remains pending.
 *  9.  Document states external Excel/manual validation remains NOT COMPLETE.
 * 10.  Result pane title is "Pyrichios trajectory results".
 * 11.  Result pane header contains the coordinate convention.
 * 12.  Result pane has a distinct header container above the table.
 * 13.  Result pane table starts below the header (top margin).
 * 14.  Result pane paints an opaque background (no bleed-through).
 * 15.  Result pane status message uses Pyrichios wording.
 * 16.  READY status message includes "Writeback not yet applied".
 * 17.  STALE banner says "Run Pyrichios preview again before writeback".
 * 18.  COMMITTED message uses "Pyrichios writeback committed".
 * 19.  Table column names use Group, Original E/N, Adjusted E/N, ΔE and ΔN.
 * 20.  "Shared alignment parameter" column remains visible / documented.
 * 21.  Result model still supports READY, EMPTY, ERROR, STALE and COMMITTED.
 * 22.  Preview-only GUI workflow leaves raw network unchanged.
 * 23.  GUI writeback updates only straight-line VPW300 dynamic points.
 * 24.  Stable/reference points remain unchanged after writeback.
 * 25.  Ordinary observations remain unchanged after writeback.
 * 26.  supportsWriteback(straight) = true.
 * 27.  supportsWriteback(arc) = false.
 * 28.  supportsLiveAdjustment(arc) = false.
 * 29.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 30.  No implicit VPW300 fallback is introduced.
 * 31.  No document claims external validation is complete.
 * 32.  No document claims Panos sign-off is complete.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosStage17BPyrichiosResultPaneLayoutTest {

	private static final String GUI_RESOURCE_BASE =
			"/org/applied_geodesy/adjustment/network/chios/gui/";
	private static final String LAYOUT_DOC_RESOURCE =
			GUI_RESOURCE_BASE + "STAGE17B_PYRICHIOS_RESULT_PANE_LAYOUT.md";
	private static final String LAYOUT_DOC_DISK =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/gui/STAGE17B_PYRICHIOS_RESULT_PANE_LAYOUT.md";

	private static final String DISPLAY_PANE_SRC =
			"JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosResultDisplayPane.java";
	private static final String CONTROLLER_SRC =
			"JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java";
	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";
	private static final String PANE_BUILDER_SRC =
			"JAG3D/src/org/applied_geodesy/jag3d/ui/resultpane/UIGlobalResultPaneBuilder.java";

	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC  = 266200.000;
	private static final double NC  = 295500.000;

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String layoutDoc     = loadResource(LAYOUT_DOC_RESOURCE);
		String paneSrc       = loadFileContent(DISPLAY_PANE_SRC);
		String controllerSrc = loadFileContent(CONTROLLER_SRC);
		String guiServiceSrc = loadFileContent(GUI_SERVICE_SRC);
		String builderSrc    = loadFileContent(PANE_BUILDER_SRC);

		testLayoutDocExists(layoutDoc);
		testLayoutDocFileExists();
		testLayoutDocGuiPolishOnly(layoutDoc);
		testLayoutDocNoMathsChanged(layoutDoc);
		testLayoutDocNoCapabilityBoundaryChanged(layoutDoc);
		testLayoutDocPaneCleanedToAvoidOverlap(layoutDoc);
		testLayoutDocArcGuiWritebackDisabled(layoutDoc);
		testLayoutDocPanosSignoffPending(layoutDoc);
		testLayoutDocExternalValidationNotComplete(layoutDoc);
		testResultPaneTitle(paneSrc);
		testResultPaneHeaderHasConvention(paneSrc);
		testDistinctHeaderContainerAboveTable(paneSrc);
		testTableStartsBelowHeader(paneSrc);
		testOpaqueBackground(paneSrc, builderSrc);
		testStatusMessagePyrichiosWording(paneSrc);
		testReadyMessageWritebackNotYetApplied();
		testStaleBannerWording(paneSrc);
		testCommittedMessageWording();
		testTableColumnNames(paneSrc);
		testSharedAlignmentParameterVisible(paneSrc, layoutDoc);
		testModelStates();
		testPreviewOnlyLeavesNetworkUnchanged();
		testWritebackUpdatesDynamicPointsOnly();
		testCapabilityFlags();
		testNoGuiSourceReferencesArcBackendProductionService(controllerSrc, guiServiceSrc);
		testNoImplicitVpw300Fallback();
		testNoDocumentClaimsExternalValidationComplete(layoutDoc);
		testNoDocumentClaimsPanosSignoffComplete(layoutDoc);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 17B PYRICHIOS RESULT PANE LAYOUT GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 2. Layout document exists ---------------------------------------------

	private static void testLayoutDocExists(String content) {
		System.out.println("=== 2. Stage 17B layout document resource exists and is non-empty ===");
		checkTrue("layout doc resource loaded (non-null)", content != null);
		checkTrue("layout doc resource is non-empty",
				content != null && content.length() > 100);
	}

	private static void testLayoutDocFileExists() {
		System.out.println("\n=== 2b. Stage 17B layout document file exists on disk ===");
		File f = new File(LAYOUT_DOC_DISK);
		checkTrue("layout doc exists at " + LAYOUT_DOC_DISK, f.exists() && f.isFile());
	}

	// ---- 3. GUI layout polish only ----------------------------------------------

	private static void testLayoutDocGuiPolishOnly(String content) {
		System.out.println("\n=== 3. Document states Stage 17B is GUI layout polish only ===");
		checkContains("doc contains 'Stage 17B is GUI layout polish only'",
				content, "Stage 17B is GUI layout polish only");
	}

	// ---- 4. No mathematics changed ----------------------------------------------

	private static void testLayoutDocNoMathsChanged(String content) {
		System.out.println("\n=== 4. Document states no mathematics changed ===");
		checkContains("doc contains 'No mathematics changed'",
				content, "No mathematics changed");
	}

	// ---- 5. No production capability boundary changed ---------------------------

	private static void testLayoutDocNoCapabilityBoundaryChanged(String content) {
		System.out.println("\n=== 5. Document states no production capability boundary changed ===");
		checkContains("doc contains 'No production capability boundary changed'",
				content, "No production capability boundary changed");
	}

	// ---- 6. Pane cleaned to avoid overlap ---------------------------------------

	private static void testLayoutDocPaneCleanedToAvoidOverlap(String content) {
		System.out.println("\n=== 6. Document states Pyrichios result pane was cleaned to avoid overlap ===");
		checkContains("doc contains 'cleaned to avoid overlap'",
				content, "cleaned to avoid overlap");
	}

	// ---- 7. Circular arc GUI writeback disabled ---------------------------------

	private static void testLayoutDocArcGuiWritebackDisabled(String content) {
		System.out.println("\n=== 7. Document states circular arc GUI writeback remains disabled ===");
		checkContains("doc contains 'Circular arc GUI writeback remains disabled'",
				content, "Circular arc GUI writeback remains disabled");
		checkContains("doc contains 'supportsWriteback(arc) = false'",
				content, "supportsWriteback(arc) = false");
	}

	// ---- 8. Panos sign-off pending ----------------------------------------------

	private static void testLayoutDocPanosSignoffPending(String content) {
		System.out.println("\n=== 8. Document states Panos sign-off remains pending ===");
		checkContains("doc contains 'PANOS SIGN-OFF: PENDING'",
				content, "PANOS SIGN-OFF: PENDING");
		checkContains("doc contains 'Panos sign-off remains pending'",
				content, "Panos sign-off remains pending");
	}

	// ---- 9. External validation NOT COMPLETE ------------------------------------

	private static void testLayoutDocExternalValidationNotComplete(String content) {
		System.out.println("\n=== 9. Document states external Excel/manual validation remains NOT COMPLETE ===");
		checkContains("doc contains 'EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE'",
				content, "EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE");
		checkContains("doc contains 'remains NOT COMPLETE'",
				content, "remains NOT COMPLETE");
	}

	// ---- 10. Result pane title --------------------------------------------------

	private static void testResultPaneTitle(String paneSrc) {
		System.out.println("\n=== 10. Result pane title is 'Pyrichios trajectory results' ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("pane source contains 'Pyrichios trajectory results'",
				paneSrc, "Pyrichios trajectory results");
		checkTrue("pane TITLE constant equals 'Pyrichios trajectory results'",
				"Pyrichios trajectory results".equals(
						org.applied_geodesy.jag3d.ui.chios.ChiosResultDisplayPane.TITLE));
	}

	// ---- 11. Header contains coordinate convention ------------------------------

	private static void testResultPaneHeaderHasConvention(String paneSrc) {
		System.out.println("\n=== 11. Result pane header contains the coordinate convention ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("pane builds conventionLabel from CONVENTION_LABEL",
				paneSrc, "conventionLabel = new Label(ChiosGuiResultTableModel.CONVENTION_LABEL)");
		checkContains("conventionLabel added to headerContainer",
				paneSrc, "this.conventionLabel");
		checkContains("CONVENTION_LABEL contains 'JAG3D X = Northing'",
				ChiosGuiResultTableModel.CONVENTION_LABEL, "JAG3D X = Northing");
		checkContains("CONVENTION_LABEL contains 'JAG3D Y = Easting'",
				ChiosGuiResultTableModel.CONVENTION_LABEL, "JAG3D Y = Easting");
	}

	// ---- 12. Distinct header container above the table --------------------------

	private static void testDistinctHeaderContainerAboveTable(String paneSrc) {
		System.out.println("\n=== 12. Result pane has a distinct header container above the table ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("pane declares a headerContainer", paneSrc, "headerContainer");
		checkContains("headerContainer placed at top via setTop",
				paneSrc, "this.setTop(this.headerContainer)");
		checkContains("table placed at center via setCenter",
				paneSrc, "this.setCenter(this.table)");
		checkContains("header is a distinct styled band",
				paneSrc, "-fx-border-width: 0 0 1 0");
	}

	// ---- 13. Table starts below the header --------------------------------------

	private static void testTableStartsBelowHeader(String paneSrc) {
		System.out.println("\n=== 13. Result pane table starts below the header (top margin) ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("table has a top margin below the header",
				paneSrc, "BorderPane.setMargin(this.table, new Insets(8, 0, 0, 0))");
	}

	// ---- 14. Opaque background ---------------------------------------------------

	private static void testOpaqueBackground(String paneSrc, String builderSrc) {
		System.out.println("\n=== 14. Result pane paints an opaque background (no bleed-through) ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("pane sets an opaque background colour",
				paneSrc, "-fx-background-color: white");
		// Underlying tables are hidden by the combo-box visibility listener.
		checkTrue("builder toggles pane visibility (only one pane visible)",
				builderSrc != null && builderSrc.contains("setVisible(false)")
						&& builderSrc.contains("newValue.setVisible(true)"));
	}

	// ---- 15. Status message uses Pyrichios wording ------------------------------

	private static void testStatusMessagePyrichiosWording(String paneSrc) {
		System.out.println("\n=== 15. Result pane status message uses Pyrichios wording ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("pane status line uses Pyrichios wording", paneSrc, "Pyrichios");
		checkContains("pane defines status prefixes (Status: Ready)",
				paneSrc, "Status: Ready");
		checkContains("pane defines status prefixes (Status: Stale)",
				paneSrc, "Status: Stale");
		checkContains("pane defines status prefixes (Status: Committed)",
				paneSrc, "Status: Committed");
	}

	// ---- 16. READY message includes Writeback not yet applied -------------------

	private static void testReadyMessageWritebackNotYetApplied() {
		System.out.println("\n=== 16. READY status message includes 'Writeback not yet applied' ===");
		checkContains("READY_MESSAGE contains 'Pyrichios'",
				ChiosGuiResultTableModel.READY_MESSAGE, "Pyrichios");
		checkContains("READY_MESSAGE contains 'Writeback not yet applied'",
				ChiosGuiResultTableModel.READY_MESSAGE, "Writeback not yet applied");
	}

	// ---- 17. STALE banner wording -----------------------------------------------

	private static void testStaleBannerWording(String paneSrc) {
		System.out.println("\n=== 17. STALE banner says 'Run Pyrichios preview again before writeback' ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("pane STALE banner says 'Run Pyrichios preview again before writeback'",
				paneSrc, "Run Pyrichios preview again before writeback");
		// Backend model constant remains unchanged for backward compatibility.
		checkContains("model STALE_MESSAGE still references Pyrichios",
				ChiosGuiResultTableModel.STALE_MESSAGE, "Pyrichios");
	}

	// ---- 18. COMMITTED message wording ------------------------------------------

	private static void testCommittedMessageWording() {
		System.out.println("\n=== 18. COMMITTED message uses 'Pyrichios writeback committed' ===");
		checkContains("COMMITTED_MESSAGE contains 'Pyrichios writeback committed'",
				ChiosGuiResultTableModel.COMMITTED_MESSAGE, "Pyrichios writeback committed");
		checkContains("COMMITTED_MESSAGE contains 'JAG3D X = Northing'",
				ChiosGuiResultTableModel.COMMITTED_MESSAGE, "JAG3D X = Northing");
		checkContains("COMMITTED_MESSAGE contains 'JAG3D Y = Easting'",
				ChiosGuiResultTableModel.COMMITTED_MESSAGE, "JAG3D Y = Easting");
	}

	// ---- 19. Table column names -------------------------------------------------

	private static void testTableColumnNames(String paneSrc) {
		System.out.println("\n=== 19. Table column names use Group, Original E/N, Adjusted E/N, ΔE, ΔN ===");
		if (paneSrc == null) {
			checkTrue("ChiosResultDisplayPane.java found (run from ROOT_DIR)", false);
			return;
		}
		checkContains("column 'Point id'",   paneSrc, "stringColumn(\"Point id\"");
		checkContains("column 'Group'",       paneSrc, "stringColumn(\"Group\"");
		checkContains("column 'Chainage'",    paneSrc, "doubleColumn(\"Chainage\"");
		checkContains("column 'Original E'",  paneSrc, "doubleColumn(\"Original E\"");
		checkContains("column 'Original N'",  paneSrc, "doubleColumn(\"Original N\"");
		checkContains("column 'Adjusted E'",  paneSrc, "doubleColumn(\"Adjusted E\"");
		checkContains("column 'Adjusted N'",  paneSrc, "doubleColumn(\"Adjusted N\"");
		checkContains("column 'ΔE'",          paneSrc, "doubleColumn(\"ΔE\"");
		checkContains("column 'ΔN'",          paneSrc, "doubleColumn(\"ΔN\"");
		checkContains("column 'Movement'",    paneSrc, "doubleColumn(\"Movement\"");
		// Old verbose names removed.
		checkTrue("old 'Dynamic group id' column removed",
				!paneSrc.contains("\"Dynamic group id\""));
		checkTrue("old 'Original Easting' column removed",
				!paneSrc.contains("\"Original Easting\""));
		checkTrue("old 'Delta Easting' column removed",
				!paneSrc.contains("\"Delta Easting\""));
	}

	// ---- 20. Shared alignment parameter visible / documented --------------------

	private static void testSharedAlignmentParameterVisible(String paneSrc, String layoutDoc) {
		System.out.println("\n=== 20. 'Shared alignment parameter' column remains visible / documented ===");
		boolean visible = paneSrc != null
				&& paneSrc.contains("doubleColumn(\"Shared alignment parameter\"");
		boolean documented = layoutDoc != null
				&& layoutDoc.contains("Shared alignment parameter")
				&& layoutDoc.toLowerCase().contains("advanced");
		checkTrue("Shared alignment parameter is visible in pane OR documented as advanced",
				visible || documented);
	}

	// ---- 21. Result model supports all required states --------------------------

	private static void testModelStates() {
		System.out.println("\n=== 21. Result model supports READY, EMPTY, ERROR, STALE, COMMITTED ===");
		checkTrue("State.READY non-null",     ChiosGuiResultTableModel.State.READY != null);
		checkTrue("State.EMPTY non-null",     ChiosGuiResultTableModel.State.EMPTY != null);
		checkTrue("State.ERROR non-null",     ChiosGuiResultTableModel.State.ERROR != null);
		checkTrue("State.STALE non-null",     ChiosGuiResultTableModel.State.STALE != null);
		checkTrue("State.COMMITTED non-null", ChiosGuiResultTableModel.State.COMMITTED != null);
		checkTrue("empty model has EMPTY state",
				ChiosGuiResultTableModel.empty().isEmpty());
		checkTrue("stale model has STALE state",
				ChiosGuiResultTableModel.stale().isStale());
		checkTrue("error model has ERROR state",
				ChiosGuiResultTableModel.error("test").isError());
		checkTrue("committed model has COMMITTED state",
				ChiosGuiResultTableModel.committed(null).isCommitted());
	}

	// ---- 22. Preview-only leaves raw network unchanged --------------------------

	private static void testPreviewOnlyLeavesNetworkUnchanged() throws Exception {
		System.out.println("\n=== 22. Preview-only GUI workflow leaves raw network unchanged ===");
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

	// ---- 23-25. Writeback updates only dynamic points ---------------------------

	private static void testWritebackUpdatesDynamicPointsOnly() throws Exception {
		System.out.println("\n=== 23-25. GUI writeback updates only dynamic Pyrichios points ===");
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

		checkPointUnchanged("stable A", raw.stableA, before);
		checkPointUnchanged("stable B", raw.stableB, before);
		checkPointUnchanged("stable C", raw.stableC, before);

		checkObservationUnchanged("stable-stable direction", raw.stableToStableDirection, before);
		checkObservationUnchanged("stable-stable distance",  raw.stableToStableDistance, before);
		checkObservationUnchanged("ordinary direction",      raw.ordinaryDirection, before);
		checkObservationUnchanged("ordinary distance",       raw.ordinaryDistance, before);

		checkInt("observation count",
				raw.network.getNumberOfObservations(), before.observationCount);
		checkInt("unknown count",
				raw.network.getNumberOfUnknownParameters(), before.unknownCount);

		checkDynamicWriteback(raw.dyn589, before, findPointResult(result, raw.dyn589.getName()));
		checkDynamicWriteback(raw.dyn600, before, findPointResult(result, raw.dyn600.getName()));
		checkDynamicWriteback(raw.dyn612, before, findPointResult(result, raw.dyn612.getName()));
	}

	// ---- 26-28. Capability flags ------------------------------------------------

	private static void testCapabilityFlags() {
		System.out.println("\n=== 26-28. Alignment capability flags ===");
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		ChiosCircularArcAlignment arc = buildTestArc("ARC_17B");

		checkTrue("supportsWriteback(straight) = true",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("supportsLiveAdjustment(straight) = true",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 29. No production GUI source references arc backend --------------------

	private static void testNoGuiSourceReferencesArcBackendProductionService(
			String controllerSrc, String guiServiceSrc) {
		System.out.println("\n=== 29. No production GUI source references"
				+ " ChiosCircularArcBackendProductionWorkflowService ===");
		if (controllerSrc == null) {
			checkTrue("ChiosGuiWorkflowController.java found (run from ROOT_DIR)", false);
		} else {
			checkTrue("ChiosGuiWorkflowController does not reference arc backend production service",
					!controllerSrc.contains("ChiosCircularArcBackendProductionWorkflowService"));
			checkTrue("ChiosGuiWorkflowController references ChiosReadWriteAdapterWorkflowService (sanity)",
					controllerSrc.contains("ChiosReadWriteAdapterWorkflowService"));
		}
		if (guiServiceSrc == null) {
			checkTrue("ChiosGuiWorkflowService.java found (run from ROOT_DIR)", false);
		} else {
			checkTrue("ChiosGuiWorkflowService does not reference arc backend production service",
					!guiServiceSrc.contains("ChiosCircularArcBackendProductionWorkflowService"));
		}
	}

	// ---- 30. No implicit VPW300 fallback ----------------------------------------

	private static void testNoImplicitVpw300Fallback() {
		System.out.println("\n=== 30. No implicit VPW300 fallback is introduced ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_17B_FALLBACK");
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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 17B)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
	}

	// ---- 31. No document claims external validation complete -------------------

	private static void testNoDocumentClaimsExternalValidationComplete(String layoutDoc) {
		System.out.println("\n=== 31. No document claims external validation is complete ===");
		// Affirmative completion tokens that must NOT appear. Disclaimer
		// phrasing such as "does not claim external validation is complete" is
		// allowed and is not matched by these tokens.
		checkTrue("layout doc does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				layoutDoc == null || !layoutDoc.contains("EXTERNAL_VALIDATION_STATUS = COMPLETE"));
		checkTrue("layout doc does not contain 'EXTERNAL EXCEL/MANUAL VALIDATION: COMPLETE'",
				layoutDoc == null || !layoutDoc.contains("EXTERNAL EXCEL/MANUAL VALIDATION: COMPLETE"));
		checkTrue("layout doc does not contain 'validation complete'",
				layoutDoc == null || !layoutDoc.toLowerCase().contains("validation complete"));
		// Sanity: the doc explicitly records NOT COMPLETE.
		checkContains("layout doc records external validation NOT COMPLETE",
				layoutDoc, "NOT COMPLETE");
	}

	// ---- 32. No document claims Panos sign-off complete ------------------------

	private static void testNoDocumentClaimsPanosSignoffComplete(String layoutDoc) {
		System.out.println("\n=== 32. No document claims Panos sign-off is complete ===");
		checkTrue("layout doc does not contain 'PANOS_SIGNOFF_STATUS = COMPLETE'",
				layoutDoc == null || !layoutDoc.contains("PANOS_SIGNOFF_STATUS = COMPLETE"));
		checkTrue("layout doc does not contain 'PANOS SIGN-OFF: COMPLETE'",
				layoutDoc == null || !layoutDoc.contains("PANOS SIGN-OFF: COMPLETE"));
		checkTrue("layout doc does not contain 'sign-off complete'",
				layoutDoc == null || !layoutDoc.toLowerCase().contains("sign-off complete"));
		// Sanity: the doc explicitly records PENDING.
		checkContains("layout doc records Panos sign-off PENDING",
				layoutDoc, "PANOS SIGN-OFF: PENDING");
	}

	// ====================================================================
	// Workflow helpers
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

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String pointName) {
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
		InputStream is = ChiosStage17BPyrichiosResultPaneLayoutTest.class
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

	private static void checkClose(String what, double got, double expected, double tolerance) {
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
