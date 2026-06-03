/***********************************************************************
 * CHIOS Stage 16A gate: IP disclosure pack test.
 *
 * Proves that:
 *  1.  Invention disclosure report resource exists and is non-empty.
 *  2.  Code feature summary resource exists and is non-empty.
 *  3.  Disclosure evidence index resource exists and is non-empty.
 *  4.  Attorney questions checklist resource exists and is non-empty.
 *  5.  IP helper script exists on disk.
 *  6.  IP helper script is executable.
 *  7.  Invention disclosure states it is not legal advice.
 *  8.  Invention disclosure mentions straight-line VPW300.
 *  9.  Invention disclosure mentions circular arc backend.
 * 10.  Invention disclosure mentions JAG3D X = Northing and Y = Easting.
 * 11.  Invention disclosure mentions validation evidence.
 * 12.  Invention disclosure mentions prior disclosure timeline.
 * 13.  Invention disclosure mentions attorney review.
 * 14.  Code feature summary contains current gate count 49.
 * 15.  Evidence index references Stage 15A, 15B, 15C, 15D and 15E resources.
 * 16.  Attorney checklist asks about patentability, ownership, prior
 *      disclosure and trade secrets.
 * 17.  IP helper script text references expected IP resource paths.
 * 18.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 19.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 20.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 21.  No production GUI source calls
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 22.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage16AIpDisclosurePackTest {

	private static final String IP_RESOURCE_BASE =
			"/org/applied_geodesy/adjustment/network/chios/ip/";

	private static final String DISCLOSURE_RESOURCE =
			IP_RESOURCE_BASE + "STAGE16A_CHIOS_INVENTION_DISCLOSURE.md";

	private static final String FEATURE_SUMMARY_RESOURCE =
			IP_RESOURCE_BASE + "STAGE16A_CODE_FEATURE_SUMMARY.md";

	private static final String EVIDENCE_INDEX_RESOURCE =
			IP_RESOURCE_BASE + "STAGE16A_DISCLOSURE_EVIDENCE_INDEX.md";

	private static final String ATTORNEY_QUESTIONS_RESOURCE =
			IP_RESOURCE_BASE + "STAGE16A_PATENT_ATTORNEY_QUESTIONS.md";

	private static final String HELPER_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage16a_ip_disclosure_pack.sh";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String disclosure = loadResource(DISCLOSURE_RESOURCE);
		String feature    = loadResource(FEATURE_SUMMARY_RESOURCE);
		String evidence   = loadResource(EVIDENCE_INDEX_RESOURCE);
		String attorney   = loadResource(ATTORNEY_QUESTIONS_RESOURCE);
		String helper     = loadFileContent(HELPER_SCRIPT_PATH);

		testDisclosureExists(disclosure);
		testFeatureSummaryExists(feature);
		testEvidenceIndexExists(evidence);
		testAttorneyQuestionsExists(attorney);
		testHelperScriptExists();
		testHelperScriptIsExecutable();
		testDisclosureStatesNotLegalAdvice(disclosure);
		testDisclosureMentionsStraightLineVpw300(disclosure);
		testDisclosureMentionsCircularArcBackend(disclosure);
		testDisclosureMentionsXNorthingYEasting(disclosure);
		testDisclosureMentionsValidationEvidence(disclosure);
		testDisclosureMentionsPriorDisclosureTimeline(disclosure);
		testDisclosureMentionsAttorneyReview(disclosure);
		testFeatureSummaryContainsGateCount49(feature);
		testEvidenceIndexReferencesStage15Resources(evidence);
		testAttorneyChecklistAsksKeyQuestions(attorney);
		testHelperReferencesIpResourcePaths(helper);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 16A IP DISCLOSURE PACK GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Invention disclosure resource exists and is non-empty -----------

	private static void testDisclosureExists(String content) {
		System.out.println(
				"=== 1. Invention disclosure resource exists and is non-empty ===");
		checkTrue("invention disclosure resource loaded (non-null)",
				content != null);
		checkTrue("invention disclosure resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 2. Code feature summary resource exists and is non-empty -----------

	private static void testFeatureSummaryExists(String content) {
		System.out.println(
				"\n=== 2. Code feature summary resource exists and is non-empty ===");
		checkTrue("code feature summary resource loaded (non-null)",
				content != null);
		checkTrue("code feature summary resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Disclosure evidence index resource exists and is non-empty ------

	private static void testEvidenceIndexExists(String content) {
		System.out.println(
				"\n=== 3. Disclosure evidence index resource exists and is non-empty ===");
		checkTrue("disclosure evidence index resource loaded (non-null)",
				content != null);
		checkTrue("disclosure evidence index resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 4. Attorney questions checklist resource exists and is non-empty ---

	private static void testAttorneyQuestionsExists(String content) {
		System.out.println(
				"\n=== 4. Attorney questions checklist resource exists and is non-empty ===");
		checkTrue("attorney questions checklist resource loaded (non-null)",
				content != null);
		checkTrue("attorney questions checklist resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 5. IP helper script exists on disk ---------------------------------

	private static void testHelperScriptExists() {
		System.out.println(
				"\n=== 5. IP helper script exists on disk ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script exists at " + HELPER_SCRIPT_PATH,
				f.exists() && f.isFile());
	}

	// ---- 6. IP helper script is executable ----------------------------------

	private static void testHelperScriptIsExecutable() {
		System.out.println(
				"\n=== 6. IP helper script is executable ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script is executable at " + HELPER_SCRIPT_PATH,
				f.exists() && f.canExecute());
	}

	// ---- 7. Invention disclosure states it is not legal advice --------------

	private static void testDisclosureStatesNotLegalAdvice(String content) {
		System.out.println(
				"\n=== 7. Invention disclosure states it is not legal advice ===");
		checkContains("invention disclosure contains 'not legal advice'",
				content, "not legal advice");
	}

	// ---- 8. Invention disclosure mentions straight-line VPW300 --------------

	private static void testDisclosureMentionsStraightLineVpw300(String content) {
		System.out.println(
				"\n=== 8. Invention disclosure mentions straight-line VPW300 ===");
		checkContains("invention disclosure contains 'straight-line VPW300'",
				content, "straight-line VPW300");
	}

	// ---- 9. Invention disclosure mentions circular arc backend --------------

	private static void testDisclosureMentionsCircularArcBackend(String content) {
		System.out.println(
				"\n=== 9. Invention disclosure mentions circular arc backend ===");
		checkContains("invention disclosure contains 'circular arc backend'",
				content, "circular arc backend");
	}

	// ---- 10. Invention disclosure mentions X = Northing and Y = Easting -----

	private static void testDisclosureMentionsXNorthingYEasting(String content) {
		System.out.println(
				"\n=== 10. Invention disclosure mentions JAG3D X = Northing and Y = Easting ===");
		checkContains("invention disclosure contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
		checkContains("invention disclosure contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 11. Invention disclosure mentions validation evidence --------------

	private static void testDisclosureMentionsValidationEvidence(String content) {
		System.out.println(
				"\n=== 11. Invention disclosure mentions validation evidence ===");
		checkContains("invention disclosure contains 'validation evidence'",
				content, "validation evidence");
	}

	// ---- 12. Invention disclosure mentions prior disclosure timeline --------

	private static void testDisclosureMentionsPriorDisclosureTimeline(String content) {
		System.out.println(
				"\n=== 12. Invention disclosure mentions prior disclosure timeline ===");
		checkContains("invention disclosure contains 'Prior Disclosure'",
				content, "Prior Disclosure");
		checkContains("invention disclosure contains 'timeline'",
				content, "timeline");
	}

	// ---- 13. Invention disclosure mentions attorney review ------------------

	private static void testDisclosureMentionsAttorneyReview(String content) {
		System.out.println(
				"\n=== 13. Invention disclosure mentions attorney review ===");
		checkContains("invention disclosure contains 'attorney review'",
				content, "attorney review");
	}

	// ---- 14. Code feature summary contains current gate count 49 ------------

	private static void testFeatureSummaryContainsGateCount49(String content) {
		System.out.println(
				"\n=== 14. Code feature summary contains current gate count 49 ===");
		checkContains("code feature summary contains 'GATE_COUNT = 49'",
				content, "GATE_COUNT = 49");
		checkContains("code feature summary contains 'ALL 49 CHIOS GATES PASSED'",
				content, "ALL 49 CHIOS GATES PASSED");
	}

	// ---- 15. Evidence index references Stage 15A-15E resources --------------

	private static void testEvidenceIndexReferencesStage15Resources(String content) {
		System.out.println(
				"\n=== 15. Evidence index references Stage 15A, 15B, 15C, 15D and 15E resources ===");
		checkContains("evidence index contains 'STAGE15A_TECHNICAL_AUDIT.md'",
				content, "STAGE15A_TECHNICAL_AUDIT.md");
		checkContains("evidence index contains 'STAGE15B_PANOS_THEORY_RECONCILIATION.md'",
				content, "STAGE15B_PANOS_THEORY_RECONCILIATION.md");
		checkContains("evidence index contains 'STAGE15C_NUMERICAL_VALIDATION.md'",
				content, "STAGE15C_NUMERICAL_VALIDATION.md");
		checkContains("evidence index contains 'STAGE15D_CHIOS_DEMO_GUIDE.md'",
				content, "STAGE15D_CHIOS_DEMO_GUIDE.md");
		checkContains("evidence index contains 'STAGE15E_RELEASE_README.md'",
				content, "STAGE15E_RELEASE_README.md");
	}

	// ---- 16. Attorney checklist asks key questions --------------------------

	private static void testAttorneyChecklistAsksKeyQuestions(String content) {
		System.out.println(
				"\n=== 16. Attorney checklist asks about patentability, ownership,"
				+ " prior disclosure and trade secrets ===");
		checkContains("attorney checklist contains 'Patentability'",
				content, "Patentability");
		checkContains("attorney checklist contains 'Ownership'",
				content, "Ownership");
		checkContains("attorney checklist contains 'Prior Disclosure'",
				content, "Prior Disclosure");
		checkContains("attorney checklist contains 'Trade Secret'",
				content, "Trade Secret");
	}

	// ---- 17. Helper script text references expected IP resource paths -------

	private static void testHelperReferencesIpResourcePaths(String content) {
		System.out.println(
				"\n=== 17. IP helper script text references expected IP resource paths ===");
		checkContains("helper script contains 'STAGE16A_CHIOS_INVENTION_DISCLOSURE.md'",
				content, "STAGE16A_CHIOS_INVENTION_DISCLOSURE.md");
		checkContains("helper script contains 'STAGE16A_CODE_FEATURE_SUMMARY.md'",
				content, "STAGE16A_CODE_FEATURE_SUMMARY.md");
		checkContains("helper script contains 'STAGE16A_DISCLOSURE_EVIDENCE_INDEX.md'",
				content, "STAGE16A_DISCLOSURE_EVIDENCE_INDEX.md");
		checkContains("helper script contains 'STAGE16A_PATENT_ATTORNEY_QUESTIONS.md'",
				content, "STAGE16A_PATENT_ATTORNEY_QUESTIONS.md");
	}

	// ---- 18. supportsWriteback(straight) remains true -----------------------

	private static void testStraightLineSupportsWriteback() {
		System.out.println(
				"\n=== 18. ChiosAlignmentCapability.supportsWriteback(straight) remains true ===");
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

	// ---- 19. supportsWriteback(arc) remains false ---------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 19. ChiosAlignmentCapability.supportsWriteback(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16A");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 20. supportsLiveAdjustment(arc) remains false ----------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 20. ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16A");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 21. No production GUI source references arc backend production -----

	private static void testNoGuiSourceReferencesArcBackendProductionService()
			throws IOException {
		System.out.println(
				"\n=== 21. No production GUI source references"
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

	// ---- 22. No implicit VPW300 fallback introduced -------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 22. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc = buildTestArc("ARC_16A_FALLBACK_CHECK");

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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 16A)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 16A)",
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
		InputStream is = ChiosStage16AIpDisclosurePackTest.class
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
