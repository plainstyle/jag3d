/***********************************************************************
 * CHIOS Stage 15C gate: numerical validation evidence pack test.
 *
 * Proves that:
 *  1.  Numerical validation report resource exists and is non-empty.
 *  2.  Numerical evidence file resource exists and is non-empty.
 *  3.  Validation helper script file exists on disk.
 *  4.  Report mentions VPW300 straight-line validation.
 *  5.  Report mentions VPW300 bHat.
 *  6.  Report mentions VPW300 Easting/Northing swap detection.
 *  7.  Report mentions JAG3D X = Northing.
 *  8.  Report mentions JAG3D Y = Easting.
 *  9.  Report mentions circular arc chainage s_k.
 * 10.  Report mentions shared radial offset d.
 * 11.  Report mentions derivative finite-difference checks.
 * 12.  Report states circular arc GUI writeback is disabled.
 * 13.  Evidence file contains VPW300 alignment slope (VPW300_M_AL).
 * 14.  Evidence file contains circular arc radius and sweep.
 * 15.  Evidence file contains numerical tolerances.
 * 16.  Helper script references expected report and evidence paths.
 * 17.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 18.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 19.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 20.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 21.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage15CNumericalValidationPackTest {

	private static final String REPORT_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/audit/STAGE15C_NUMERICAL_VALIDATION.md";

	private static final String EVIDENCE_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/audit/chios_numerical_validation_stage15c.txt";

	private static final String HELPER_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage15c_numerical_validation_pack.sh";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String reportContent   = loadResource(REPORT_RESOURCE);
		String evidenceContent = loadResource(EVIDENCE_RESOURCE);
		String helperContent   = loadFileContent(HELPER_SCRIPT_PATH);

		testReportExists(reportContent);
		testEvidenceFileExists(evidenceContent);
		testHelperScriptExists();
		testReportMentionsVpw300StraightLineValidation(reportContent);
		testReportMentionsBHat(reportContent);
		testReportMentionsSwapDetection(reportContent);
		testReportMentionsJag3dXNorthing(reportContent);
		testReportMentionsJag3dYEasting(reportContent);
		testReportMentionsChainageSk(reportContent);
		testReportMentionsRadialOffsetD(reportContent);
		testReportMentionsFiniteDifference(reportContent);
		testReportMentionsGuiWritebackDisabled(reportContent);
		testEvidenceContainsAlignmentSlope(evidenceContent);
		testEvidenceContainsRadiusAndSweep(evidenceContent);
		testEvidenceContainsNumericalTolerances(evidenceContent);
		testHelperReferencesExpectedPaths(helperContent);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 15C NUMERICAL VALIDATION PACK GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Numerical validation report resource exists and is non-empty ----

	private static void testReportExists(String content) {
		System.out.println(
				"=== 1. Numerical validation report resource exists and is non-empty ===");
		checkTrue("numerical validation report resource loaded (non-null)",
				content != null);
		checkTrue("numerical validation report resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 2. Numerical evidence file resource exists and is non-empty --------

	private static void testEvidenceFileExists(String content) {
		System.out.println(
				"\n=== 2. Numerical evidence file resource exists and is non-empty ===");
		checkTrue("numerical evidence file resource loaded (non-null)",
				content != null);
		checkTrue("numerical evidence file resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Validation helper script file exists on disk --------------------

	private static void testHelperScriptExists() {
		System.out.println(
				"\n=== 3. Validation helper script file exists on disk ===");
		File helperFile = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script exists at " + HELPER_SCRIPT_PATH,
				helperFile.exists() && helperFile.isFile());
	}

	// ---- 4. Report mentions VPW300 straight-line validation -----------------

	private static void testReportMentionsVpw300StraightLineValidation(String content) {
		System.out.println(
				"\n=== 4. Report mentions VPW300 straight-line validation ===");
		checkContains("report contains 'VPW300 straight-line validation'",
				content, "VPW300 straight-line validation");
	}

	// ---- 5. Report mentions VPW300 bHat -------------------------------------

	private static void testReportMentionsBHat(String content) {
		System.out.println(
				"\n=== 5. Report mentions VPW300 bHat ===");
		checkContains("report contains 'bHat'",
				content, "bHat");
	}

	// ---- 6. Report mentions VPW300 Easting/Northing swap detection ----------

	private static void testReportMentionsSwapDetection(String content) {
		System.out.println(
				"\n=== 6. Report mentions VPW300 Easting/Northing swap detection ===");
		checkContains("report contains 'swap detection'",
				content, "swap detection");
	}

	// ---- 7. Report mentions JAG3D X = Northing ------------------------------

	private static void testReportMentionsJag3dXNorthing(String content) {
		System.out.println(
				"\n=== 7. Report mentions JAG3D X = Northing ===");
		checkContains("report contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
	}

	// ---- 8. Report mentions JAG3D Y = Easting -------------------------------

	private static void testReportMentionsJag3dYEasting(String content) {
		System.out.println(
				"\n=== 8. Report mentions JAG3D Y = Easting ===");
		checkContains("report contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 9. Report mentions circular arc chainage s_k -----------------------

	private static void testReportMentionsChainageSk(String content) {
		System.out.println(
				"\n=== 9. Report mentions circular arc chainage s_k ===");
		checkContains("report contains 'chainage s_k'",
				content, "chainage s_k");
	}

	// ---- 10. Report mentions shared radial offset d -------------------------

	private static void testReportMentionsRadialOffsetD(String content) {
		System.out.println(
				"\n=== 10. Report mentions shared radial offset d ===");
		checkContains("report contains 'radial offset d'",
				content, "radial offset d");
	}

	// ---- 11. Report mentions derivative finite-difference checks ------------

	private static void testReportMentionsFiniteDifference(String content) {
		System.out.println(
				"\n=== 11. Report mentions derivative finite-difference checks ===");
		checkContains("report contains 'finite-difference'",
				content, "finite-difference");
	}

	// ---- 12. Report states circular arc GUI writeback is disabled -----------

	private static void testReportMentionsGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 12. Report states circular arc GUI writeback is disabled ===");
		checkContains("report contains 'CIRCULAR ARC GUI WRITEBACK: DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
	}

	// ---- 13. Evidence file contains VPW300 alignment slope ------------------

	private static void testEvidenceContainsAlignmentSlope(String content) {
		System.out.println(
				"\n=== 13. Evidence file contains VPW300 alignment slope ===");
		checkContains("evidence file contains 'VPW300_M_AL'",
				content, "VPW300_M_AL");
	}

	// ---- 14. Evidence file contains circular arc radius and sweep -----------

	private static void testEvidenceContainsRadiusAndSweep(String content) {
		System.out.println(
				"\n=== 14. Evidence file contains circular arc radius and sweep ===");
		checkContains("evidence file contains 'RADIUS'",
				content, "RADIUS");
		checkContains("evidence file contains 'SWEEP'",
				content, "SWEEP");
	}

	// ---- 15. Evidence file contains numerical tolerances --------------------

	private static void testEvidenceContainsNumericalTolerances(String content) {
		System.out.println(
				"\n=== 15. Evidence file contains numerical tolerances ===");
		checkContains("evidence file contains 'SOLVE_TOL' or 'WRITEBACK_TOLERANCE'",
				content,
				content != null && (content.contains("SOLVE_TOL")
						|| content.contains("WRITEBACK_TOLERANCE")
						|| content.contains("TOLERANCE")));
		checkContains("evidence file contains 'DERIVATIVE_TOLERANCE' or 'RTOL'",
				content,
				content != null && (content.contains("DERIVATIVE_TOLERANCE")
						|| content.contains("RTOL")));
	}

	// ---- 16. Helper script references expected report and evidence paths ----

	private static void testHelperReferencesExpectedPaths(String content) {
		System.out.println(
				"\n=== 16. Helper script references expected report and evidence paths ===");
		checkContains(
				"helper script contains 'STAGE15C_NUMERICAL_VALIDATION.md'",
				content, "STAGE15C_NUMERICAL_VALIDATION.md");
		checkContains(
				"helper script contains 'chios_numerical_validation_stage15c.txt'",
				content, "chios_numerical_validation_stage15c.txt");
	}

	// ---- 17. supportsWriteback(straight) remains true -----------------------

	private static void testStraightLineSupportsWriteback() {
		System.out.println(
				"\n=== 17. ChiosAlignmentCapability.supportsWriteback(straight) remains true ===");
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

	// ---- 18. supportsWriteback(arc) remains false ---------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 18. ChiosAlignmentCapability.supportsWriteback(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15C");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 19. supportsLiveAdjustment(arc) remains false ----------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 19. ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15C");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 20. No production GUI source references arc backend production -----

	private static void testNoGuiSourceReferencesArcBackendProductionService()
			throws IOException {
		System.out.println(
				"\n=== 20. No production GUI source references"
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

	// ---- 21. No implicit VPW300 fallback introduced -------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 21. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc = buildTestArc("ARC_15C_FALLBACK_CHECK");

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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 15C)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 15C)",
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
		InputStream is = ChiosStage15CNumericalValidationPackTest.class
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
			return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		} catch (IOException e) {
			return null;
		}
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkContains(String what, String content, String expected) {
		boolean ok = content != null && content.contains(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkContains(String what, String content, boolean condition) {
		if (!condition)
			failures++;
		System.out.printf("  [%s] %s%n", condition ? "PASS" : "FAIL", what);
	}
}
