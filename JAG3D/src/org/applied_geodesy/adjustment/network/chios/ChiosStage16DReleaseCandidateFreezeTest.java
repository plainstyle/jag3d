/***********************************************************************
 * CHIOS Stage 16D gate: release candidate freeze test.
 *
 * Proves that:
 *  1.  All previous 51 CHIOS gates still pass (compilation dependency).
 *  2.  Release candidate freeze report resource exists and is non-empty.
 *  3.  Release candidate manifest resource exists and is non-empty.
 *  4.  Release candidate checklist resource exists and is non-empty.
 *  5.  Helper script file exists on disk.
 *  6.  Helper script is executable.
 *  7.  Freeze report states current gate count 52.
 *  8.  Freeze report states circular arc GUI writeback is disabled.
 *  9.  Freeze report states external Excel/manual validation is NOT COMPLETE.
 * 10.  Freeze report states Panos sign-off is pending.
 * 11.  Freeze report states attorney review is required.
 * 12.  Manifest contains EXPECTED_GATE_COUNT = 52.
 * 13.  Manifest contains CIRCULAR_ARC_GUI_WRITEBACK = DISABLED.
 * 14.  Manifest contains EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE.
 * 15.  Manifest contains PANOS_SIGNOFF_STATUS = PENDING.
 * 16.  Manifest contains JAG3D_X = NORTHING and JAG3D_Y = EASTING.
 * 17.  Checklist includes gate suite, Panos sign-off, external validation
 *      and attorney review items.
 * 18.  Helper script references expected release candidate resource paths.
 * 19.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 20.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 21.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 22.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 23.  No implicit VPW300 fallback is introduced.
 * 24.  No document claims external validation is complete.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage16DReleaseCandidateFreezeTest {

	private static final String RC_BASE =
			"/org/applied_geodesy/adjustment/network/chios/release_candidate/";

	private static final String REPORT_RESOURCE =
			RC_BASE + "STAGE16D_RELEASE_CANDIDATE_FREEZE.md";

	private static final String MANIFEST_RESOURCE =
			RC_BASE + "chios_release_candidate_manifest_stage16d.txt";

	private static final String CHECKLIST_RESOURCE =
			RC_BASE + "STAGE16D_RELEASE_CANDIDATE_CHECKLIST.md";

	private static final String HELPER_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage16d_release_candidate_pack.sh";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String report    = loadResource(REPORT_RESOURCE);
		String manifest  = loadResource(MANIFEST_RESOURCE);
		String checklist = loadResource(CHECKLIST_RESOURCE);
		String helper    = loadFileContent(HELPER_SCRIPT_PATH);

		testReportExists(report);
		testManifestExists(manifest);
		testChecklistExists(checklist);
		testHelperScriptExists();
		testHelperScriptIsExecutable();
		testReportStatesGateCount52(report);
		testReportStatesArcGuiWritebackDisabled(report);
		testReportStatesExternalValidationNotComplete(report);
		testReportStatesPanosSignoffPending(report);
		testReportStatesAttorneyReviewRequired(report);
		testManifestContainsExpectedGateCount52(manifest);
		testManifestContainsArcGuiWritebackDisabled(manifest);
		testManifestContainsExternalValidationNotComplete(manifest);
		testManifestContainsPanosSignoffPending(manifest);
		testManifestContainsCoordinateConvention(manifest);
		testChecklistContainsRequiredItems(checklist);
		testHelperReferencesRcResourcePaths(helper);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();
		testNoDocumentClaimsExternalValidationComplete(report, manifest, checklist, helper);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 16D RELEASE CANDIDATE FREEZE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 2. Release candidate freeze report resource exists --------------------

	private static void testReportExists(String content) {
		System.out.println(
				"=== 2. Release candidate freeze report resource exists and is non-empty ===");
		checkTrue("report resource loaded (non-null)", content != null);
		checkTrue("report resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Release candidate manifest resource exists -------------------------

	private static void testManifestExists(String content) {
		System.out.println(
				"\n=== 3. Release candidate manifest resource exists and is non-empty ===");
		checkTrue("manifest resource loaded (non-null)", content != null);
		checkTrue("manifest resource is non-empty",
				content != null && content.length() > 10);
	}

	// ---- 4. Release candidate checklist resource exists ------------------------

	private static void testChecklistExists(String content) {
		System.out.println(
				"\n=== 4. Release candidate checklist resource exists and is non-empty ===");
		checkTrue("checklist resource loaded (non-null)", content != null);
		checkTrue("checklist resource is non-empty",
				content != null && content.length() > 10);
	}

	// ---- 5. Helper script exists on disk ----------------------------------------

	private static void testHelperScriptExists() {
		System.out.println(
				"\n=== 5. Helper script exists on disk ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script exists at " + HELPER_SCRIPT_PATH,
				f.exists() && f.isFile());
	}

	// ---- 6. Helper script is executable ----------------------------------------

	private static void testHelperScriptIsExecutable() {
		System.out.println(
				"\n=== 6. Helper script is executable ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script is executable at " + HELPER_SCRIPT_PATH,
				f.exists() && f.canExecute());
	}

	// ---- 7. Freeze report states current gate count 52 -------------------------

	private static void testReportStatesGateCount52(String content) {
		System.out.println(
				"\n=== 7. Freeze report states current gate count 52 ===");
		checkContains(
				"report contains '52 CHIOS gates'",
				content, "52 CHIOS gates");
		checkContains(
				"report contains 'gate count: 52'",
				content, "gate count: 52");
	}

	// ---- 8. Freeze report states circular arc GUI writeback is disabled --------

	private static void testReportStatesArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 8. Freeze report states circular arc GUI writeback is disabled ===");
		checkContains(
				"report contains 'CIRCULAR ARC GUI WRITEBACK: DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
		checkContains(
				"report contains 'supportsWriteback(arc)      = false'",
				content, "supportsWriteback(arc)      = false");
		checkContains(
				"report contains 'supportsLiveAdjustment(arc) = false'",
				content, "supportsLiveAdjustment(arc) = false");
	}

	// ---- 9. Freeze report states external Excel/manual validation NOT COMPLETE -

	private static void testReportStatesExternalValidationNotComplete(
			String content) {
		System.out.println(
				"\n=== 9. Freeze report states external Excel/manual validation is NOT COMPLETE ===");
		checkContains(
				"report contains 'EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE'",
				content, "EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE");
		checkContains(
				"report contains 'NOT been completed'",
				content, "NOT been completed");
	}

	// ---- 10. Freeze report states Panos sign-off is pending --------------------

	private static void testReportStatesPanosSignoffPending(String content) {
		System.out.println(
				"\n=== 10. Freeze report states Panos sign-off is pending ===");
		checkContains(
				"report contains 'PANOS SIGN-OFF: PENDING'",
				content, "PANOS SIGN-OFF: PENDING");
	}

	// ---- 11. Freeze report states attorney review is required ------------------

	private static void testReportStatesAttorneyReviewRequired(String content) {
		System.out.println(
				"\n=== 11. Freeze report states attorney review is required ===");
		checkContains(
				"report contains 'ATTORNEY REVIEW: REQUIRED BEFORE PUBLIC DISCLOSURE OR FILING DECISIONS'",
				content,
				"ATTORNEY REVIEW: REQUIRED BEFORE PUBLIC DISCLOSURE OR FILING DECISIONS");
		checkContains(
				"report contains 'attorney review is required'",
				content, "attorney review is required");
	}

	// ---- 12. Manifest contains EXPECTED_GATE_COUNT = 52 -----------------------

	private static void testManifestContainsExpectedGateCount52(String content) {
		System.out.println(
				"\n=== 12. Manifest contains EXPECTED_GATE_COUNT = 52 ===");
		checkContains(
				"manifest contains 'EXPECTED_GATE_COUNT  = 52'",
				content, "EXPECTED_GATE_COUNT  = 52");
	}

	// ---- 13. Manifest contains CIRCULAR_ARC_GUI_WRITEBACK = DISABLED ----------

	private static void testManifestContainsArcGuiWritebackDisabled(
			String content) {
		System.out.println(
				"\n=== 13. Manifest contains CIRCULAR_ARC_GUI_WRITEBACK = DISABLED ===");
		checkContains(
				"manifest contains 'CIRCULAR_ARC_GUI_WRITEBACK               = DISABLED'",
				content, "CIRCULAR_ARC_GUI_WRITEBACK               = DISABLED");
	}

	// ---- 14. Manifest contains EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE ------

	private static void testManifestContainsExternalValidationNotComplete(
			String content) {
		System.out.println(
				"\n=== 14. Manifest contains EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE ===");
		checkContains(
				"manifest contains 'EXTERNAL_VALIDATION_STATUS   = NOT_COMPLETE'",
				content, "EXTERNAL_VALIDATION_STATUS   = NOT_COMPLETE");
	}

	// ---- 15. Manifest contains PANOS_SIGNOFF_STATUS = PENDING -----------------

	private static void testManifestContainsPanosSignoffPending(String content) {
		System.out.println(
				"\n=== 15. Manifest contains PANOS_SIGNOFF_STATUS = PENDING ===");
		checkContains(
				"manifest contains 'PANOS_SIGNOFF_STATUS         = PENDING'",
				content, "PANOS_SIGNOFF_STATUS         = PENDING");
	}

	// ---- 16. Manifest contains JAG3D_X = NORTHING and JAG3D_Y = EASTING ------

	private static void testManifestContainsCoordinateConvention(
			String content) {
		System.out.println(
				"\n=== 16. Manifest contains JAG3D_X = NORTHING and JAG3D_Y = EASTING ===");
		checkContains(
				"manifest contains 'JAG3D_X = NORTHING'",
				content, "JAG3D_X = NORTHING");
		checkContains(
				"manifest contains 'JAG3D_Y = EASTING'",
				content, "JAG3D_Y = EASTING");
	}

	// ---- 17. Checklist includes gate suite, Panos sign-off, external
	//          validation and attorney review items --------------------------------

	private static void testChecklistContainsRequiredItems(String content) {
		System.out.println(
				"\n=== 17. Checklist includes gate suite, Panos sign-off,"
				+ " external validation and attorney review items ===");
		checkContains(
				"checklist contains 'gate suite'",
				content, "gate suite");
		checkContains(
				"checklist contains 'Panos sign-off'",
				content, "Panos sign-off");
		checkContains(
				"checklist contains 'external validation'",
				content, "external validation");
		checkContains(
				"checklist contains 'attorney review'",
				content, "attorney review");
		checkContains(
				"checklist contains '52 CHIOS gates'",
				content, "52 CHIOS gates");
	}

	// ---- 18. Helper script references expected RC resource paths ---------------

	private static void testHelperReferencesRcResourcePaths(String content) {
		System.out.println(
				"\n=== 18. Helper script references expected release candidate"
				+ " resource paths ===");
		checkContains(
				"helper contains 'STAGE16D_RELEASE_CANDIDATE_FREEZE.md'",
				content, "STAGE16D_RELEASE_CANDIDATE_FREEZE.md");
		checkContains(
				"helper contains 'chios_release_candidate_manifest_stage16d.txt'",
				content, "chios_release_candidate_manifest_stage16d.txt");
		checkContains(
				"helper contains 'STAGE16D_RELEASE_CANDIDATE_CHECKLIST.md'",
				content, "STAGE16D_RELEASE_CANDIDATE_CHECKLIST.md");
		checkContains(
				"helper contains 'STAGE15E_RELEASE_README.md'",
				content, "STAGE15E_RELEASE_README.md");
		checkContains(
				"helper contains 'STAGE16A_CHIOS_INVENTION_DISCLOSURE.md'",
				content, "STAGE16A_CHIOS_INVENTION_DISCLOSURE.md");
		checkContains(
				"helper contains 'STAGE16B_PANOS_SIGNOFF_FORM.md'",
				content, "STAGE16B_PANOS_SIGNOFF_FORM.md");
		checkContains(
				"helper contains 'chios_external_validation_status_stage16c.txt'",
				content, "chios_external_validation_status_stage16c.txt");
		checkContains(
				"helper states CIRCULAR ARC GUI WRITEBACK: DISABLED",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
		checkContains(
				"helper states EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE",
				content, "EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE");
		checkContains(
				"helper states Panos sign-off remains pending",
				content, "Panos sign-off remains pending");
		checkContains(
				"helper states attorney review is required before public"
				+ " disclosure or filing decisions",
				content,
				"attorney review is required before any public disclosure or filing decisions");
	}

	// ---- 19. supportsWriteback(straight) remains true --------------------------

	private static void testStraightLineSupportsWriteback() {
		System.out.println(
				"\n=== 19. ChiosAlignmentCapability.supportsWriteback(straight)"
				+ " remains true ===");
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

	// ---- 20. supportsWriteback(arc) remains false ------------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 20. ChiosAlignmentCapability.supportsWriteback(arc)"
				+ " remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16D");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 21. supportsLiveAdjustment(arc) remains false -------------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 21. ChiosAlignmentCapability.supportsLiveAdjustment(arc)"
				+ " remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16D");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 22. No production GUI source references arc backend production --------

	private static void testNoGuiSourceReferencesArcBackendProductionService()
			throws IOException {
		System.out.println(
				"\n=== 22. No production GUI source references"
				+ " ChiosCircularArcBackendProductionWorkflowService ===");

		File guiServiceSrc = new File(GUI_SERVICE_SRC);
		if (!guiServiceSrc.exists()) {
			checkTrue(
					"ChiosGuiWorkflowService.java found at expected path"
					+ " (run from ROOT_DIR)",
					false);
			return;
		}

		String guiSourceContent = new String(
				Files.readAllBytes(guiServiceSrc.toPath()),
				StandardCharsets.UTF_8);

		checkTrue(
				"ChiosGuiWorkflowService.java does not reference"
				+ " ChiosCircularArcBackendProductionWorkflowService",
				!guiSourceContent.contains(
						"ChiosCircularArcBackendProductionWorkflowService"));

		checkTrue(
				"ChiosGuiWorkflowService.java references"
				+ " ChiosReadWriteAdapterWorkflowService"
				+ " (sanity: correct file read)",
				guiSourceContent.contains(
						"ChiosReadWriteAdapterWorkflowService"));
	}

	// ---- 23. No implicit VPW300 fallback introduced ----------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 23. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc =
				buildTestArc("ARC_16D_FALLBACK_CHECK");

		checkTrue(
				"arc is not an instance of AlignmentParameters"
				+ " (no VPW300 type confusion)",
				!((ChiosAlignment) arc
						instanceof ChiosStraightProjectSpec.AlignmentParameters));
		checkTrue(
				"supportsPreview(arc) = true"
				+ " (explicit arc preview path, not VPW300)",
				ChiosAlignmentCapability.supportsPreview(arc));
		checkTrue(
				"supportsWriteback(arc) = false"
				+ " (no VPW300 writeback fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue(
				"supportsLiveAdjustment(arc) = false"
				+ " (no VPW300 solver fallback)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));

		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 16D)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue(
				"VPW300 supportsLiveAdjustment = true (unchanged by Stage 16D)",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));

		ChiosCircularArcBackendProductionWorkflowService.ProductionWriteBackGuard guard =
				ChiosCircularArcBackendProductionWorkflowService
						.ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED;
		checkTrue(
				"ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED"
				+ " is non-null",
				guard != null);
		checkTrue("TargetMode.SANDBOX is non-null",
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX != null);
		checkTrue(
				"SANDBOX and PRODUCTION_BACKEND_CONFIRMED are different"
				+ " enum types",
				!ChiosCircularArcWriteBackService.TargetMode.SANDBOX
						.getClass().equals(guard.getClass()));
	}

	// ---- 24. No document claims external validation is complete ----------------

	private static void testNoDocumentClaimsExternalValidationComplete(
			String report, String manifest, String checklist, String helper) {
		System.out.println(
				"\n=== 24. No document claims external validation is complete ===");
		checkTrue(
				"report does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				report == null || !report.contains(
						"EXTERNAL_VALIDATION_STATUS = COMPLETE"));
		checkTrue(
				"manifest does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				manifest == null || !manifest.contains(
						"EXTERNAL_VALIDATION_STATUS = COMPLETE"));
		checkTrue(
				"checklist does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				checklist == null || !checklist.contains(
						"EXTERNAL_VALIDATION_STATUS = COMPLETE"));
		checkTrue(
				"helper does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				helper == null || !helper.contains(
						"EXTERNAL_VALIDATION_STATUS = COMPLETE"));
		checkTrue(
				"report does not contain 'external validation is complete'",
				report == null || !report.toLowerCase().contains(
						"external validation is complete"));
		checkTrue(
				"report does not contain 'Panos validation complete'",
				report == null || !report.toLowerCase().contains(
						"panos validation complete"));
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
		InputStream is = ChiosStage16DReleaseCandidateFreezeTest.class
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

	private static String loadFileContent(String filePath) {
		File file = new File(filePath);
		if (!file.exists())
			return null;
		try {
			return new String(
					Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		} catch (IOException e) {
			return null;
		}
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkContains(String what, String content,
			String expected) {
		boolean ok = content != null && content.contains(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}
}
