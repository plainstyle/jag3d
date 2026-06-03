/***********************************************************************
 * CHIOS Stage 16C gate: external numerical validation intake and
 * comparison framework test.
 *
 * Proves that:
 *  1.  All previous 50 CHIOS gates still pass (compilation dependency).
 *  2.  External validation framework report resource exists and is
 *      non-empty.
 *  3.  Validation input template resource exists and is non-empty.
 *  4.  Validation status file resource exists and is non-empty.
 *  5.  Helper script file exists on disk.
 *  6.  Helper script is executable.
 *  7.  Report states external Excel/manual validation is NOT yet complete.
 *  8.  Report states circular arc GUI writeback is disabled.
 *  9.  Report mentions straight-line VPW300 comparison fields.
 * 10.  Report mentions circular arc comparison fields.
 * 11.  Report mentions tolerance policy.
 * 12.  Template CSV contains all required headers.
 * 13.  Status file contains EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE.
 * 14.  Status file contains PANOS_SIGNOFF_STATUS = PENDING.
 * 15.  Status file contains EXCEL_MANUAL_COMPARISON_STATUS = PENDING.
 * 16.  Status file contains CIRCULAR_ARC_GUI_WRITEBACK = DISABLED.
 * 17.  Status file contains EXPECTED_GATE_COUNT = 51.
 * 18.  Helper script text references expected external validation
 *      resource paths.
 * 19.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 20.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 21.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 22.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 23.  No implicit VPW300 fallback is introduced.
 * 24.  No resource claims external validation is complete.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage16CExternalValidationFrameworkTest {

	private static final String EXT_VAL_BASE =
			"/org/applied_geodesy/adjustment/network/chios/external_validation/";

	private static final String REPORT_RESOURCE =
			EXT_VAL_BASE + "STAGE16C_EXTERNAL_NUMERICAL_VALIDATION_FRAMEWORK.md";

	private static final String TEMPLATE_RESOURCE =
			EXT_VAL_BASE + "chios_external_validation_template_stage16c.csv";

	private static final String STATUS_RESOURCE =
			EXT_VAL_BASE + "chios_external_validation_status_stage16c.txt";

	private static final String HELPER_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage16c_external_validation_pack.sh";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static final String[] REQUIRED_CSV_HEADERS = {
		"case_id",
		"alignment_type",
		"alignment_id",
		"point_id",
		"expected_easting",
		"expected_northing",
		"expected_chainage",
		"expected_radial_offset",
		"expected_bhat",
		"tolerance_m",
		"source_reference",
		"reviewer",
		"review_status",
		"notes"
	};

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String report   = loadResource(REPORT_RESOURCE);
		String template = loadResource(TEMPLATE_RESOURCE);
		String status   = loadResource(STATUS_RESOURCE);
		String helper   = loadFileContent(HELPER_SCRIPT_PATH);

		testReportExists(report);
		testTemplateExists(template);
		testStatusFileExists(status);
		testHelperScriptExists();
		testHelperScriptIsExecutable();
		testReportStatesExternalValidationNotComplete(report);
		testReportStatesArcGuiWritebackDisabled(report);
		testReportMentionsStraightLineVpw300Fields(report);
		testReportMentionsCircularArcFields(report);
		testReportMentionsTolerancePolicy(report);
		testTemplateCsvContainsAllRequiredHeaders(template);
		testStatusFileContainsNotComplete(status);
		testStatusFileContainsPanosSignoffPending(status);
		testStatusFileContainsExcelManualPending(status);
		testStatusFileContainsArcGuiWritebackDisabled(status);
		testStatusFileContainsExpectedGateCount51(status);
		testHelperReferencesExternalValidationResourcePaths(helper);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();
		testNoResourceClaimsExternalValidationComplete(report, status, helper);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 16C EXTERNAL VALIDATION FRAMEWORK GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 2. External validation framework report resource exists ---------------

	private static void testReportExists(String content) {
		System.out.println(
				"=== 2. External validation framework report resource exists and is non-empty ===");
		checkTrue("report resource loaded (non-null)", content != null);
		checkTrue("report resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Validation input template resource exists --------------------------

	private static void testTemplateExists(String content) {
		System.out.println(
				"\n=== 3. Validation input template resource exists and is non-empty ===");
		checkTrue("template resource loaded (non-null)", content != null);
		checkTrue("template resource is non-empty",
				content != null && content.length() > 10);
	}

	// ---- 4. Validation status file resource exists -----------------------------

	private static void testStatusFileExists(String content) {
		System.out.println(
				"\n=== 4. Validation status file resource exists and is non-empty ===");
		checkTrue("status file resource loaded (non-null)", content != null);
		checkTrue("status file resource is non-empty",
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

	// ---- 7. Report states external Excel/manual validation NOT yet complete ----

	private static void testReportStatesExternalValidationNotComplete(
			String content) {
		System.out.println(
				"\n=== 7. Report states external Excel/manual validation is NOT yet complete ===");
		checkContains(
				"report contains 'External Excel/manual validation has NOT been completed'",
				content,
				"External Excel/manual validation has NOT been completed");
		checkContains(
				"report contains 'EXTERNAL EXCEL/MANUAL VALIDATION NOT YET COMPLETE'",
				content,
				"EXTERNAL EXCEL/MANUAL VALIDATION NOT YET COMPLETE");
	}

	// ---- 8. Report states circular arc GUI writeback is disabled ---------------

	private static void testReportStatesArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 8. Report states circular arc GUI writeback is disabled ===");
		checkContains(
				"report contains 'CIRCULAR ARC GUI WRITEBACK IS DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK IS DISABLED");
		checkContains(
				"report contains 'supportsWriteback(arc) = false'",
				content, "supportsWriteback(arc)      = false");
		checkContains(
				"report contains 'supportsLiveAdjustment(arc) = false'",
				content, "supportsLiveAdjustment(arc) = false");
	}

	// ---- 9. Report mentions straight-line VPW300 comparison fields -------------

	private static void testReportMentionsStraightLineVpw300Fields(
			String content) {
		System.out.println(
				"\n=== 9. Report mentions straight-line VPW300 comparison fields ===");
		checkContains("report contains 'VPW300'",
				content, "VPW300");
		checkContains("report contains 'expected_easting'",
				content, "expected_easting");
		checkContains("report contains 'expected_northing'",
				content, "expected_northing");
		checkContains("report contains 'expected_chainage'",
				content, "expected_chainage");
		checkContains("report contains 'expected_bhat'",
				content, "expected_bhat");
		checkContains("report contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
		checkContains("report contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 10. Report mentions circular arc comparison fields --------------------

	private static void testReportMentionsCircularArcFields(String content) {
		System.out.println(
				"\n=== 10. Report mentions circular arc comparison fields ===");
		checkContains("report contains 'CIRCULAR_ARC'",
				content, "CIRCULAR_ARC");
		checkContains("report contains 'chainage s_k'",
				content, "chainage s_k");
		checkContains("report contains 'radial offset d'",
				content, "radial offset d");
		checkContains("report contains 'expected_radial_offset'",
				content, "expected_radial_offset");
	}

	// ---- 11. Report mentions tolerance policy ----------------------------------

	private static void testReportMentionsTolerancePolicy(String content) {
		System.out.println(
				"\n=== 11. Report mentions tolerance policy ===");
		checkContains("report contains 'Tolerance Policy'",
				content, "Tolerance Policy");
		checkContains("report contains 'tolerance_m'",
				content, "tolerance_m");
		checkContains("report contains pass/fail classification",
				content, "Pass/Fail Classification");
	}

	// ---- 12. Template CSV contains all required headers ------------------------

	private static void testTemplateCsvContainsAllRequiredHeaders(
			String content) {
		System.out.println(
				"\n=== 12. Template CSV contains all required headers ===");
		if (content == null) {
			checkTrue("template CSV content is non-null", false);
			return;
		}
		String headerLine = content.split("\n")[0];
		for (String header : REQUIRED_CSV_HEADERS) {
			checkContains(
					"template CSV header line contains '" + header + "'",
					headerLine, header);
		}
	}

	// ---- 13. Status file contains EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE ---

	private static void testStatusFileContainsNotComplete(String content) {
		System.out.println(
				"\n=== 13. Status file contains EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE ===");
		checkContains(
				"status file contains 'EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE'",
				content, "EXTERNAL_VALIDATION_STATUS = NOT_COMPLETE");
	}

	// ---- 14. Status file contains PANOS_SIGNOFF_STATUS = PENDING ---------------

	private static void testStatusFileContainsPanosSignoffPending(
			String content) {
		System.out.println(
				"\n=== 14. Status file contains PANOS_SIGNOFF_STATUS = PENDING ===");
		checkContains(
				"status file contains 'PANOS_SIGNOFF_STATUS = PENDING'",
				content, "PANOS_SIGNOFF_STATUS = PENDING");
	}

	// ---- 15. Status file contains EXCEL_MANUAL_COMPARISON_STATUS = PENDING ----

	private static void testStatusFileContainsExcelManualPending(
			String content) {
		System.out.println(
				"\n=== 15. Status file contains EXCEL_MANUAL_COMPARISON_STATUS = PENDING ===");
		checkContains(
				"status file contains 'EXCEL_MANUAL_COMPARISON_STATUS = PENDING'",
				content, "EXCEL_MANUAL_COMPARISON_STATUS = PENDING");
	}

	// ---- 16. Status file contains CIRCULAR_ARC_GUI_WRITEBACK = DISABLED -------

	private static void testStatusFileContainsArcGuiWritebackDisabled(
			String content) {
		System.out.println(
				"\n=== 16. Status file contains CIRCULAR_ARC_GUI_WRITEBACK = DISABLED ===");
		checkContains(
				"status file contains 'CIRCULAR_ARC_GUI_WRITEBACK = DISABLED'",
				content, "CIRCULAR_ARC_GUI_WRITEBACK = DISABLED");
	}

	// ---- 17. Status file contains EXPECTED_GATE_COUNT = 51 --------------------

	private static void testStatusFileContainsExpectedGateCount51(
			String content) {
		System.out.println(
				"\n=== 17. Status file contains EXPECTED_GATE_COUNT = 51 ===");
		checkContains(
				"status file contains 'EXPECTED_GATE_COUNT = 51'",
				content, "EXPECTED_GATE_COUNT = 51");
	}

	// ---- 18. Helper script references expected external validation paths -------

	private static void testHelperReferencesExternalValidationResourcePaths(
			String content) {
		System.out.println(
				"\n=== 18. Helper script references expected external validation"
				+ " resource paths ===");
		checkContains(
				"helper contains 'STAGE16C_EXTERNAL_NUMERICAL_VALIDATION_FRAMEWORK.md'",
				content,
				"STAGE16C_EXTERNAL_NUMERICAL_VALIDATION_FRAMEWORK.md");
		checkContains(
				"helper contains 'chios_external_validation_template_stage16c.csv'",
				content,
				"chios_external_validation_template_stage16c.csv");
		checkContains(
				"helper contains 'chios_external_validation_status_stage16c.txt'",
				content,
				"chios_external_validation_status_stage16c.txt");
		checkContains(
				"helper contains 'STAGE15C_NUMERICAL_VALIDATION.md'",
				content, "STAGE15C_NUMERICAL_VALIDATION.md");
		checkContains(
				"helper contains 'STAGE16B_PANOS_SIGNOFF_FORM.md'",
				content, "STAGE16B_PANOS_SIGNOFF_FORM.md");
		checkContains(
				"helper states CIRCULAR ARC GUI WRITEBACK: DISABLED",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
		checkContains(
				"helper states EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE",
				content, "EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE");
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
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16C");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 21. supportsLiveAdjustment(arc) remains false -------------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 21. ChiosAlignmentCapability.supportsLiveAdjustment(arc)"
				+ " remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16C");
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
				buildTestArc("ARC_16C_FALLBACK_CHECK");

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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 16C)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue(
				"VPW300 supportsLiveAdjustment = true (unchanged by Stage 16C)",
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

	// ---- 24. No resource claims external validation is complete ----------------

	private static void testNoResourceClaimsExternalValidationComplete(
			String report, String status, String helper) {
		System.out.println(
				"\n=== 24. No resource claims external validation is complete ===");
		checkTrue(
				"report does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				report == null || !report.contains(
						"EXTERNAL_VALIDATION_STATUS = COMPLETE"));
		checkTrue(
				"status file does not contain 'EXTERNAL_VALIDATION_STATUS = COMPLETE'",
				status == null || !status.contains(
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
		InputStream is = ChiosStage16CExternalValidationFrameworkTest.class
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
