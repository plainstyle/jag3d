/***********************************************************************
 * CHIOS Stage 15A gate: technical audit freeze test.
 *
 * Proves that:
 *  1.  Audit report resource exists and is non-empty.
 *  2.  Capability matrix resource exists and is non-empty.
 *  3.  Audit report states straight-line production writeback is supported.
 *  4.  Audit report states circular arc backend production writeback
 *      requires explicit guard.
 *  5.  Audit report states circular arc GUI writeback is disabled.
 *  6.  Audit report states clothoid is not implemented.
 *  7.  Audit report states equation alignment is not implemented.
 *  8.  Audit report states JAG3D X = Northing.
 *  9.  Audit report states JAG3D Y = Easting.
 * 10.  Capability matrix states circular arc GUI writeback is disabled.
 * 11.  Capability matrix states circular arc backend production writeback
 *      requires explicit guard.
 * 12.  Capability matrix states clothoid is not implemented.
 * 13.  Capability matrix states equation alignment is not implemented.
 * 14.  Capability matrix states implicit VPW300 fallback is prohibited.
 * 15.  ChiosAlignmentCapability.supportsWriteback(straight) remains true.
 * 16.  ChiosAlignmentCapability.supportsWriteback(arc) remains false.
 * 17.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false.
 * 18.  No production GUI source references
 *      ChiosCircularArcBackendProductionWorkflowService.
 * 19.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class ChiosStage15ATechnicalAuditFreezeTest {

	private static final String AUDIT_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/audit/STAGE15A_TECHNICAL_AUDIT.md";

	private static final String MATRIX_RESOURCE =
			"/org/applied_geodesy/adjustment/network/chios/audit/chios_capability_matrix_stage15a.txt";

	private static final String GUI_SERVICE_SRC =
			"JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosGuiWorkflowService.java";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		String auditContent = loadResource(AUDIT_RESOURCE);
		String matrixContent = loadResource(MATRIX_RESOURCE);

		testAuditReportExists(auditContent);
		testCapabilityMatrixExists(matrixContent);
		testAuditReportStraightLineWritebackSupported(auditContent);
		testAuditReportArcBackendGuardRequired(auditContent);
		testAuditReportArcGuiWritebackDisabled(auditContent);
		testAuditReportClothoidNotImplemented(auditContent);
		testAuditReportEquationAlignmentNotImplemented(auditContent);
		testAuditReportJag3dXNorthing(auditContent);
		testAuditReportJag3dYEasting(auditContent);
		testMatrixArcGuiWritebackDisabled(matrixContent);
		testMatrixArcBackendGuardRequired(matrixContent);
		testMatrixClothoidNotImplemented(matrixContent);
		testMatrixEquationAlignmentNotImplemented(matrixContent);
		testMatrixImplicitVpw300FallbackProhibited(matrixContent);
		testStraightLineSupportsWriteback();
		testArcDoesNotSupportWriteback();
		testArcDoesNotSupportLiveAdjustment();
		testNoGuiSourceReferencesArcBackendProductionService();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS STAGE 15A TECHNICAL AUDIT FREEZE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Audit report resource exists and is non-empty -------------------

	private static void testAuditReportExists(String content) {
		System.out.println("=== 1. Audit report resource exists and is non-empty ===");
		checkTrue("audit report resource loaded (non-null)",
				content != null);
		checkTrue("audit report resource is non-empty",
				content != null && content.length() > 100);
	}

	// ---- 2. Capability matrix resource exists and is non-empty --------------

	private static void testCapabilityMatrixExists(String content) {
		System.out.println(
				"\n=== 2. Capability matrix resource exists and is non-empty ===");
		checkTrue("capability matrix resource loaded (non-null)",
				content != null);
		checkTrue("capability matrix resource is non-empty",
				content != null && content.length() > 50);
	}

	// ---- 3. Audit report: straight-line production writeback supported ------

	private static void testAuditReportStraightLineWritebackSupported(
			String content) {
		System.out.println(
				"\n=== 3. Audit report states straight-line production writeback supported ===");
		checkContains("audit report contains 'STRAIGHT-LINE PRODUCTION WRITEBACK: SUPPORTED'",
				content, "STRAIGHT-LINE PRODUCTION WRITEBACK: SUPPORTED");
	}

	// ---- 4. Audit report: arc backend production writeback requires guard ---

	private static void testAuditReportArcBackendGuardRequired(String content) {
		System.out.println(
				"\n=== 4. Audit report states circular arc backend production writeback"
				+ " requires explicit guard ===");
		checkContains(
				"audit report contains "
				+ "'CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD'",
				content,
				"CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD");
	}

	// ---- 5. Audit report: arc GUI writeback disabled ------------------------

	private static void testAuditReportArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 5. Audit report states circular arc GUI writeback is disabled ===");
		checkContains("audit report contains 'CIRCULAR ARC GUI WRITEBACK: DISABLED'",
				content, "CIRCULAR ARC GUI WRITEBACK: DISABLED");
	}

	// ---- 6. Audit report: clothoid not implemented --------------------------

	private static void testAuditReportClothoidNotImplemented(String content) {
		System.out.println(
				"\n=== 6. Audit report states clothoid is not implemented ===");
		checkContains("audit report contains 'CLOTHOID: NOT IMPLEMENTED'",
				content, "CLOTHOID: NOT IMPLEMENTED");
	}

	// ---- 7. Audit report: equation alignment not implemented ----------------

	private static void testAuditReportEquationAlignmentNotImplemented(
			String content) {
		System.out.println(
				"\n=== 7. Audit report states equation alignment is not implemented ===");
		checkContains("audit report contains 'EQUATION ALIGNMENT: NOT IMPLEMENTED'",
				content, "EQUATION ALIGNMENT: NOT IMPLEMENTED");
	}

	// ---- 8. Audit report: JAG3D X = Northing --------------------------------

	private static void testAuditReportJag3dXNorthing(String content) {
		System.out.println(
				"\n=== 8. Audit report states JAG3D X = Northing ===");
		checkContains("audit report contains 'JAG3D X = Northing'",
				content, "JAG3D X = Northing");
	}

	// ---- 9. Audit report: JAG3D Y = Easting --------------------------------

	private static void testAuditReportJag3dYEasting(String content) {
		System.out.println(
				"\n=== 9. Audit report states JAG3D Y = Easting ===");
		checkContains("audit report contains 'JAG3D Y = Easting'",
				content, "JAG3D Y = Easting");
	}

	// ---- 10. Capability matrix: arc GUI writeback disabled ------------------

	private static void testMatrixArcGuiWritebackDisabled(String content) {
		System.out.println(
				"\n=== 10. Capability matrix states circular arc GUI writeback is disabled ===");
		checkContains(
				"matrix contains 'CAPABILITY: circular-arc GUI writeback = DISABLED'",
				content, "CAPABILITY: circular-arc GUI writeback = DISABLED");
	}

	// ---- 11. Capability matrix: arc backend production writeback guard ------

	private static void testMatrixArcBackendGuardRequired(String content) {
		System.out.println(
				"\n=== 11. Capability matrix states circular arc backend production writeback"
				+ " requires explicit guard ===");
		checkContains(
				"matrix contains 'CAPABILITY: circular-arc backend production writeback"
				+ " = REQUIRES_EXPLICIT_GUARD'",
				content,
				"CAPABILITY: circular-arc backend production writeback = REQUIRES_EXPLICIT_GUARD");
	}

	// ---- 12. Capability matrix: clothoid not implemented --------------------

	private static void testMatrixClothoidNotImplemented(String content) {
		System.out.println(
				"\n=== 12. Capability matrix states clothoid is not implemented ===");
		checkContains("matrix contains 'CAPABILITY: clothoid = NOT_IMPLEMENTED'",
				content, "CAPABILITY: clothoid = NOT_IMPLEMENTED");
	}

	// ---- 13. Capability matrix: equation alignment not implemented ----------

	private static void testMatrixEquationAlignmentNotImplemented(String content) {
		System.out.println(
				"\n=== 13. Capability matrix states equation alignment is not implemented ===");
		checkContains(
				"matrix contains 'CAPABILITY: equation alignment = NOT_IMPLEMENTED'",
				content, "CAPABILITY: equation alignment = NOT_IMPLEMENTED");
	}

	// ---- 14. Capability matrix: implicit VPW300 fallback prohibited ---------

	private static void testMatrixImplicitVpw300FallbackProhibited(String content) {
		System.out.println(
				"\n=== 14. Capability matrix states implicit VPW300 fallback is prohibited ===");
		checkContains(
				"matrix contains 'CAPABILITY: implicit VPW300 fallback = PROHIBITED'",
				content, "CAPABILITY: implicit VPW300 fallback = PROHIBITED");
	}

	// ---- 15. supportsWriteback(straight) remains true -----------------------

	private static void testStraightLineSupportsWriteback() {
		System.out.println(
				"\n=== 15. ChiosAlignmentCapability.supportsWriteback(straight) remains true ===");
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

	// ---- 16. supportsWriteback(arc) remains false ---------------------------

	private static void testArcDoesNotSupportWriteback() {
		System.out.println(
				"\n=== 16. ChiosAlignmentCapability.supportsWriteback(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15A");
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
	}

	// ---- 17. supportsLiveAdjustment(arc) remains false ----------------------

	private static void testArcDoesNotSupportLiveAdjustment() {
		System.out.println(
				"\n=== 17. ChiosAlignmentCapability.supportsLiveAdjustment(arc) remains false ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_15A");
		checkTrue("supportsLiveAdjustment(arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 18. No production GUI source references arc backend production -----

	private static void testNoGuiSourceReferencesArcBackendProductionService()
			throws IOException {
		System.out.println(
				"\n=== 18. No production GUI source references"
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

		// Also confirm the GUI service source does reference the straight-line
		// adapter (ensures the check is reading the right file).
		checkTrue(
				"ChiosGuiWorkflowService.java references"
				+ " ChiosReadWriteAdapterWorkflowService (sanity: correct file read)",
				guiSourceContent.contains("ChiosReadWriteAdapterWorkflowService"));
	}

	// ---- 19. No implicit VPW300 fallback introduced -------------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 19. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc = buildTestArc("ARC_15A_FALLBACK_CHECK");

		checkTrue("arc is not an instance of AlignmentParameters (no VPW300 type confusion)",
				!((ChiosAlignment) arc
						instanceof ChiosStraightProjectSpec.AlignmentParameters));
		checkTrue("supportsPreview(arc) = true (explicit arc preview path, not VPW300)",
				ChiosAlignmentCapability.supportsPreview(arc));
		checkTrue("supportsWriteback(arc) = false (no VPW300 writeback fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false (no VPW300 solver fallback)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));

		// Straight-line capabilities are unchanged
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 15A)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 15A)",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));

		// Production backend guard type is entirely distinct from sandbox guard.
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
		InputStream is = ChiosStage15ATechnicalAuditFreezeTest.class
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
