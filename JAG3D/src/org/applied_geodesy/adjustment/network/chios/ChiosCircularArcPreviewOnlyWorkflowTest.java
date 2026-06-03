/***********************************************************************
 * CHIOS Stage 14D gate: circular arc preview-only workflow test.
 *
 * Proves that the guarded circular arc preview path works correctly
 * while keeping all production writeback gates intact.
 *
 * Gate sections:
 *  1.  Straight-line VPW300 production preview still succeeds.
 *  2.  Straight-line VPW300 writeback still succeeds.
 *  3.  Circular arc production preview succeeds on a controlled synthetic case.
 *  4.  Circular arc preview converges.
 *  5.  Circular arc preview exposes derived E/N values.
 *  6.  Circular arc preview exposes adjusted chainage and shared radial offset.
 *  7.  Circular arc preview causes no raw network mutation.
 *  8.  Circular arc writeback remains rejected.
 *  9.  Circular arc GUI writeback remains rejected.
 * 10.  Failed circular arc preview produces no raw network mutation.
 * 11.  Failed circular arc preview does not create a writeback-ready result.
 * 12.  No implicit VPW300 fallback is introduced.
 * 13.  Capability separation (config, geometry, preview, writeback).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.point.Point;

public class ChiosCircularArcPreviewOnlyWorkflowTest {

	private static final double ATOL     = 1.0e-6;
	private static final double SOLVE_TOL = 1.0e-4;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testStraightLinePreviewStillSucceeds();
		testStraightLineWritebackStillSucceeds();
		testCircularArcPreviewSucceeds();
		testCircularArcPreviewConverges();
		testCircularArcPreviewExposesCoordinates();
		testCircularArcPreviewExposesChainageAndOffset();
		testCircularArcPreviewCausesNoRawNetworkMutation();
		testCircularArcWritebackRemainsRejected();
		testCircularArcGuiWritebackRemainsRejected();
		testFailedArcPreviewProducesNoMutation();
		testFailedArcPreviewProducesNoResult();
		testNoImplicitVpw300Fallback();
		testCapabilitySeparation();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CIRCULAR ARC PREVIEW-ONLY WORKFLOW GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Straight-line VPW300 production preview still succeeds ----------

	private static void testStraightLinePreviewStillSucceeds() throws Exception {
		System.out.println("=== 1. Straight-line VPW300 production preview still succeeds ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(
						fixture.getNetwork(), fixture.getAlignment());
		checkTrue("straight-line preview converges", result.getAdjustmentResult().isConverged());
		checkTrue("straight-line preview has sidecar",
				result.getPersistedSidecar() != null && !result.getPersistedSidecar().isEmpty());
		checkClose("straight-line bHat near VPW300 truth",
				result.getAdjustmentResult().getGroupResults().get(0).getBHat(),
				ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
	}

	// ---- 2. Straight-line VPW300 writeback still succeeds -------------------

	private static void testStraightLineWritebackStillSucceeds() throws Exception {
		System.out.println("\n=== 2. Straight-line VPW300 writeback still succeeds ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.execute(
						fixture.getNetwork(), fixture.getAlignment());
		checkTrue("straight-line execute completes and converges",
				result.getAdjustmentResult().isConverged());
	}

	// ---- 3. Circular arc production preview succeeds ------------------------

	private static void testCircularArcPreviewSucceeds() throws Exception {
		System.out.println("\n=== 3. Circular arc production preview succeeds on synthetic case ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);
		checkTrue("arc preview returned non-null result", result != null);
		checkTrue("arc preview has point results",
				result != null && !result.getPointResults().isEmpty());
	}

	// ---- 4. Circular arc preview converges ----------------------------------

	private static void testCircularArcPreviewConverges() throws Exception {
		System.out.println("\n=== 4. Circular arc preview converges ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);
		checkTrue("arc preview isConverged() = true", result.isConverged());
	}

	// ---- 5. Circular arc preview exposes derived E/N values -----------------

	private static void testCircularArcPreviewExposesCoordinates() throws Exception {
		System.out.println("\n=== 5. Circular arc preview exposes derived E/N values ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);
		for (ChiosArcPreviewResult.ArcPointPreviewResult pt : result.getPointResults()) {
			checkTrue(pt.getDynamicPointId() + " derived Easting is finite",
					Double.isFinite(pt.getDerivedEasting()));
			checkTrue(pt.getDynamicPointId() + " derived Northing is finite",
					Double.isFinite(pt.getDerivedNorthing()));
			checkTrue(pt.getDynamicPointId() + " derived Easting != 0",
					Math.abs(pt.getDerivedEasting()) > 1.0);
			checkTrue(pt.getDynamicPointId() + " derived Northing != 0",
					Math.abs(pt.getDerivedNorthing()) > 1.0);
			// All points must lie on the nominal arc (radial distance ≈ R from centre).
			double dist = Math.hypot(
					pt.getDerivedEasting()  - ChiosArcProjectFactory.CENTER_E,
					pt.getDerivedNorthing() - ChiosArcProjectFactory.CENTER_N);
			checkClose(pt.getDynamicPointId() + " lies on arc (radial dist = R)",
					dist, ChiosArcProjectFactory.RADIUS);
		}
	}

	// ---- 6. Circular arc preview exposes chainage and radial offset ----------

	private static void testCircularArcPreviewExposesChainageAndOffset() throws Exception {
		System.out.println("\n=== 6. Circular arc preview exposes chainage and shared radial offset ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		checkEquals("preview has exactly 3 point results",
				Integer.valueOf(result.getPointResults().size()), Integer.valueOf(3));

		for (ChiosArcPreviewResult.ArcPointPreviewResult pt : result.getPointResults()) {
			checkTrue(pt.getDynamicPointId() + " dynamic point id is not empty",
					pt.getDynamicPointId() != null && !pt.getDynamicPointId().isEmpty());
			checkTrue(pt.getDynamicPointId() + " original chainage > 0",
					pt.getOriginalChainage() > 0.0);
			checkTrue(pt.getDynamicPointId() + " adjusted chainage > 0",
					pt.getAdjustedChainage() > 0.0);
		}

		List<ChiosArcPreviewResult.ArcPointPreviewResult> pts = result.getPointResults();
		checkTrue("adjusted chainages are strictly increasing",
				pts.get(0).getAdjustedChainage() < pts.get(1).getAdjustedChainage()
				&& pts.get(1).getAdjustedChainage() < pts.get(2).getAdjustedChainage());

		checkTrue("shared radial offset is finite",
				Double.isFinite(result.getSharedRadialOffset()));
		// Exact synthetic geometry → no perturbation → offset converges to zero.
		checkClose("shared radial offset converges to 0",
				result.getSharedRadialOffset(), 0.0);
	}

	// ---- 7. Circular arc preview causes no raw network mutation -------------

	private static void testCircularArcPreviewCausesNoRawNetworkMutation() throws Exception {
		System.out.println("\n=== 7. Circular arc preview causes no raw network mutation ===");
		// Use the VPW300 fixture as the proxy raw network.
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		Map<Point, double[]> before = snapshotPoints(fixture.getNetwork());

		// Arc preview uses its own isolated NetworkAdjustment — the fixture is untouched.
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosCircularArcPreviewService.preview(project);

		checkNetworkUnchanged("VPW300 raw network after arc preview", fixture.getNetwork(), before);
	}

	// ---- 8. Circular arc writeback remains rejected -------------------------

	private static void testCircularArcWritebackRemainsRejected() throws Exception {
		System.out.println("\n=== 8. Circular arc writeback remains rejected ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildTestArc();

		// Production preview via ChiosReadWriteAdapterWorkflowService must still throw.
		boolean previewThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			previewThrew = true;
		}
		checkTrue("ChiosReadWriteAdapterWorkflowService.preview still throws for arc", previewThrew);

		// execute() (preview + writeback) also still throws.
		boolean executeThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			executeThrew = true;
		}
		checkTrue("ChiosReadWriteAdapterWorkflowService.execute still throws for arc", executeThrew);

		// Capability checks are consistent.
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false (unchanged from Stage 13C)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
		checkTrue("supportsWriteback(straight) = true",
				ChiosAlignmentCapability.supportsWriteback(
						new ChiosStraightProjectSpec.AlignmentParameters(
								"VPW300",
								ChiosStraightProjectFactory.VPW300_M_AL,
								ChiosStraightProjectFactory.VPW300_B_HAT)));
	}

	// ---- 9. Circular arc GUI writeback remains rejected ---------------------

	private static void testCircularArcGuiWritebackRemainsRejected() throws Exception {
		System.out.println("\n=== 9. Circular arc GUI writeback remains rejected ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildTestArc();
		ChiosGuiWorkflowService service = new ChiosGuiWorkflowService();

		boolean guiPreviewThrew = false;
		try {
			service.runPreview(fixture.getNetwork(), arc);
		} catch (RuntimeException e) {
			guiPreviewThrew = true;
		}
		checkTrue("ChiosGuiWorkflowService.runPreview throws for arc", guiPreviewThrew);
		checkTrue("GUI has no pending writeback after failed arc preview",
				!service.hasPendingWriteBack());
		checkTrue("GUI pending result is null after failed arc preview",
				service.getPendingResult() == null);

		boolean guiWritebackThrew = false;
		try {
			service.writeBackPendingResult();
		} catch (IllegalStateException e) {
			guiWritebackThrew = true;
		}
		checkTrue("GUI writeBackPendingResult throws after failed arc preview", guiWritebackThrew);
	}

	// ---- 10. Failed arc preview produces no raw network mutation ------------

	private static void testFailedArcPreviewProducesNoMutation() throws Exception {
		System.out.println("\n=== 10. Failed circular arc preview produces no raw network mutation ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		Map<Point, double[]> before = snapshotPoints(fixture.getNetwork());

		// A null project fails immediately (before any network is touched).
		boolean threw = false;
		try {
			ChiosCircularArcPreviewService.preview(null);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("failed arc preview (null project) threw", threw);
		checkNetworkUnchanged("VPW300 raw network after failed arc preview",
				fixture.getNetwork(), before);

		// The rejected production preview (arc via ChiosReadWriteAdapterWorkflowService)
		// also leaves the raw network unchanged.
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), buildTestArc());
		} catch (RuntimeException ignored) {
		}
		checkNetworkUnchanged("VPW300 raw network after rejected production preview",
				fixture.getNetwork(), before);
	}

	// ---- 11. Failed arc preview does not create a writeback-ready result ----

	private static void testFailedArcPreviewProducesNoResult() throws Exception {
		System.out.println("\n=== 11. Failed arc preview does not create a writeback-ready result ===");

		// Preview with null project: result must be null (exception before construction).
		ChiosArcPreviewResult nullResult = null;
		try {
			nullResult = ChiosCircularArcPreviewService.preview(null);
		} catch (IllegalArgumentException e) {
			// expected — no result produced
		}
		checkTrue("failed arc preview (null) returned no result", nullResult == null);

		// Rejected production preview (arc) also yields no sidecar or adjustment result.
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosReadWriteAdapterWorkflowService.Result productionResult = null;
		try {
			productionResult = ChiosReadWriteAdapterWorkflowService.preview(
					fixture.getNetwork(), buildTestArc());
		} catch (RuntimeException e) {
			// expected
		}
		checkTrue("rejected production preview returned no result", productionResult == null);

		// Arc has no writeback path — supportsWriteback is false.
		checkTrue("supportsWriteback(arc) = false (no writeback-ready path)",
				!ChiosAlignmentCapability.supportsWriteback(buildTestArc()));
	}

	// ---- 12. No implicit VPW300 fallback ------------------------------------

	private static void testNoImplicitVpw300Fallback() {
		System.out.println("\n=== 12. No implicit VPW300 fallback is introduced ===");
		ChiosCircularArcAlignment arc = buildTestArc();

		// Arc is not an AlignmentParameters (not silently treated as straight-line).
		checkTrue("arc is not an instance of AlignmentParameters",
				!((ChiosAlignment) arc instanceof ChiosStraightProjectSpec.AlignmentParameters));

		// supportsPreview(arc) = true because the arc has its own explicit preview path.
		checkTrue("supportsPreview(arc) = true (explicit arc preview, not VPW300 fallback)",
				ChiosAlignmentCapability.supportsPreview(arc));

		// supportsWriteback(arc) = false — the arc preview has no writeback path.
		checkTrue("supportsWriteback(arc) = false (not a VPW300 writeback fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));

		// Null arguments throw — no silent pass-through.
		boolean nullPreviewThrew = false;
		try {
			ChiosAlignmentCapability.supportsPreview(null);
		} catch (IllegalArgumentException e) {
			nullPreviewThrew = true;
		}
		checkTrue("supportsPreview(null) throws", nullPreviewThrew);

		boolean nullWritebackThrew = false;
		try {
			ChiosAlignmentCapability.supportsWriteback(null);
		} catch (IllegalArgumentException e) {
			nullWritebackThrew = true;
		}
		checkTrue("supportsWriteback(null) throws", nullWritebackThrew);

		// VPW300 straight-line capabilities are unchanged.
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("VPW300 supportsWriteback = true (unchanged)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged)",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));
	}

	// ---- 13. Capability separation ------------------------------------------

	private static void testCapabilitySeparation() {
		System.out.println("\n=== 13. Capability separation: config, geometry, preview, writeback ===");
		ChiosCircularArcAlignment arc = buildTestArc();
		ChiosStraightProjectSpec.AlignmentParameters straight =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);

		// Configuration support: both types
		checkTrue("supportsConfiguration(straight) = true",
				ChiosAlignmentCapability.supportsConfiguration(straight));
		checkTrue("supportsConfiguration(arc) = true",
				ChiosAlignmentCapability.supportsConfiguration(arc));

		// Geometry support: both types
		checkTrue("supportsGeometry(straight) = true",
				ChiosAlignmentCapability.supportsGeometry(straight));
		checkTrue("supportsGeometry(arc) = true",
				ChiosAlignmentCapability.supportsGeometry(arc));

		// Preview support: both types
		checkTrue("supportsPreview(straight) = true",
				ChiosAlignmentCapability.supportsPreview(straight));
		checkTrue("supportsPreview(arc) = true",
				ChiosAlignmentCapability.supportsPreview(arc));

		// Writeback support: straight-line only
		checkTrue("supportsWriteback(straight) = true",
				ChiosAlignmentCapability.supportsWriteback(straight));
		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));

		// Legacy live-adjustment gate is unchanged from Stage 13C
		checkTrue("supportsLiveAdjustment(straight) = true (unchanged)",
				ChiosAlignmentCapability.supportsLiveAdjustment(straight));
		checkTrue("supportsLiveAdjustment(arc) = false (unchanged)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- Helpers ------------------------------------------------------------

	private static ChiosCircularArcAlignment buildTestArc() {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CCW", 1000.0, 2000.0, 100.0, 0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, Math.PI / 2.0);
	}

	private static Map<Point, double[]> snapshotPoints(NetworkAdjustment network) {
		Map<Point, double[]> result = new LinkedHashMap<Point, double[]>();
		for (Point p : readAllPoints(network))
			result.put(p, new double[]{p.getX(), p.getY(), p.getX0(), p.getY0()});
		return result;
	}

	@SuppressWarnings("unchecked")
	private static List<Point> readAllPoints(NetworkAdjustment network) {
		try {
			java.lang.reflect.Field field =
					NetworkAdjustment.class.getDeclaredField("allPoints");
			field.setAccessible(true);
			Map<String, Point> allPoints = (Map<String, Point>) field.get(network);
			return new ArrayList<Point>(allPoints.values());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Unable to read points from NetworkAdjustment", e);
		}
	}

	private static void checkNetworkUnchanged(
			String label,
			NetworkAdjustment network,
			Map<Point, double[]> before) {
		for (Map.Entry<Point, double[]> entry : before.entrySet()) {
			Point p = entry.getKey();
			double[] v = entry.getValue();
			checkClose(label + " " + p.getName() + " X",  p.getX(),  v[0]);
			checkClose(label + " " + p.getName() + " Y",  p.getY(),  v[1]);
			checkClose(label + " " + p.getName() + " X0", p.getX0(), v[2]);
			checkClose(label + " " + p.getName() + " Y0", p.getY0(), v[3]);
		}
	}

	private static void checkTrue(String what, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok) failures++;
		System.out.printf("  [%s] %-60s got=%s  expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL);
	}

	private static void checkClose(String what, double got, double expected, double tol) {
		double err = Math.abs(got - expected);
		boolean ok = Double.isFinite(got) && err <= tol;
		if (!ok) failures++;
		System.out.printf("  [%s] %-60s got=% .10e  expected=% .10e  |Δ|=% .2e%n",
				ok ? "PASS" : "FAIL", what, got, expected, err);
	}
}
