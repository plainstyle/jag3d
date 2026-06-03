/***********************************************************************
 * CHIOS Stage 15B gate: Panos theory reconciliation test.
 *
 * Proves that:
 *  1.  Reconciliation report resource exists and is non-empty.
 *  2.  Panos review checklist resource exists and is non-empty.
 *  3.  Report states JAG3D X = Northing.
 *  4.  Report states JAG3D Y = Easting.
 *  5.  Report states straight-line dynamic points use one primary unknown
 *      plus shared bHat.
 *  6.  Report states circular arc dynamic points use chainage s_k plus
 *      shared radial offset d.
 *  7.  Report states circular arc GUI writeback is disabled.
 *  8.  Report states clothoid is not implemented.
 *  9.  Report states equation alignment is not implemented.
 * 10.  Report lists assumptions requiring Panos confirmation.
 * 11.  Checklist asks Panos to confirm chainage as the arc unknown.
 * 12.  Checklist asks Panos to confirm radial offset as the shared arc
 *      group parameter.
 * 13.  Checklist asks Panos to confirm GUI arc writeback should not
 *      proceed before numerical validation.
 * 14.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 15.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 16.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 17.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 18.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage15BPanosTheoryReconciliationTest {

	private static final String REPORT_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/audit/STAGE15B_PANOS_THEORY_RECONCILIATION.md";

	private static final String CHECKLIST_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/audit/STAGE15B_PANOS_REVIEW_CHECKLIST.md";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String reportContent   = loadResource(REPORT_RESOURCE);
		String checklistContent = loadResource(CHECKLIST_RESOURCE);

		testReconciliationReportExists(reportContent);
		testPanosChecklistExists(checklistContent);
		testReportJag3dXNorthing(reportContent);
		testReportJag3dYEasting(reportContent);
		testReportStraightLinePrimaryPlusBhat(reportContent);
		testReportArcChainagePlusRadialOffset(reportContent);
		testReportArcGuiWritebackDisabled(reportContent);
		testReportClothoidNotImplemented(reportContent);
		testReportEquationAlignmentNotImplemented(reportContent);
		testReportListsAssumptionsForPanos(reportContent);
		testChecklistAsksPanosChainageUnknown(checklistContent);
		testChecklistAsksPanosRadialOffsetParameter(checklistContent);
		testChecklistAsksPanosGuiWritebackNotBeforeValidation(checklistContent);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 15B PANOS THEORY RECONCILIATION GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Reconciliation report resource exists and is non-empty ----------

	private static void testReconciliationReportExists(String content) {
		System.out.println("=== 1. Reconciliation report resource exists and is non-empty ===");
		checkTrue("reconciliation report resource loaded (non-null)",
				content != null);
		checkTrue("reconciliation report resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 2. Panos review checklist resource exists and is non-empty ---------

	private static void testPanosChecklistExists(String content) {
		System.out.println(
				"\n=== 2. Panos review checklist resource exists and is non-empty ===");
		checkTrue("panos review checklist resource loaded (non-null)",
				content != null);
		checkTrue("panos review checklist resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Report: JAG3D X = Northing --------------------------------------

	private static void testReportJag3dXNorthing(String content) {
		System.out.println(
				"\n=== 3. Report states JAG3D X = Northing ===");
		checkContains("report contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
	}

	// ---- 4. Report: JAG3D Y = Easting ---------------------------------------

	private static void testReportJag3dYEasting(String content) {
		System.out.println(
				"\n=== 4. Report states JAG3D Y = Easting ===");
		checkContains("report contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 5. Report: straight-line one primary unknown plus shared bHat ------

	private static void testReportStraightLinePrimaryPlusBhat(String content) {
		System.out.println(
				"\n=== 5. Report states straight-line dynamic points use one primary"
				+ " unknown plus shared bHat ===");
		checkContains("report contains 'bHat' (shared straight-line group parameter)",
				content, "bHat");
		checkContains("report contains 'ONE primary free unknown' for straight-line",
				content, "ONE primary free unknown");
	}

	// ---- 6. Report: arc chainage s_k plus shared radial offset d ------------

	private static void testReportArcChainagePlusRadialOffset(String content) {
		System.out.println(
				"\n=== 6. Report states circular arc dynamic points use chainage s_k"
				+ " plus shared radial offset d ===");
		checkContains("report contains 'chainage s_k'",
				content, "chainage s_k");
		checkContains("report contains 'radial offset d'",
				content, "radial offset d");
	}

	// ---- 7. Report: circular arc GUI writeback disabled ---------------------

	private static void testReportArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 7. Report states circular arc GUI writeback is disabled ===");
		checkContains("report contains 'CIRCULAR ARC GUI WRITEBACK: DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
	}

	// ---- 8. Report: clothoid not implemented --------------------------------

	private static void testReportClothoidNotImplemented(String content) {
		System.out.println(
				"\n=== 8. Report states clothoid is not implemented ===");
		checkContains("report contains 'CLOTHOID: NOT IMPLEMENTED'",
				content, "CLOTHOID: NOT IMPLEMENTED");
	}

	// ---- 9. Report: equation alignment not implemented ----------------------

	private static void testReportEquationAlignmentNotImplemented(String content) {
		System.out.println(
				"\n=== 9. Report states equation alignment is not implemented ===");
		checkContains("report contains 'EQUATION ALIGNMENT: NOT IMPLEMENTED'",
				content, "EQUATION ALIGNMENT: NOT IMPLEMENTED");
	}

	// ---- 10. Report: lists assumptions requiring Panos confirmation ---------

	private static void testReportListsAssumptionsForPanos(String content) {
		System.out.println(
				"\n=== 10. Report lists assumptions requiring Panos confirmation ===");
		checkContains(
				"report contains 'Assumptions Still Requiring Panos Confirmation' section",
				content, "Assumptions Still Requiring Panos Confirmation");
		checkContains("report contains assumption A1 (dynamic point ID syntax)",
				content, "A1.");
		checkContains("report contains assumption A3 (chainage as arc unknown)",
				content, "A3.");
		checkContains("report contains assumption A4 (radial offset as shared parameter)",
				content, "A4.");
	}

	// ---- 11. Checklist: asks Panos to confirm chainage as the arc unknown ---

	private static void testChecklistAsksPanosChainageUnknown(String content) {
		System.out.println(
				"\n=== 11. Checklist asks Panos to confirm chainage as the arc unknown ===");
		checkContains("checklist contains 'Chainage as the per-epoch arc unknown'",
				content, "Chainage as the per-epoch arc unknown");
	}

	// ---- 12. Checklist: asks Panos to confirm radial offset as shared param -

	private static void testChecklistAsksPanosRadialOffsetParameter(
			String content) {
		System.out.println(
				"\n=== 12. Checklist asks Panos to confirm radial offset as the shared"
				+ " arc group parameter ===");
		checkContains("checklist contains 'Radial offset d as the shared arc group unknown'",
				content, "Radial offset d as the shared arc group unknown");
	}

	// ---- 13. Checklist: asks Panos to confirm GUI arc writeback not before validation

	private static void testChecklistAsksPanosGuiWritebackNotBeforeValidation(
			String content) {
		System.out.println(
				"\n=== 13. Checklist asks Panos to confirm GUI arc writeback should"
				+ " not proceed before numerical validation ===");
		checkContains(
				"checklist contains"
				+ " 'GUI arc writeback must not proceed before numerical validation'",
				content,
				"GUI arc writeback must not proceed before numerical validation");
	}

	// ---- 14. supportsWriteback(straight) remains true -----------------------

	private static void testStraightLineSupportsWriteback() {
		System.out.println(
				"\n=== 14. ChiosAlignmentCapability.supportsWriteback(straight) remains true ===");
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("supportsWriteback(straight) = true",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("supportsLiveAdjustment(straight) = true",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));
	}

	// ---- 15. supportsWriteback(arc) remains false ---------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 15. ChiosAlignmentCapability.supportsWriteback(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15B");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 16. supportsLiveAdjustment(arc) remains false ----------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 16. ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15B");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 17. No production GUI source references arc backend production -----

	private static void testNoGuiSourceReferencesArcBackendProductionService()
			throws IOException {
		System.out.println(
				"\n=== 17. No production GUI source references"
				+ " ChiosCircularArcBackendProductionWorkflowService ===");

		File guiServiceSrc = new File(GUI_SERVICE_SRC);
		if (!guiServiceSrc.exists()) {
			checkTrue(
					"ChiosGuiWorkflowService.java found at expected path (run from ROOT_DIR)",
					false);
			return;
		}

		String guiSourceContent = new String(
				Files.readAllBytes(guiServiceSrc.toPath()), StandardCharsets.UTF_8);

		checkTrue(
				"ChiosGuiWorkflowService.java does not reference"
				+ " ChiosCircularArcBackendProductionWorkflowService",
				!guiSourceContent.contains(
						"ChiosCircularArcBackendProductionWorkflowService"));

		checkTrue(
				"ChiosGuiWorkflowService.java references"
				+ " ChiosReadWriteAdapterWorkflowService (sanity: correct file read)",
				guiSourceContent.contains("ChiosReadWriteAdapterWorkflowService"));
	}

	// ---- 18. No implicit VPW300 fallback introduced -------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 18. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc = buildTestArc("ARC_15B_FALLBACK_CHECK");

		checkTrue("arc is not an instance of AlignmentParameters (no VPW300 type confusion)",
				!((ChiosAlignment) arc
						instanceof ChiosStraightProjectSpec.AlignmentParameters));
		checkTrue("supportsPreview(arc) = true (explicit arc preview path, not VPW300)",
				ChiosAlignmentCapability.supportsPreview(arc));
		checkTrue("supportsWriteback(arc) = false (no VPW300 writeback fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false (no VPW300 solver fallback)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));

		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 15B)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 15B)",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));

		ChiosCircularArcBackendProductionWorkflowService.ProductionWriteBackGuard guard =
				ChiosCircularArcBackendProductionWorkflowService.ProductionWriteBackGuard
						.PRODUCTION_BACKEND_CONFIRMED;
		checkTrue("ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED is non-null",
				guard != null);
		checkTrue("TargetMode.SANDBOX is non-null",
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX != null);
		checkTrue("SANDBOX and PRODUCTION_BACKEND_CONFIRMED are different enum types",
				!ChiosCircularArcWriteBackService.TargetMode.SANDBOX
						.getClass().equals(guard.getClass()));
	}

	// ====================================================================
	// Helpers
	// ====================================================================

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

	private static String loadResource(String resourcePath) {
		InputStream is = ChiosStage15BPanosTheoryReconciliationTest.class
				.getResourceAsStream(resourcePath);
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

	// ====================================================================
	// Assertion helpers
	// ====================================================================

	private static void checkTrue(String what, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkContains(String what, String content, String expected) {
		boolean ok = content != null && content.contains(expected);
		if (!ok) failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
		if (!ok && content != null)
			System.out.printf("       (searched for: '%s')%n", expected);
	}
}
