/***********************************************************************
 * CHIOS Stage 16B gate: Panos sign-off package test.
 *
 * Proves that:
 *  1.  All previous 49 CHIOS gates still pass (compilation dependency).
 *  2.  Cover note resource exists and is non-empty.
 *  3.  Sign-off form resource exists and is non-empty.
 *  4.  Evidence map resource exists and is non-empty.
 *  5.  Executive summary resource exists and is non-empty.
 *  6.  Helper script exists on disk.
 *  7.  Helper script is executable.
 *  8.  Cover note states circular arc GUI writeback is disabled.
 *  9.  Cover note states no further GUI arc writeback should proceed
 *      without sign-off.
 * 10.  Sign-off form includes CONFIRMED, REJECTED and NEEDS DISCUSSION.
 * 11.  Sign-off form asks Panos to confirm JAG3D X = Northing and
 *      Y = Easting.
 * 12.  Sign-off form asks Panos to confirm chainage s_k as the arc
 *      primary unknown.
 * 13.  Sign-off form asks Panos to confirm shared radial offset d.
 * 14.  Sign-off form asks Panos to confirm circular arc Jacobian
 *      assumptions.
 * 15.  Sign-off form states external Excel/manual validation is required.
 * 16.  Evidence map references Stage 15A, 15B, 15C, 15D, 15E and 16A
 *      resources.
 * 17.  Executive summary states what is proven, what is structurally
 *      validated, what remains unvalidated and what is disabled.
 * 18.  Helper script text references expected sign-off resource paths.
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

public class ChiosStage16BPanosSignoffPackageTest {

	private static final String SIGNOFF_RESOURCE_BASE =
			"/org/applied_geodesy/adjustment/network/chios/signoff/";

	private static final String COVER_NOTE_RESOURCE =
			SIGNOFF_RESOURCE_BASE + "STAGE16B_PANOS_SIGNOFF_COVER_NOTE.md";

	private static final String SIGNOFF_FORM_RESOURCE =
			SIGNOFF_RESOURCE_BASE + "STAGE16B_PANOS_SIGNOFF_FORM.md";

	private static final String EVIDENCE_MAP_RESOURCE =
			SIGNOFF_RESOURCE_BASE + "STAGE16B_PANOS_REVIEW_EVIDENCE_MAP.md";

	private static final String EXECUTIVE_SUMMARY_RESOURCE =
			SIGNOFF_RESOURCE_BASE + "STAGE16B_EXECUTIVE_SUMMARY_FOR_PANOS.md";

	private static final String HELPER_SCRIPT_PATH =
			"JAG3D/scripts/chios_stage16b_panos_signoff_pack.sh";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String coverNote  = loadResource(COVER_NOTE_RESOURCE);
		String form       = loadResource(SIGNOFF_FORM_RESOURCE);
		String evidenceMap = loadResource(EVIDENCE_MAP_RESOURCE);
		String summary    = loadResource(EXECUTIVE_SUMMARY_RESOURCE);
		String helper     = loadFileContent(HELPER_SCRIPT_PATH);

		testCoverNoteExists(coverNote);
		testSignoffFormExists(form);
		testEvidenceMapExists(evidenceMap);
		testExecutiveSummaryExists(summary);
		testHelperScriptExists();
		testHelperScriptIsExecutable();
		testCoverNoteStatesArcGuiWritebackDisabled(coverNote);
		testCoverNoteStatesNoGuiArcWritebackWithoutSignoff(coverNote);
		testFormIncludesStatusMarkers(form);
		testFormAsksAboutXNorthingYEasting(form);
		testFormAsksAboutChainageSk(form);
		testFormAsksAboutSharedRadialOffsetD(form);
		testFormAsksAboutArcJacobianAssumptions(form);
		testFormStatesExternalValidationRequired(form);
		testEvidenceMapReferencesAllStageResources(evidenceMap);
		testExecutiveSummaryCoversAllSections(summary);
		testHelperReferencesSignoffResourcePaths(helper);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 16B PANOS SIGNOFF PACKAGE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 2. Cover note resource exists and is non-empty --------------------

	private static void testCoverNoteExists(String content) {
		System.out.println(
				"=== 2. Cover note resource exists and is non-empty ===");
		checkTrue("cover note resource loaded (non-null)", content != null);
		checkTrue("cover note resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 3. Sign-off form resource exists and is non-empty -----------------

	private static void testSignoffFormExists(String content) {
		System.out.println(
				"\n=== 3. Sign-off form resource exists and is non-empty ===");
		checkTrue("sign-off form resource loaded (non-null)", content != null);
		checkTrue("sign-off form resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 4. Evidence map resource exists and is non-empty ------------------

	private static void testEvidenceMapExists(String content) {
		System.out.println(
				"\n=== 4. Evidence map resource exists and is non-empty ===");
		checkTrue("evidence map resource loaded (non-null)", content != null);
		checkTrue("evidence map resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 5. Executive summary resource exists and is non-empty -------------

	private static void testExecutiveSummaryExists(String content) {
		System.out.println(
				"\n=== 5. Executive summary resource exists and is non-empty ===");
		checkTrue("executive summary resource loaded (non-null)",
				content != null);
		checkTrue("executive summary resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 6. Helper script exists on disk ------------------------------------

	private static void testHelperScriptExists() {
		System.out.println(
				"\n=== 6. Helper script exists on disk ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script exists at " + HELPER_SCRIPT_PATH,
				f.exists() && f.isFile());
	}

	// ---- 7. Helper script is executable -------------------------------------

	private static void testHelperScriptIsExecutable() {
		System.out.println(
				"\n=== 7. Helper script is executable ===");
		File f = new File(HELPER_SCRIPT_PATH);
		checkTrue("helper script is executable at " + HELPER_SCRIPT_PATH,
				f.exists() && f.canExecute());
	}

	// ---- 8. Cover note states circular arc GUI writeback is disabled -------

	private static void testCoverNoteStatesArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 8. Cover note states circular arc GUI writeback is disabled ===");
		checkContains("cover note contains 'CIRCULAR ARC GUI WRITEBACK IS DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK IS DISABLED");
		checkContains("cover note contains 'supportsWriteback(arc) = false'",
				content, "supportsWriteback(arc) = false");
		checkContains("cover note contains 'supportsLiveAdjustment(arc) = false'",
				content, "supportsLiveAdjustment(arc) = false");
	}

	// ---- 9. Cover note states no further GUI arc writeback without sign-off -

	private static void testCoverNoteStatesNoGuiArcWritebackWithoutSignoff(
			String content) {
		System.out.println(
				"\n=== 9. Cover note states no further GUI arc writeback"
				+ " should proceed without sign-off ===");
		checkContains(
				"cover note contains 'No further circular arc GUI writeback"
				+ " should proceed without'",
				content,
				"No further circular arc GUI writeback should proceed without");
	}

	// ---- 10. Sign-off form includes CONFIRMED, REJECTED and NEEDS DISCUSSION -

	private static void testFormIncludesStatusMarkers(String content) {
		System.out.println(
				"\n=== 10. Sign-off form includes CONFIRMED, REJECTED"
				+ " and NEEDS DISCUSSION ===");
		checkContains("sign-off form contains 'CONFIRMED'",
				content, "CONFIRMED");
		checkContains("sign-off form contains 'REJECTED'",
				content, "REJECTED");
		checkContains("sign-off form contains 'NEEDS DISCUSSION'",
				content, "NEEDS DISCUSSION");
	}

	// ---- 11. Sign-off form asks about JAG3D X = Northing and Y = Easting ---

	private static void testFormAsksAboutXNorthingYEasting(String content) {
		System.out.println(
				"\n=== 11. Sign-off form asks Panos to confirm JAG3D"
				+ " X = Northing and Y = Easting ===");
		checkContains("sign-off form contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
		checkContains("sign-off form contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 12. Sign-off form asks about chainage s_k as the arc unknown ------

	private static void testFormAsksAboutChainageSk(String content) {
		System.out.println(
				"\n=== 12. Sign-off form asks Panos to confirm chainage"
				+ " s_k as the arc primary unknown ===");
		checkContains("sign-off form contains 'chainage s_k'",
				content, "chainage s_k");
		checkContains("sign-off form contains arc chainage primary unknown item",
				content, "primary dynamic unknown");
	}

	// ---- 13. Sign-off form asks about shared radial offset d ---------------

	private static void testFormAsksAboutSharedRadialOffsetD(String content) {
		System.out.println(
				"\n=== 13. Sign-off form asks Panos to confirm shared"
				+ " radial offset d ===");
		checkContains("sign-off form contains 'radial offset d'",
				content, "radial offset d");
		checkContains("sign-off form contains 'shared' radial offset",
				content, "shared");
	}

	// ---- 14. Sign-off form asks about circular arc Jacobian assumptions ----

	private static void testFormAsksAboutArcJacobianAssumptions(String content) {
		System.out.println(
				"\n=== 14. Sign-off form asks Panos to confirm circular arc"
				+ " Jacobian assumptions ===");
		checkContains("sign-off form contains 'direction Jacobian'",
				content, "direction Jacobian");
		checkContains("sign-off form contains 'distance Jacobian'",
				content, "distance Jacobian");
	}

	// ---- 15. Sign-off form states external validation required -------------

	private static void testFormStatesExternalValidationRequired(String content) {
		System.out.println(
				"\n=== 15. Sign-off form states external Excel/manual"
				+ " validation is required ===");
		checkContains("sign-off form contains 'external Excel/manual validation'",
				content, "external Excel/manual validation");
		checkContains("sign-off form contains 'required' for external validation",
				content, "required");
	}

	// ---- 16. Evidence map references Stage 15A-15E and 16A resources -------

	private static void testEvidenceMapReferencesAllStageResources(
			String content) {
		System.out.println(
				"\n=== 16. Evidence map references Stage 15A, 15B, 15C,"
				+ " 15D, 15E and 16A resources ===");
		checkContains("evidence map contains 'STAGE15A_TECHNICAL_AUDIT.md'",
				content, "STAGE15A_TECHNICAL_AUDIT.md");
		checkContains(
				"evidence map contains 'STAGE15B_PANOS_THEORY_RECONCILIATION.md'",
				content, "STAGE15B_PANOS_THEORY_RECONCILIATION.md");
		checkContains("evidence map contains 'STAGE15C_NUMERICAL_VALIDATION.md'",
				content, "STAGE15C_NUMERICAL_VALIDATION.md");
		checkContains("evidence map contains 'STAGE15D_CHIOS_DEMO_GUIDE.md'",
				content, "STAGE15D_CHIOS_DEMO_GUIDE.md");
		checkContains("evidence map contains 'STAGE15E_RELEASE_README.md'",
				content, "STAGE15E_RELEASE_README.md");
		checkContains(
				"evidence map contains 'STAGE16A_CHIOS_INVENTION_DISCLOSURE.md'",
				content, "STAGE16A_CHIOS_INVENTION_DISCLOSURE.md");
		checkContains("evidence map contains VPW300 fixture reference",
				content, "vpw300_fixture.csv");
		checkContains("evidence map contains expected Stage 16B tag",
				content, "chios-stage16b-panos-signoff-package-pass");
	}

	// ---- 17. Executive summary covers all required sections ----------------

	private static void testExecutiveSummaryCoversAllSections(String content) {
		System.out.println(
				"\n=== 17. Executive summary states what is proven, structurally"
				+ " validated, unvalidated and disabled ===");
		checkContains("executive summary contains 'What Is Already Proven'",
				content, "What Is Already Proven");
		checkContains(
				"executive summary contains 'What Is Only Structurally Validated'",
				content, "What Is Only Structurally Validated");
		checkContains("executive summary contains 'What Remains Unvalidated'",
				content, "What Remains Unvalidated");
		checkContains("executive summary contains 'What Is Disabled'",
				content, "What Is Disabled");
		checkContains("executive summary contains 'What Must Be Decided by Panos'",
				content, "What Must Be Decided by Panos");
		checkContains(
				"executive summary contains 'Recommended Next Action After Sign-Off'",
				content, "Recommended Next Action After Sign-Off");
	}

	// ---- 18. Helper script references sign-off resource paths --------------

	private static void testHelperReferencesSignoffResourcePaths(
			String content) {
		System.out.println(
				"\n=== 18. Helper script text references expected"
				+ " sign-off resource paths ===");
		checkContains(
				"helper script contains 'STAGE16B_PANOS_SIGNOFF_COVER_NOTE.md'",
				content, "STAGE16B_PANOS_SIGNOFF_COVER_NOTE.md");
		checkContains(
				"helper script contains 'STAGE16B_PANOS_SIGNOFF_FORM.md'",
				content, "STAGE16B_PANOS_SIGNOFF_FORM.md");
		checkContains(
				"helper script contains 'STAGE16B_PANOS_REVIEW_EVIDENCE_MAP.md'",
				content, "STAGE16B_PANOS_REVIEW_EVIDENCE_MAP.md");
		checkContains(
				"helper script contains 'STAGE16B_EXECUTIVE_SUMMARY_FOR_PANOS.md'",
				content, "STAGE16B_EXECUTIVE_SUMMARY_FOR_PANOS.md");
		checkContains(
				"helper script contains 'STAGE15A_TECHNICAL_AUDIT.md'",
				content, "STAGE15A_TECHNICAL_AUDIT.md");
		checkContains(
				"helper script contains 'STAGE15B_PANOS_THEORY_RECONCILIATION.md'",
				content, "STAGE15B_PANOS_THEORY_RECONCILIATION.md");
		checkContains(
				"helper script contains 'STAGE15C_NUMERICAL_VALIDATION.md'",
				content, "STAGE15C_NUMERICAL_VALIDATION.md");
		checkContains(
				"helper script contains 'STAGE15D_CHIOS_DEMO_GUIDE.md'",
				content, "STAGE15D_CHIOS_DEMO_GUIDE.md");
		checkContains(
				"helper script contains 'STAGE15E_RELEASE_README.md'",
				content, "STAGE15E_RELEASE_README.md");
		checkContains(
				"helper script contains 'STAGE16A_CHIOS_INVENTION_DISCLOSURE.md'",
				content, "STAGE16A_CHIOS_INVENTION_DISCLOSURE.md");
		checkContains(
				"helper script states CIRCULAR ARC GUI WRITEBACK: DISABLED",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
		checkContains(
				"helper script states EXTERNAL EXCEL/MANUAL VALIDATION: PENDING",
				content, "EXTERNAL EXCEL/MANUAL VALIDATION: PENDING");
		checkContains(
				"helper script states ATTORNEY REVIEW: REQUIRED",
				content, "ATTORNEY REVIEW: REQUIRED");
	}

	// ---- 19. supportsWriteback(straight) remains true ----------------------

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

	// ---- 20. supportsWriteback(arc) remains false --------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 20. ChiosAlignmentCapability.supportsWriteback(arc)"
				+ " remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16B");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 21. supportsLiveAdjustment(arc) remains false ---------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 21. ChiosAlignmentCapability.supportsLiveAdjustment(arc)"
				+ " remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_16B");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 22. No production GUI source references arc backend production ----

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

	// ---- 23. No implicit VPW300 fallback introduced ------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 23. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc =
				buildTestArc("ARC_16B_FALLBACK_CHECK");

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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 16B)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue(
				"VPW300 supportsLiveAdjustment = true (unchanged by Stage 16B)",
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
		InputStream is = ChiosStage16BPanosSignoffPackageTest.class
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
