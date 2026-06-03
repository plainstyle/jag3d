/***********************************************************************
 * CHIOS Stage 14H gate: circular arc backend production writeback guard test.
 *
 * Proves that the explicit production backend opt-in guard works correctly,
 * that all safety gates reject without mutation, and that all previous
 * production safety guarantees remain intact.
 *
 * Gate sections:
 *  1.  Straight-line VPW300 production preview still succeeds.
 *  2.  Straight-line VPW300 production writeback still succeeds.
 *  3.  Circular arc raw-network preview succeeds.
 *  4.  Production backend writeback rejected without explicit guard.
 *  5.  Production backend writeback succeeds with explicit guard.
 *  6.  Dynamic arc points receive JAG3D X = Northing and Y = Easting.
 *  7.  X0/Y0 are updated consistently with X/Y.
 *  8.  Stable/reference points remain unchanged after production writeback.
 *  9.  Ordinary observations remain unchanged after production writeback.
 * 10.  Wrong alignment id rejects with no mutation.
 * 11.  Missing dynamic point rejects with no mutation.
 * 12.  Stale (non-converged) preview rejects with no mutation.
 * 13.  Failed (null) preview rejects with no mutation.
 * 14.  Unsupported observation layout rejects with no mutation.
 * 15.  Circular arc GUI writeback remains disabled.
 * 16.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.SlopeDistance;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosCircularArcBackendProductionWriteBackGuardTest {

	private static final double ATOL      = 1.0e-6;
	private static final double SOLVE_TOL = 1.0e-4;
	private static int failures = 0;

	// Arc geometry — shared with ChiosArcProjectFactory
	private static final double CENTER_E  = ChiosArcProjectFactory.CENTER_E;
	private static final double CENTER_N  = ChiosArcProjectFactory.CENTER_N;
	private static final double RADIUS    = ChiosArcProjectFactory.RADIUS;
	private static final double SWEEP     = ChiosArcProjectFactory.SWEEP;

	private static final double STABLE1_E = ChiosArcProjectFactory.STABLE1_E;
	private static final double STABLE1_N = ChiosArcProjectFactory.STABLE1_N;
	private static final double STABLE2_E = ChiosArcProjectFactory.STABLE2_E;
	private static final double STABLE2_N = ChiosArcProjectFactory.STABLE2_N;

	private static final double S1_CHAINAGE = ChiosArcProjectFactory.S1_CHAINAGE;
	private static final double S2_CHAINAGE = ChiosArcProjectFactory.S2_CHAINAGE;
	private static final double S3_CHAINAGE = ChiosArcProjectFactory.S3_CHAINAGE;

	private static final ChiosCircularArcBackendProductionWorkflowService.ProductionWriteBackGuard
			GUARD = ChiosCircularArcBackendProductionWorkflowService.ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED;

	public static void main(String[] args) throws Exception {
		testStraightLineVpw300PreviewStillSucceeds();
		testStraightLineVpw300WritebackStillSucceeds();
		testCircularArcRawNetworkPreviewSucceeds();
		testProductionWritebackRejectedWithoutGuard();
		testProductionWritebackSucceedsWithGuard();
		testProductionDynamicPointsHaveCorrectCoordinates();
		testProductionX0Y0UpdatedConsistently();
		testProductionStablePointsRemainUnchanged();
		testProductionOrdinaryObservationsRemainUnchanged();
		testWrongAlignmentIdRejectsWithNoMutation();
		testMissingDynamicPointRejectsWithNoMutation();
		testStalePreviewRejectsWithNoMutation();
		testFailedPreviewRejectsWithNoMutation();
		testUnsupportedObservationLayoutRejectsWithNoMutation();
		testCircularArcGuiWritebackRemainsDisabled();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS CIRCULAR ARC BACKEND PRODUCTION WRITEBACK GUARD GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Straight-line VPW300 production preview still succeeds -----------

	private static void testStraightLineVpw300PreviewStillSucceeds() throws Exception {
		System.out.println(
				"=== 1. Straight-line VPW300 production preview still succeeds ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(
						fixture.getNetwork(), fixture.getAlignment());
		checkTrue("straight-line preview converges",
				result.getAdjustmentResult().isConverged());
		checkTrue("straight-line preview has sidecar",
				result.getPersistedSidecar() != null
				&& !result.getPersistedSidecar().isEmpty());
		checkClose("straight-line bHat near VPW300 truth",
				result.getAdjustmentResult().getGroupResults().get(0).getBHat(),
				ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
	}

	// ---- 2. Straight-line VPW300 production writeback still succeeds ---------

	private static void testStraightLineVpw300WritebackStillSucceeds() throws Exception {
		System.out.println(
				"\n=== 2. Straight-line VPW300 production writeback still succeeds ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.execute(
						fixture.getNetwork(), fixture.getAlignment());
		checkTrue("straight-line execute converges",
				result.getAdjustmentResult().isConverged());
	}

	// ---- 3. Circular arc raw-network preview succeeds ------------------------

	private static void testCircularArcRawNetworkPreviewSucceeds() throws Exception {
		System.out.println(
				"\n=== 3. Circular arc raw-network preview succeeds ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		ChiosArcPreviewResult result = runPreviewAdapter(fixture);
		checkTrue("arc preview result is non-null", result != null);
		checkTrue("arc preview isConverged() = true",
				result != null && result.isConverged());
		checkTrue("arc preview alignmentId = 'TEST_ARC'",
				result != null && "TEST_ARC".equals(result.getAlignmentId()));
		checkTrue("arc preview has 3 point results",
				result != null && result.getPointResults().size() == 3);
	}

	// ---- 4. Production writeback rejected without explicit guard -------------

	private static void testProductionWritebackRejectedWithoutGuard() throws Exception {
		System.out.println(
				"\n=== 4. Production backend writeback rejected without explicit guard ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);

		// Null guard — must reject before any preview or mutation.
		boolean nullGuardThrew = false;
		try {
			ChiosCircularArcBackendProductionWorkflowService.execute(
					fixture.rawNetwork, buildTestArc("TEST_ARC"),
					"TEST_ARC", buildDynamicSpecs(), null);
		} catch (IllegalArgumentException e) {
			nullGuardThrew = true;
		}
		checkTrue("null productionGuard throws IllegalArgumentException", nullGuardThrew);
		checkNetworkUnchanged("raw network unchanged after null-guard rejection",
				fixture.rawNetwork, rawSnapshot);

		// Null guard on writeToNetwork() also rejects before any mutation.
		ChiosArcPreviewResult convergedResult = runPreviewAdapter(fixture);
		boolean nullGuardWriteThrew = false;
		try {
			ChiosCircularArcBackendProductionWorkflowService.writeToNetwork(
					convergedResult, "TEST_ARC", fixture.rawNetwork, null);
		} catch (IllegalArgumentException e) {
			nullGuardWriteThrew = true;
		}
		checkTrue("null productionGuard on writeToNetwork throws IllegalArgumentException",
				nullGuardWriteThrew);
		// rawNetwork was not mutated by the preview (read-only) or rejected writeToNetwork
		checkNetworkUnchanged("raw network unchanged after null-guard writeToNetwork rejection",
				fixture.rawNetwork, rawSnapshot);

		// The type system prevents TargetMode.SANDBOX from being passed where
		// ProductionWriteBackGuard is required — compile-time safety only, no
		// runtime test needed.
		checkTrue("ProductionWriteBackGuard is a distinct type from TargetMode",
				!ChiosCircularArcWriteBackService.TargetMode.SANDBOX
						.getClass().equals(GUARD.getClass()));
	}

	// ---- 5. Production writeback succeeds with explicit guard ----------------

	private static void testProductionWritebackSucceedsWithGuard() throws Exception {
		System.out.println(
				"\n=== 5. Production backend writeback succeeds with explicit guard ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		boolean threw = false;
		ChiosCircularArcBackendProductionWorkflowService.Result result = null;
		try {
			result = ChiosCircularArcBackendProductionWorkflowService.execute(
					fixture.rawNetwork,
					buildTestArc("TEST_ARC"),
					"TEST_ARC",
					buildDynamicSpecs(),
					GUARD);
		} catch (Exception e) {
			threw = true;
			System.out.println("  UNEXPECTED EXCEPTION: " + e);
		}
		checkTrue("production workflow executes without exception", !threw);
		checkTrue("production result is non-null", result != null);
		checkTrue("production preview converged",
				result != null && result.isPreviewConverged());
		checkTrue("production writeback succeeded",
				result != null && result.isWritebackSucceeded());
		checkTrue("production previewResult is non-null",
				result != null && result.getPreviewResult() != null);
	}

	// ---- 6. Dynamic arc points receive JAG3D X = Northing and Y = Easting ----

	private static void testProductionDynamicPointsHaveCorrectCoordinates()
			throws Exception {
		System.out.println(
				"\n=== 6. Dynamic arc points receive JAG3D X = Northing and Y = Easting ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		ChiosCircularArcBackendProductionWorkflowService.Result result =
				ChiosCircularArcBackendProductionWorkflowService.execute(
						fixture.rawNetwork, buildTestArc("TEST_ARC"), "TEST_ARC",
						buildDynamicSpecs(), GUARD);

		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> previewMap =
				buildPreviewMap(result.getPreviewResult());

		Point[] dynPoints = {fixture.rawD1, fixture.rawD2, fixture.rawD3};
		for (Point rawPoint : dynPoints) {
			String id = rawPoint.getName();
			ChiosArcPreviewResult.ArcPointPreviewResult pr = previewMap.get(id);
			checkTrue(id + " has preview result", pr != null);
			if (pr == null) continue;

			checkClose(id + " rawNetwork X == derivedNorthing (JAG3D X = Northing)",
					rawPoint.getX(), pr.getDerivedNorthing());
			checkClose(id + " rawNetwork Y == derivedEasting  (JAG3D Y = Easting)",
					rawPoint.getY(), pr.getDerivedEasting());

			double radialDist = Math.hypot(
					pr.getDerivedEasting()  - CENTER_E,
					pr.getDerivedNorthing() - CENTER_N);
			checkClose(id + " lies on nominal arc (radialDist = R)",
					radialDist, RADIUS);
		}
	}

	// ---- 7. X0/Y0 updated consistently with X/Y ------------------------------

	private static void testProductionX0Y0UpdatedConsistently() throws Exception {
		System.out.println(
				"\n=== 7. X0/Y0 are updated consistently with X/Y ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		ChiosCircularArcBackendProductionWorkflowService.Result result =
				ChiosCircularArcBackendProductionWorkflowService.execute(
						fixture.rawNetwork, buildTestArc("TEST_ARC"), "TEST_ARC",
						buildDynamicSpecs(), GUARD);

		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> previewMap =
				buildPreviewMap(result.getPreviewResult());

		Point[] dynPoints = {fixture.rawD1, fixture.rawD2, fixture.rawD3};
		for (Point rawPoint : dynPoints) {
			String id = rawPoint.getName();
			ChiosArcPreviewResult.ArcPointPreviewResult pr = previewMap.get(id);
			if (pr == null) continue;

			checkClose(id + " rawNetwork X0 == derivedNorthing",
					rawPoint.getX0(), pr.getDerivedNorthing());
			checkClose(id + " rawNetwork Y0 == derivedEasting",
					rawPoint.getY0(), pr.getDerivedEasting());
			checkClose(id + " X0 == X (consistent)",
					rawPoint.getX0(), rawPoint.getX());
			checkClose(id + " Y0 == Y (consistent)",
					rawPoint.getY0(), rawPoint.getY());
		}
	}

	// ---- 8. Stable/reference points remain unchanged -------------------------

	private static void testProductionStablePointsRemainUnchanged() throws Exception {
		System.out.println(
				"\n=== 8. Stable/reference points remain unchanged after production writeback ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		double s1X  = fixture.rawS1.getX();
		double s1Y  = fixture.rawS1.getY();
		double s1X0 = fixture.rawS1.getX0();
		double s1Y0 = fixture.rawS1.getY0();
		double s2X  = fixture.rawS2.getX();
		double s2Y  = fixture.rawS2.getY();
		double s2X0 = fixture.rawS2.getX0();
		double s2Y0 = fixture.rawS2.getY0();

		ChiosCircularArcBackendProductionWorkflowService.execute(
				fixture.rawNetwork, buildTestArc("TEST_ARC"), "TEST_ARC",
				buildDynamicSpecs(), GUARD);

		checkClose("ARC_S1 X unchanged after production writeback",
				fixture.rawS1.getX(), s1X);
		checkClose("ARC_S1 Y unchanged after production writeback",
				fixture.rawS1.getY(), s1Y);
		checkClose("ARC_S1 X0 unchanged after production writeback",
				fixture.rawS1.getX0(), s1X0);
		checkClose("ARC_S1 Y0 unchanged after production writeback",
				fixture.rawS1.getY0(), s1Y0);
		checkClose("ARC_S2 X unchanged after production writeback",
				fixture.rawS2.getX(), s2X);
		checkClose("ARC_S2 Y unchanged after production writeback",
				fixture.rawS2.getY(), s2Y);
		checkClose("ARC_S2 X0 unchanged after production writeback",
				fixture.rawS2.getX0(), s2X0);
		checkClose("ARC_S2 Y0 unchanged after production writeback",
				fixture.rawS2.getY0(), s2Y0);
	}

	// ---- 9. Ordinary observations remain unchanged ---------------------------

	private static void testProductionOrdinaryObservationsRemainUnchanged()
			throws Exception {
		System.out.println(
				"\n=== 9. Ordinary observations remain unchanged after production writeback ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		List<double[]> obsBefore = snapshotObservations(fixture.rawNetwork);

		ChiosCircularArcBackendProductionWorkflowService.execute(
				fixture.rawNetwork, buildTestArc("TEST_ARC"), "TEST_ARC",
				buildDynamicSpecs(), GUARD);

		List<double[]> obsAfter = snapshotObservations(fixture.rawNetwork);
		checkTrue("observation count unchanged",
				obsBefore.size() == obsAfter.size());
		for (int i = 0; i < obsBefore.size(); i++)
			checkClose("observation[" + i + "] valueApriori unchanged",
					obsAfter.get(i)[0], obsBefore.get(i)[0]);
	}

	// ---- 10. Wrong alignment id rejects with no mutation ---------------------

	private static void testWrongAlignmentIdRejectsWithNoMutation() throws Exception {
		System.out.println(
				"\n=== 10. Wrong alignment id rejects with no mutation ===");

		// Via execute() — wrong expectedAlignmentId
		{
			RawNetworkFixture fixture = buildControlledRawNetwork();
			Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);

			boolean threw = false;
			try {
				ChiosCircularArcBackendProductionWorkflowService.execute(
						fixture.rawNetwork, buildTestArc("TEST_ARC"),
						"WRONG_ALIGNMENT_ID", buildDynamicSpecs(), GUARD);
			} catch (IllegalArgumentException e) {
				threw = true;
			}
			checkTrue("execute() with wrong expectedAlignmentId throws IAE", threw);
			checkNetworkUnchanged(
					"raw network unchanged after wrong-id execute() rejection",
					fixture.rawNetwork, rawSnapshot);
		}

		// Via writeToNetwork() — alignment id mismatch with result
		{
			RawNetworkFixture fixture2 = buildControlledRawNetwork();
			ChiosArcPreviewResult convergedResult = runPreviewAdapter(fixture2);
			Map<Point, double[]> rawSnapshot2 = snapshotPoints(fixture2.rawNetwork);

			boolean threw2 = false;
			try {
				ChiosCircularArcBackendProductionWorkflowService.writeToNetwork(
						convergedResult, "WRONG_ALIGNMENT_ID",
						fixture2.rawNetwork, GUARD);
			} catch (IllegalArgumentException e) {
				threw2 = true;
			}
			checkTrue("writeToNetwork() with wrong expectedAlignmentId throws IAE", threw2);
			checkNetworkUnchanged(
					"raw network unchanged after wrong-id writeToNetwork() rejection",
					fixture2.rawNetwork, rawSnapshot2);
		}
	}

	// ---- 11. Missing dynamic point rejects with no mutation ------------------

	private static void testMissingDynamicPointRejectsWithNoMutation() throws Exception {
		System.out.println(
				"\n=== 11. Missing dynamic point rejects with no mutation ===");

		// Sub-case A: spec names a point not in the raw network.
		{
			RawNetworkFixture fixture = buildControlledRawNetwork();
			Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);

			List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> badSpecs =
					new ArrayList<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec>();
			badSpecs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
					"ARC_D1", S1_CHAINAGE));
			badSpecs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
					"NONEXISTENT_POINT", S2_CHAINAGE));
			badSpecs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
					"ARC_D3", S3_CHAINAGE));

			boolean threw = false;
			try {
				ChiosCircularArcBackendProductionWorkflowService.execute(
						fixture.rawNetwork, buildTestArc("TEST_ARC"),
						"TEST_ARC", badSpecs, GUARD);
			} catch (IllegalArgumentException e) {
				threw = true;
			}
			checkTrue("spec with nonexistent point throws IAE", threw);
			checkNetworkUnchanged(
					"raw network unchanged after nonexistent-spec rejection",
					fixture.rawNetwork, rawSnapshot);
		}

		// Sub-case B: writeToNetwork() given a result whose point ids are absent
		// from the target network — identity verification for the target network.
		{
			RawNetworkFixture fixture2 = buildControlledRawNetwork();
			ChiosArcPreviewResult convergedResult = runPreviewAdapter(fixture2);

			// Build a different network that does not contain the arc dynamic points.
			NetworkAdjustment emptyTarget = new NetworkAdjustment();
			Point2D onlyStable = new Point2D("DIFFERENT_S1", STABLE1_N, STABLE1_E);
			emptyTarget.addReferencePoint(onlyStable, null);
			Map<Point, double[]> emptySnapshot = snapshotPoints(emptyTarget);

			boolean threw2 = false;
			try {
				ChiosCircularArcBackendProductionWorkflowService.writeToNetwork(
						convergedResult, "TEST_ARC", emptyTarget, GUARD);
			} catch (IllegalArgumentException e) {
				threw2 = true;
			}
			checkTrue("writeToNetwork() with absent dynamic points throws IAE", threw2);
			checkNetworkUnchanged(
					"target network unchanged after absent-dynamic-point rejection",
					emptyTarget, emptySnapshot);
		}
	}

	// ---- 12. Stale (non-converged) preview rejects with no mutation ----------

	private static void testStalePreviewRejectsWithNoMutation() throws Exception {
		System.out.println(
				"\n=== 12. Stale (non-converged) preview rejects with no mutation ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);

		// Fabricate a non-converged result (package-private constructor, same package)
		List<ChiosArcPreviewResult.ArcPointPreviewResult> fakePoints =
				new ArrayList<ChiosArcPreviewResult.ArcPointPreviewResult>();
		fakePoints.add(new ChiosArcPreviewResult.ArcPointPreviewResult(
				"ARC_D1", S1_CHAINAGE, S1_CHAINAGE, CENTER_E + RADIUS, CENTER_N));
		fakePoints.add(new ChiosArcPreviewResult.ArcPointPreviewResult(
				"ARC_D2", S2_CHAINAGE, S2_CHAINAGE, CENTER_E, CENTER_N + RADIUS));
		fakePoints.add(new ChiosArcPreviewResult.ArcPointPreviewResult(
				"ARC_D3", S3_CHAINAGE, S3_CHAINAGE, CENTER_E - RADIUS, CENTER_N));
		ChiosArcPreviewResult staleResult =
				new ChiosArcPreviewResult(false, "TEST_ARC", 0.0, fakePoints);

		checkTrue("fabricated stale result isConverged() = false",
				!staleResult.isConverged());

		boolean threw = false;
		try {
			ChiosCircularArcBackendProductionWorkflowService.writeToNetwork(
					staleResult, "TEST_ARC", fixture.rawNetwork, GUARD);
		} catch (IllegalStateException e) {
			threw = true;
		}
		checkTrue("non-converged result throws IllegalStateException", threw);
		checkNetworkUnchanged("raw network unchanged after stale-result rejection",
				fixture.rawNetwork, rawSnapshot);
	}

	// ---- 13. Failed (null) preview rejects with no mutation ------------------

	private static void testFailedPreviewRejectsWithNoMutation() throws Exception {
		System.out.println(
				"\n=== 13. Failed (null) preview rejects with no mutation ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);

		boolean threw = false;
		try {
			ChiosCircularArcBackendProductionWorkflowService.writeToNetwork(
					null, "TEST_ARC", fixture.rawNetwork, GUARD);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("null previewResult throws IllegalArgumentException", threw);
		checkNetworkUnchanged("raw network unchanged after null-result rejection",
				fixture.rawNetwork, rawSnapshot);
	}

	// ---- 14. Unsupported observation layout rejects with no mutation ---------

	private static void testUnsupportedObservationLayoutRejectsWithNoMutation()
			throws Exception {
		System.out.println(
				"\n=== 14. Unsupported observation layout rejects with no mutation ===");

		ChiosCircularArcAlignment arc = buildTestArc("TEST_ARC");
		ChiosCircularArcAlignment.ArcPoint p1 = arc.pointAt(S1_CHAINAGE, 0.0);

		NetworkAdjustment rawNetwork = new NetworkAdjustment();
		Point2D rawS1 = new Point2D("ARC_S1", STABLE1_N, STABLE1_E);
		Point2D rawS2 = new Point2D("ARC_S2", STABLE2_N, STABLE2_E);
		Point2D rawD1 = new Point2D("ARC_D1", p1.getNorthing(), p1.getEasting());

		double sigma = 0.001;
		Direction dir = new Direction(1, rawS1, rawD1, 0.0, 0.0, 0.0, sigma, 0.0);
		dir.setValueApriori(dir.getValueAposteriori());
		// Unsupported observation type involving a dynamic arc point
		new SlopeDistance(2, rawS1, rawD1, 0.0, 0.0, 100.0, sigma, 0.0);

		rawNetwork.addReferencePoint(rawS1, null);
		rawNetwork.addReferencePoint(rawS2, null);
		rawNetwork.addNewPoint(rawD1, null);

		Map<Point, double[]> rawSnapshot = snapshotPoints(rawNetwork);

		List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> specs =
				new ArrayList<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec>();
		specs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
				"ARC_D1", S1_CHAINAGE));

		boolean threw = false;
		try {
			ChiosCircularArcBackendProductionWorkflowService.execute(
					rawNetwork, arc, "TEST_ARC", specs, GUARD);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("unsupported observation layout throws IllegalArgumentException", threw);
		checkNetworkUnchanged("raw network unchanged after unsupported-layout rejection",
				rawNetwork, rawSnapshot);
	}

	// ---- 15. Circular arc GUI writeback remains disabled ---------------------

	private static void testCircularArcGuiWritebackRemainsDisabled()
			throws Exception {
		System.out.println(
				"\n=== 15. Circular arc GUI writeback remains disabled ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture =
				ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildTestArc("ARC_CCW");
		ChiosGuiWorkflowService guiService = new ChiosGuiWorkflowService();

		boolean guiPreviewThrew = false;
		try {
			guiService.runPreview(fixture.getNetwork(), arc);
		} catch (RuntimeException e) {
			guiPreviewThrew = true;
		}
		checkTrue("ChiosGuiWorkflowService.runPreview still throws for arc",
				guiPreviewThrew);
		checkTrue("GUI has no pending writeback after rejected arc preview",
				!guiService.hasPendingWriteBack());
		checkTrue("GUI pending result is null after rejected arc preview",
				guiService.getPendingResult() == null);

		// ChiosReadWriteAdapterWorkflowService also still rejects arc alignments.
		boolean adapterPreviewThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			adapterPreviewThrew = true;
		}
		checkTrue(
				"ChiosReadWriteAdapterWorkflowService.preview still throws for arc",
				adapterPreviewThrew);

		checkTrue("supportsWriteback(arc) = false (unchanged by Stage 14H)",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false (unchanged by Stage 14H)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 16. No implicit VPW300 fallback is introduced ----------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 16. No implicit VPW300 fallback is introduced ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_CCW");

		checkTrue("arc is not an instance of AlignmentParameters",
				!((ChiosAlignment) arc
						instanceof ChiosStraightProjectSpec.AlignmentParameters));
		checkTrue("supportsPreview(arc) = true (explicit arc preview path, not VPW300)",
				ChiosAlignmentCapability.supportsPreview(arc));
		checkTrue("supportsWriteback(arc) = false (no VPW300 writeback fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));

		// VPW300 straight-line capabilities are unchanged
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 14H)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 14H)",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));

		// Production backend guard type is entirely distinct from sandbox guard.
		checkTrue("ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED is non-null",
				GUARD != null);
		checkTrue("TargetMode.SANDBOX is non-null",
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX != null);
		checkTrue("SANDBOX and PRODUCTION_BACKEND_CONFIRMED are different types",
				!ChiosCircularArcWriteBackService.TargetMode.SANDBOX
						.getClass().equals(GUARD.getClass()));
	}

	// ====================================================================
	// Controlled raw network fixture
	// ====================================================================

	private static final class RawNetworkFixture {
		NetworkAdjustment rawNetwork;
		Point2D rawS1, rawS2;
		Point2D rawD1, rawD2, rawD3;
	}

	private static RawNetworkFixture buildControlledRawNetwork() {
		ChiosCircularArcAlignment arc = buildTestArc("TEST_ARC");

		ChiosCircularArcAlignment.ArcPoint p1 = arc.pointAt(S1_CHAINAGE, 0.0);
		ChiosCircularArcAlignment.ArcPoint p2 = arc.pointAt(S2_CHAINAGE, 0.0);
		ChiosCircularArcAlignment.ArcPoint p3 = arc.pointAt(S3_CHAINAGE, 0.0);

		Point2D rawS1 = new Point2D("ARC_S1", STABLE1_N, STABLE1_E);
		Point2D rawS2 = new Point2D("ARC_S2", STABLE2_N, STABLE2_E);
		Point2D rawD1 = new Point2D("ARC_D1", p1.getNorthing(), p1.getEasting());
		Point2D rawD2 = new Point2D("ARC_D2", p2.getNorthing(), p2.getEasting());
		Point2D rawD3 = new Point2D("ARC_D3", p3.getNorthing(), p3.getEasting());

		double sigma = 0.001;

		Direction dirS1D1 = new Direction(1, rawS1, rawD1, 0.0, 0.0, 0.0, sigma, 0.0);
		dirS1D1.setValueApriori(dirS1D1.getValueAposteriori());
		Direction dirS1D2 = new Direction(2, rawS1, rawD2, 0.0, 0.0, 0.0, sigma, 0.0);
		dirS1D2.setValueApriori(dirS1D2.getValueAposteriori());
		Direction dirS1D3 = new Direction(3, rawS1, rawD3, 0.0, 0.0, 0.0, sigma, 0.0);
		dirS1D3.setValueApriori(dirS1D3.getValueAposteriori());

		HorizontalDistance distS1D1 = new HorizontalDistance(
				4, rawS1, rawD1, 0.0, 0.0, 0.0, sigma, 0.0);
		distS1D1.setValueApriori(distS1D1.getValueAposteriori());
		HorizontalDistance distS1D2 = new HorizontalDistance(
				5, rawS1, rawD2, 0.0, 0.0, 0.0, sigma, 0.0);
		distS1D2.setValueApriori(distS1D2.getValueAposteriori());
		HorizontalDistance distS1D3 = new HorizontalDistance(
				6, rawS1, rawD3, 0.0, 0.0, 0.0, sigma, 0.0);
		distS1D3.setValueApriori(distS1D3.getValueAposteriori());
		HorizontalDistance distD1D2 = new HorizontalDistance(
				7, rawD1, rawD2, 0.0, 0.0, 0.0, sigma, 0.0);
		distD1D2.setValueApriori(distD1D2.getValueAposteriori());
		HorizontalDistance distD2S1 = new HorizontalDistance(
				8, rawD2, rawS1, 0.0, 0.0, 0.0, sigma, 0.0);
		distD2S1.setValueApriori(distD2S1.getValueAposteriori());

		// Ordinary stable-to-stable observation — must not be touched by writeback
		Direction ordinaryS1S2 = new Direction(9, rawS1, rawS2, 0.0, 0.0, 0.0, sigma, 0.0);
		ordinaryS1S2.setValueApriori(ordinaryS1S2.getValueAposteriori());

		NetworkAdjustment rawNetwork = new NetworkAdjustment();
		if (!rawNetwork.addReferencePoint(rawS1, null))
			throw new IllegalStateException("rawS1 not accepted");
		if (!rawNetwork.addReferencePoint(rawS2, null))
			throw new IllegalStateException("rawS2 not accepted");
		if (!rawNetwork.addNewPoint(rawD1, null))
			throw new IllegalStateException("rawD1 not accepted");
		if (!rawNetwork.addNewPoint(rawD2, null))
			throw new IllegalStateException("rawD2 not accepted");
		if (!rawNetwork.addNewPoint(rawD3, null))
			throw new IllegalStateException("rawD3 not accepted");

		RawNetworkFixture fix = new RawNetworkFixture();
		fix.rawNetwork = rawNetwork;
		fix.rawS1 = rawS1;
		fix.rawS2 = rawS2;
		fix.rawD1 = rawD1;
		fix.rawD2 = rawD2;
		fix.rawD3 = rawD3;
		return fix;
	}

	private static ChiosArcPreviewResult runPreviewAdapter(RawNetworkFixture fixture) {
		return ChiosCircularArcReadOnlyPreviewAdapter.preview(
				fixture.rawNetwork,
				buildTestArc("TEST_ARC"),
				"TEST_ARC",
				buildDynamicSpecs());
	}

	private static ChiosCircularArcAlignment buildTestArc(String name) {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				name, CENTER_E, CENTER_N, RADIUS, 0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, SWEEP);
	}

	private static List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec>
			buildDynamicSpecs() {
		List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> specs =
				new ArrayList<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec>();
		specs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
				"ARC_D1", S1_CHAINAGE));
		specs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
				"ARC_D2", S2_CHAINAGE));
		specs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
				"ARC_D3", S3_CHAINAGE));
		return specs;
	}

	// ====================================================================
	// Snapshot / comparison helpers
	// ====================================================================

	private static Map<Point, double[]> snapshotPoints(NetworkAdjustment network) {
		Map<Point, double[]> result = new LinkedHashMap<Point, double[]>();
		for (Point p : readAllPoints(network))
			result.put(p, new double[]{p.getX(), p.getY(), p.getX0(), p.getY0()});
		return result;
	}

	private static List<double[]> snapshotObservations(NetworkAdjustment network) {
		List<double[]> result = new ArrayList<double[]>();
		for (org.applied_geodesy.adjustment.network.observation.Observation obs
				: readProjectObservations(network))
			result.add(new double[]{obs.getValueApriori()});
		return result;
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

	private static Map<String, ChiosArcPreviewResult.ArcPointPreviewResult>
			buildPreviewMap(ChiosArcPreviewResult result) {
		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> map =
				new LinkedHashMap<String, ChiosArcPreviewResult.ArcPointPreviewResult>();
		for (ChiosArcPreviewResult.ArcPointPreviewResult pr : result.getPointResults())
			map.put(pr.getDynamicPointId(), pr);
		return map;
	}

	@SuppressWarnings("unchecked")
	private static List<Point> readAllPoints(NetworkAdjustment network) {
		try {
			Field field = NetworkAdjustment.class.getDeclaredField("allPoints");
			field.setAccessible(true);
			Map<String, Point> allPoints = (Map<String, Point>) field.get(network);
			return new ArrayList<Point>(allPoints.values());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(
					"Unable to read points from NetworkAdjustment", e);
		}
	}

	@SuppressWarnings("unchecked")
	private static List<org.applied_geodesy.adjustment.network.observation.Observation>
			readProjectObservations(NetworkAdjustment network) {
		try {
			Field field = NetworkAdjustment.class.getDeclaredField("projectObservations");
			field.setAccessible(true);
			org.applied_geodesy.adjustment.network.observation.group.ObservationGroup
					group = (org.applied_geodesy.adjustment.network.observation.group.ObservationGroup)
					field.get(network);
			List<org.applied_geodesy.adjustment.network.observation.Observation> result =
					new ArrayList<org.applied_geodesy.adjustment.network.observation.Observation>();
			for (int i = 0; i < group.size(); i++)
				result.add(group.get(i));
			return result;
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(
					"Unable to read observations from NetworkAdjustment", e);
		}
	}

	// ====================================================================
	// Assertion helpers
	// ====================================================================

	private static void checkTrue(String what, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL);
	}

	private static void checkClose(String what, double got, double expected, double tol) {
		double err = Math.abs(got - expected);
		boolean ok = Double.isFinite(got) && err <= tol;
		if (!ok) failures++;
		System.out.printf(
				"  [%s] %-70s got=% .10e  expected=% .10e  |Δ|=% .2e%n",
				ok ? "PASS" : "FAIL", what, got, expected, err);
	}
}
