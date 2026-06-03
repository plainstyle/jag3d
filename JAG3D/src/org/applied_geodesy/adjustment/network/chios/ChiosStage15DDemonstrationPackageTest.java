/***********************************************************************
 * CHIOS Stage 15D gate: demonstration package test.
 *
 * Proves that:
 *  1.  Demo guide resource exists and is non-empty.
 *  2.  Demo script resource exists and is non-empty.
 *  3.  Expected outputs file resource exists and is non-empty.
 *  4.  Demo helper script file exists on disk.
 *  5.  Demo guide mentions straight-line VPW300.
 *  6.  Demo guide mentions circular arc backend workflow.
 *  7.  Demo guide states circular arc GUI writeback is disabled.
 *  8.  Demo guide states external Excel/manual validation remains pending.
 *  9.  Demo script includes problem introduction.
 * 10.  Demo script includes straight-line workflow.
 * 11.  Demo script includes circular arc capability boundary.
 * 12.  Demo script includes sign-off items.
 * 13.  Expected outputs file contains gate count 47.
 * 14.  Expected outputs file states JAG3D X = Northing and Y = Easting.
 * 15.  Helper script references expected demo resource paths.
 * 16.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 17.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 18.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 19.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 20.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage15DDemonstrationPackageTest {

	private static final String DEMO_GUIDE_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_CHIOS_DEMO_GUIDE.md";

	private static final String DEMO_SCRIPT_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_DEMO_SCRIPT.md";

	private static final String EXPECTED_OUTPUTS_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/demo/chios_demo_expected_outputs_stage15d.txt";

	private static final String HELPER_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage15d_demo_pack.sh";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String guideContent   = loadResource(DEMO_GUIDE_RESOURCE);
		String scriptContent  = loadResource(DEMO_SCRIPT_RESOURCE);
		String outputsContent = loadResource(EXPECTED_OUTPUTS_RESOURCE);
		String helperContent  = loadFileContent(HELPER_SCRIPT_PATH);

		testDemoGuideExists(guideContent);
		testDemoScriptExists(scriptContent);
		testExpectedOutputsExists(outputsContent);
		testHelperScriptExists();
		testGuideVpw300StraightLine(guideContent);
		testGuideArcBackend(guideContent);
		testGuideArcGuiWritebackDisabled(guideContent);
		testGuideExternalValidationPending(guideContent);
		testScriptProblemIntroduction(scriptContent);
		testScriptStraightLineWorkflow(scriptContent);
		testScriptArcCapabilityBoundary(scriptContent);
		testScriptSignOffItems(scriptContent);
		testExpectedOutputsGateCount(outputsContent);
		testExpectedOutputsConvention(outputsContent);
		testHelperReferencesExpectedPaths(helperContent);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 15D DEMONSTRATION PACKAGE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Demo guide resource exists and is non-empty ---------------------

	private static void testDemoGuideExists(String content) {
		System.out.println(
				"=== 1. Demo guide resource exists and is non-empty ===");
		checkTrue("demo guide resource loaded (non-null)",
				content != null);
		checkTrue("demo guide resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 2. Demo script resource exists and is non-empty --------------------

	private static void testDemoScriptExists(String content) {
		System.out.println(
				"\n=== 2. Demo script resource exists and is non-empty ===");
		checkTrue("demo script resource loaded (non-null)",
				content != null);
		checkTrue("demo script resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Expected outputs file resource exists and is non-empty ----------

	private static void testExpectedOutputsExists(String content) {
		System.out.println(
				"\n=== 3. Expected outputs file resource exists and is non-empty ===");
		checkTrue("expected outputs resource loaded (non-null)",
				content != null);
		checkTrue("expected outputs resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 4. Demo helper script file exists on disk --------------------------

	private static void testHelperScriptExists() {
		System.out.println(
				"\n=== 4. Demo helper script file exists on disk ===");
		File helperFile = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script exists at " + HELPER_SCRIPT_PATH,
				helperFile.exists() && helperFile.isFile());
	}

	// ---- 5. Demo guide mentions straight-line VPW300 ------------------------

	private static void testGuideVpw300StraightLine(String content) {
		System.out.println(
				"\n=== 5. Demo guide mentions straight-line VPW300 ===");
		checkContains("demo guide contains 'VPW300 straight-line'",
				content, "VPW300 straight-line");
	}

	// ---- 6. Demo guide mentions circular arc backend workflow ---------------

	private static void testGuideArcBackend(String content) {
		System.out.println(
				"\n=== 6. Demo guide mentions circular arc backend workflow ===");
		checkContains("demo guide contains 'circular arc backend'",
				content, "circular arc backend");
	}

	// ---- 7. Demo guide states circular arc GUI writeback is disabled --------

	private static void testGuideArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 7. Demo guide states circular arc GUI writeback is disabled ===");
		checkContains("demo guide contains 'CIRCULAR ARC GUI WRITEBACK: DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
	}

	// ---- 8. Demo guide states external Excel/manual validation pending ------

	private static void testGuideExternalValidationPending(String content) {
		System.out.println(
				"\n=== 8. Demo guide states external Excel/manual validation remains pending ===");
		checkContains("demo guide contains 'external Excel/manual validation'",
				content, "external Excel/manual validation");
		checkContains("demo guide contains 'SEPARATE sign-off item'",
				content, "SEPARATE sign-off item");
	}

	// ---- 9. Demo script includes problem introduction -----------------------

	private static void testScriptProblemIntroduction(String content) {
		System.out.println(
				"\n=== 9. Demo script includes problem introduction ===");
		checkContains("demo script contains 'Introduce the problem'",
				content, "Introduce the problem");
	}

	// ---- 10. Demo script includes straight-line workflow --------------------

	private static void testScriptStraightLineWorkflow(String content) {
		System.out.println(
				"\n=== 10. Demo script includes straight-line workflow ===");
		checkContains("demo script contains 'straight-line VPW300'",
				content, "straight-line VPW300");
	}

	// ---- 11. Demo script includes circular arc capability boundary ----------

	private static void testScriptArcCapabilityBoundary(String content) {
		System.out.println(
				"\n=== 11. Demo script includes circular arc capability boundary ===");
		checkContains("demo script contains 'capability boundary'",
				content, "capability boundary");
	}

	// ---- 12. Demo script includes sign-off items ----------------------------

	private static void testScriptSignOffItems(String content) {
		System.out.println(
				"\n=== 12. Demo script includes sign-off items ===");
		checkContains("demo script contains 'sign-off'",
				content, "sign-off");
		checkContains("demo script contains 'SO-1'",
				content, "SO-1");
		checkContains("demo script contains 'SO-4'",
				content, "SO-4");
	}

	// ---- 13. Expected outputs file contains gate count 47 -------------------

	private static void testExpectedOutputsGateCount(String content) {
		System.out.println(
				"\n=== 13. Expected outputs file contains gate count 47 ===");
		checkContains("expected outputs contains 'GATE_COUNT = 47'",
				content, "GATE_COUNT = 47");
		checkContains("expected outputs contains 'ALL 47 CHIOS GATES PASSED'",
				content, "ALL 47 CHIOS GATES PASSED");
	}

	// ---- 14. Expected outputs file states JAG3D X = Northing and Y = Easting

	private static void testExpectedOutputsConvention(String content) {
		System.out.println(
				"\n=== 14. Expected outputs file states JAG3D X = Northing and Y = Easting ===");
		checkContains("expected outputs contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
		checkContains("expected outputs contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 15. Helper script references expected demo resource paths ----------

	private static void testHelperReferencesExpectedPaths(String content) {
		System.out.println(
				"\n=== 15. Helper script references expected demo resource paths ===");
		checkContains("helper script contains 'STAGE15D_CHIOS_DEMO_GUIDE.md'",
				content, "STAGE15D_CHIOS_DEMO_GUIDE.md");
		checkContains("helper script contains 'STAGE15D_DEMO_SCRIPT.md'",
				content, "STAGE15D_DEMO_SCRIPT.md");
		checkContains("helper script contains 'chios_demo_expected_outputs_stage15d.txt'",
				content, "chios_demo_expected_outputs_stage15d.txt");
	}

	// ---- 16. supportsWriteback(straight) remains true -----------------------

	private static void testStraightLineSupportsWriteback() {
		System.out.println(
				"\n=== 16. ChiosAlignmentCapability.supportsWriteback(straight) remains true ===");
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

	// ---- 17. supportsWriteback(arc) remains false ---------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 17. ChiosAlignmentCapability.supportsWriteback(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15D");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 18. supportsLiveAdjustment(arc) remains false ----------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 18. ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15D");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 19. No production GUI source references arc backend production -----

	private static void testNoGuiSourceReferencesArcBackendProductionService()
			throws IOException {
		System.out.println(
				"\n=== 19. No production GUI source references"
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

	// ---- 20. No implicit VPW300 fallback introduced -------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 20. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc = buildTestArc("ARC_15D_FALLBACK_CHECK");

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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 15D)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 15D)",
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
		InputStream is = ChiosStage15DDemonstrationPackageTest.class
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
}
