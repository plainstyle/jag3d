/***********************************************************************
 * CHIOS Stage 15E gate: build and release packaging test.
 *
 * Proves that:
 *  1.  Release README resource exists and is non-empty.
 *  2.  Release manifest resource exists and is non-empty.
 *  3.  Release helper script exists on disk.
 *  4.  Release helper script is executable.
 *  5.  Smoke-test script exists on disk.
 *  6.  Smoke-test script is executable.
 *  7.  Release README mentions JavaFX.
 *  8.  Release README mentions the full gate command.
 *  9.  Release README states circular arc GUI writeback is disabled.
 * 10.  Release README states external Excel/manual validation remains pending.
 * 11.  Release README states this is not yet a generic SaaS or universal
 *      viaduct product.
 * 12.  Release manifest contains expected gate count 48.
 * 13.  Release manifest contains JAG3D X = Northing.
 * 14.  Release manifest contains JAG3D Y = Easting.
 * 15.  Release manifest lists Stage 15A, 15B, 15C and 15D resource paths.
 * 16.  Release helper script text references expected release resource paths.
 * 17.  Smoke-test script text references Java version print.
 * 18.  Smoke-test script text references JavaFX path.
 * 19.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 20.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 21.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 22.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 23.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage15EBuildReleasePackagingTest {

	private static final String README_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/release/STAGE15E_RELEASE_README.md";

	private static final String MANIFEST_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/release/chios_release_manifest_stage15e.txt";

	private static final String HELPER_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage15e_release_pack.sh";

	private static final String SMOKE_TEST_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage15e_smoke_test.sh";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String readmeContent   = loadResource(README_RESOURCE);
		String manifestContent = loadResource(MANIFEST_RESOURCE);
		String helperContent   = loadFileContent(HELPER_SCRIPT_PATH);
		String smokeContent    = loadFileContent(SMOKE_TEST_SCRIPT_PATH);

		testReadmeExists(readmeContent);
		testManifestExists(manifestContent);
		testHelperScriptExists();
		testHelperScriptIsExecutable();
		testSmokeTestScriptExists();
		testSmokeTestScriptIsExecutable();
		testReadmeMentionsJavaFX(readmeContent);
		testReadmeMentionsFullGateCommand(readmeContent);
		testReadmeStatesArcGuiWritebackDisabled(readmeContent);
		testReadmeStatesExternalValidationPending(readmeContent);
		testReadmeStatesNotGenericSaaS(readmeContent);
		testManifestContainsGateCount48(manifestContent);
		testManifestContainsXNorthing(manifestContent);
		testManifestContainsYEasting(manifestContent);
		testManifestListsStage15Resources(manifestContent);
		testHelperReferencesReleaseResourcePaths(helperContent);
		testSmokeTestReferencesJavaVersion(smokeContent);
		testSmokeTestReferencesJavaFXPath(smokeContent);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 15E BUILD RELEASE PACKAGING GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Release README resource exists and is non-empty -----------------

	private static void testReadmeExists(String content) {
		System.out.println(
				"=== 1. Release README resource exists and is non-empty ===");
		checkTrue("release README resource loaded (non-null)",
				content != null);
		checkTrue("release README resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 2. Release manifest resource exists and is non-empty ---------------

	private static void testManifestExists(String content) {
		System.out.println(
				"\n=== 2. Release manifest resource exists and is non-empty ===");
		checkTrue("release manifest resource loaded (non-null)",
				content != null);
		checkTrue("release manifest resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Release helper script exists on disk ----------------------------

	private static void testHelperScriptExists() {
		System.out.println(
				"\n=== 3. Release helper script exists on disk ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script exists at " + HELPER_SCRIPT_PATH,
				f.exists() && f.isFile());
	}

	// ---- 4. Release helper script is executable -----------------------------

	private static void testHelperScriptIsExecutable() {
		System.out.println(
				"\n=== 4. Release helper script is executable ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script is executable at " + HELPER_SCRIPT_PATH,
				f.exists() && f.canExecute());
	}

	// ---- 5. Smoke-test script exists on disk --------------------------------

	private static void testSmokeTestScriptExists() {
		System.out.println(
				"\n=== 5. Smoke-test script exists on disk ===");
		File f = new File(SMOKE_TEST_SCRIPT_PATH);
		checkTrue("smoke-test script exists at " + SMOKE_TEST_SCRIPT_PATH,
				f.exists() && f.isFile());
	}

	// ---- 6. Smoke-test script is executable ---------------------------------

	private static void testSmokeTestScriptIsExecutable() {
		System.out.println(
				"\n=== 6. Smoke-test script is executable ===");
		File f = new File(SMOKE_TEST_SCRIPT_PATH);
		checkTrue("smoke-test script is executable at " + SMOKE_TEST_SCRIPT_PATH,
				f.exists() && f.canExecute());
	}

	// ---- 7. Release README mentions JavaFX ----------------------------------

	private static void testReadmeMentionsJavaFX(String content) {
		System.out.println(
				"\n=== 7. Release README mentions JavaFX ===");
		checkContains("release README contains 'JavaFX'",
				content, "JavaFX");
	}

	// ---- 8. Release README mentions the full gate command -------------------

	private static void testReadmeMentionsFullGateCommand(String content) {
		System.out.println(
				"\n=== 8. Release README mentions the full gate command ===");
		checkContains("release README contains 'run_chios_stage15e_all_gates.sh'",
				content, "run_chios_stage15e_all_gates.sh");
	}

	// ---- 9. Release README states circular arc GUI writeback is disabled ----

	private static void testReadmeStatesArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 9. Release README states circular arc GUI writeback is disabled ===");
		checkContains("release README contains 'CIRCULAR ARC GUI WRITEBACK: DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
	}

	// ---- 10. Release README states external Excel/manual validation pending -

	private static void testReadmeStatesExternalValidationPending(String content) {
		System.out.println(
				"\n=== 10. Release README states external Excel/manual validation remains pending ===");
		checkContains("release README contains 'external Excel/manual validation'",
				content, "external Excel/manual validation");
		checkContains("release README contains 'SEPARATE sign-off item'",
				content, "SEPARATE sign-off item");
	}

	// ---- 11. Release README states not yet a generic SaaS ------------------

	private static void testReadmeStatesNotGenericSaaS(String content) {
		System.out.println(
				"\n=== 11. Release README states not yet a generic SaaS or universal viaduct product ===");
		checkContains("release README contains 'not yet a generic SaaS'",
				content, "not yet a generic SaaS");
	}

	// ---- 12. Release manifest contains expected gate count 48 ---------------

	private static void testManifestContainsGateCount48(String content) {
		System.out.println(
				"\n=== 12. Release manifest contains expected gate count 48 ===");
		checkContains("release manifest contains 'GATE_COUNT      = 48'",
				content, "GATE_COUNT      = 48");
		checkContains("release manifest contains 'ALL 48 CHIOS GATES PASSED'",
				content, "ALL 48 CHIOS GATES PASSED");
	}

	// ---- 13. Release manifest contains JAG3D X = Northing ------------------

	private static void testManifestContainsXNorthing(String content) {
		System.out.println(
				"\n=== 13. Release manifest contains JAG3D X = Northing ===");
		checkContains("release manifest contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
	}

	// ---- 14. Release manifest contains JAG3D Y = Easting ------------------

	private static void testManifestContainsYEasting(String content) {
		System.out.println(
				"\n=== 14. Release manifest contains JAG3D Y = Easting ===");
		checkContains("release manifest contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 15. Release manifest lists Stage 15A, 15B, 15C and 15D paths ------

	private static void testManifestListsStage15Resources(String content) {
		System.out.println(
				"\n=== 15. Release manifest lists Stage 15A, 15B, 15C and 15D resource paths ===");
		checkContains("manifest contains 'STAGE15A_TECHNICAL_AUDIT.md'",
				content, "STAGE15A_TECHNICAL_AUDIT.md");
		checkContains("manifest contains 'STAGE15B_PANOS_THEORY_RECONCILIATION.md'",
				content, "STAGE15B_PANOS_THEORY_RECONCILIATION.md");
		checkContains("manifest contains 'STAGE15C_NUMERICAL_VALIDATION.md'",
				content, "STAGE15C_NUMERICAL_VALIDATION.md");
		checkContains("manifest contains 'STAGE15D_CHIOS_DEMO_GUIDE.md'",
				content, "STAGE15D_CHIOS_DEMO_GUIDE.md");
	}

	// ---- 16. Helper script text references expected release resource paths --

	private static void testHelperReferencesReleaseResourcePaths(String content) {
		System.out.println(
				"\n=== 16. Release helper script text references expected release resource paths ===");
		checkContains("helper script contains 'STAGE15E_RELEASE_README.md'",
				content, "STAGE15E_RELEASE_README.md");
		checkContains("helper script contains 'chios_release_manifest_stage15e.txt'",
				content, "chios_release_manifest_stage15e.txt");
	}

	// ---- 17. Smoke-test script text references Java version print -----------

	private static void testSmokeTestReferencesJavaVersion(String content) {
		System.out.println(
				"\n=== 17. Smoke-test script text references Java version print ===");
		checkContains("smoke-test script contains 'java -version'",
				content, "java -version");
	}

	// ---- 18. Smoke-test script text references JavaFX path ------------------

	private static void testSmokeTestReferencesJavaFXPath(String content) {
		System.out.println(
				"\n=== 18. Smoke-test script text references JavaFX path ===");
		checkContains("smoke-test script contains 'JAVAFX_LIB'",
				content, "JAVAFX_LIB");
	}

	// ---- 19. supportsWriteback(straight) remains true -----------------------

	private static void testStraightLineSupportsWriteback() {
		System.out.println(
				"\n=== 19. ChiosAlignmentCapability.supportsWriteback(straight) remains true ===");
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

	// ---- 20. supportsWriteback(arc) remains false ---------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 20. ChiosAlignmentCapability.supportsWriteback(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15E");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 21. supportsLiveAdjustment(arc) remains false ----------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 21. ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15E");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 22. No production GUI source references arc backend production -----

	private static void testNoGuiSourceReferencesArcBackendProductionService()
			throws IOException {
		System.out.println(
				"\n=== 22. No production GUI source references"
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

	// ---- 23. No implicit VPW300 fallback introduced -------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 23. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc = buildTestArc("ARC_15E_FALLBACK_CHECK");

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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 15E)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 15E)",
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
		InputStream is = ChiosStage15EBuildReleasePackagingTest.class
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
