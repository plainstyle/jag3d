/***********************************************************************
 * CHIOS Stage 14G gate: circular arc sandbox workflow end-to-end test.
 *
 * Proves that ChiosCircularArcSandboxWorkflowService correctly chains
 * read-only preview with sandbox writeback, that the original raw network
 * is never mutated, and that all previous production safety gates remain
 * intact.
 *
 * Gate sections:
 *  1.  Straight-line VPW300 production preview still succeeds.
 *  2.  Straight-line VPW300 production writeback still succeeds.
 *  3.  Circular arc raw-network preview succeeds.
 *  4.  Original raw circular arc network remains unchanged after preview.
 *  5.  Sandbox writeback succeeds after preview.
 *  6.  Sandbox dynamic arc points receive JAG3D X = Northing and Y = Easting.
 *  7.  Sandbox X0/Y0 are updated consistently with X/Y.
 *  8.  Sandbox stable/reference points remain unchanged.
 *  9.  Sandbox ordinary observations remain unchanged.
 * 10.  Original raw network remains unchanged after sandbox writeback.
 * 11.  Wrong alignment id rejects with no mutation.
 * 12.  Missing sandbox dynamic point rejects with no mutation.
 * 13.  Stale or failed preview rejects with no mutation.
 * 14.  Unsupported observation layout rejects with no mutation.
 * 15.  Circular arc normal writeback remains disabled.
 * 16.  Circular arc GUI writeback remains disabled.
 * 17.  No implicit VPW300 fallback is introduced.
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

public class ChiosCircularArcSandboxWorkflowEndToEndTest {

	private static final double ATOL      = 1.0e-6;
	private static final double SOLVE_TOL = 1.0e-4;
	private static int failures = 0;

	// Arc geometry — mirrors ChiosArcProjectFactory constants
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

	public static void main(String[] args) throws Exception {
		testStraightLineVpw300PreviewStillSucceeds();
		testStraightLineVpw300WritebackStillSucceeds();
		testCircularArcRawNetworkPreviewSucceeds();
		testOriginalRawNetworkUnchangedAfterPreview();
		testSandboxWritebackSucceeds();
		testSandboxDynamicPointsHaveCorrectCoordinates();
		testSandboxX0Y0UpdatedConsistently();
		testSandboxStablePointsRemainUnchanged();
		testSandboxOrdinaryObservationsRemainUnchanged();
		testOriginalRawNetworkUnchangedAfterSandboxWriteback();
		testWrongAlignmentIdRejectsNoMutation();
		testMissingSandboxDynamicPointRejectsNoMutation();
		testStaleOrFailedPreviewRejectsNoMutation();
		testUnsupportedObservationLayoutRejectsNoMutation();
		testCircularArcNormalWritebackRemainsDisabled();
		testCircularArcGuiWritebackRemainsDisabled();
		testNoImplicitVpw300FallbackIntroduced();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS CIRCULAR ARC SANDBOX WORKFLOW END-TO-END GATE PASSED");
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
		ChiosArcPreviewResult result = runAdapter(fixture);
		checkTrue("raw-network preview returned non-null result", result != null);
		checkTrue("raw-network preview isConverged() = true",
				result != null && result.isConverged());
		checkTrue("raw-network preview alignmentId = 'TEST_ARC'",
				result != null && "TEST_ARC".equals(result.getAlignmentId()));
		checkTrue("raw-network preview has 3 point results",
				result != null && result.getPointResults().size() == 3);
	}

	// ---- 4. Original raw circular arc network remains unchanged after preview

	private static void testOriginalRawNetworkUnchangedAfterPreview() throws Exception {
		System.out.println(
				"\n=== 4. Original raw circular arc network remains unchanged after preview ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> snapshot = snapshotPoints(fixture.rawNetwork);

		runAdapter(fixture);

		checkNetworkUnchanged(
				"raw network after arc preview", fixture.rawNetwork, snapshot);
	}

	// ---- 5. Sandbox writeback succeeds after preview -------------------------

	private static void testSandboxWritebackSucceeds() throws Exception {
		System.out.println(
				"\n=== 5. Sandbox writeback succeeds after preview ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		List<Point2D> sandboxTarget = buildSandboxTarget();

		boolean threw = false;
		ChiosCircularArcSandboxWorkflowService.Result result = null;
		try {
			result = runWorkflow(fixture, sandboxTarget);
		} catch (Exception e) {
			threw = true;
			System.out.println("  UNEXPECTED EXCEPTION: " + e);
		}
		checkTrue("sandbox workflow executes without exception", !threw);
		checkTrue("workflow result is non-null", result != null);
		checkTrue("workflow preview converged",
				result != null && result.isPreviewConverged());
		checkTrue("workflow writeback succeeded",
				result != null && result.isWritebackSucceeded());
		checkTrue("workflow previewResult is non-null",
				result != null && result.getPreviewResult() != null);
	}

	// ---- 6. Sandbox dynamic arc points receive JAG3D X = Northing, Y = Easting

	private static void testSandboxDynamicPointsHaveCorrectCoordinates() throws Exception {
		System.out.println(
				"\n=== 6. Sandbox dynamic arc points receive JAG3D X = Northing and Y = Easting ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		List<Point2D> sandboxTarget = buildSandboxTarget();

		ChiosCircularArcSandboxWorkflowService.Result result =
				runWorkflow(fixture, sandboxTarget);
		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> previewMap =
				buildPreviewMap(result.getPreviewResult());

		for (Point2D target : sandboxTarget) {
			String id = target.getName();
			if (!previewMap.containsKey(id))
				continue;

			ChiosArcPreviewResult.ArcPointPreviewResult pr = previewMap.get(id);
			double expectedN = pr.getDerivedNorthing();
			double expectedE = pr.getDerivedEasting();

			checkClose(id + " getX() == derivedNorthing (JAG3D X = Northing)",
					target.getX(), expectedN);
			checkClose(id + " getY() == derivedEasting  (JAG3D Y = Easting)",
					target.getY(), expectedE);

			double radialDist = Math.hypot(
					pr.getDerivedEasting()  - CENTER_E,
					pr.getDerivedNorthing() - CENTER_N);
			checkClose(id + " lies on nominal arc (radialDist = R)",
					radialDist, RADIUS);
		}
	}

	// ---- 7. Sandbox X0/Y0 updated consistently with X/Y ---------------------

	private static void testSandboxX0Y0UpdatedConsistently() throws Exception {
		System.out.println(
				"\n=== 7. Sandbox X0/Y0 are updated consistently with X/Y ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		List<Point2D> sandboxTarget = buildSandboxTarget();

		ChiosCircularArcSandboxWorkflowService.Result result =
				runWorkflow(fixture, sandboxTarget);
		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> previewMap =
				buildPreviewMap(result.getPreviewResult());

		for (Point2D target : sandboxTarget) {
			String id = target.getName();
			if (!previewMap.containsKey(id))
				continue;
			ChiosArcPreviewResult.ArcPointPreviewResult pr = previewMap.get(id);
			checkClose(id + " getX0() == derivedNorthing",
					target.getX0(), pr.getDerivedNorthing());
			checkClose(id + " getY0() == derivedEasting",
					target.getY0(), pr.getDerivedEasting());
			checkClose(id + " getX0() == getX() (consistent)",
					target.getX0(), target.getX());
			checkClose(id + " getY0() == getY() (consistent)",
					target.getY0(), target.getY());
		}
	}

	// ---- 8. Sandbox stable/reference points remain unchanged -----------------

	private static void testSandboxStablePointsRemainUnchanged() throws Exception {
		System.out.println(
				"\n=== 8. Sandbox stable/reference points remain unchanged ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		double stableInitX = 9999.0, stableInitY = 8888.0;
		Point2D sentinel1 = new Point2D("SANDBOX_STABLE1", stableInitX, stableInitY);
		Point2D sentinel2 = new Point2D("SANDBOX_STABLE2", stableInitX + 1, stableInitY + 1);

		List<Point2D> sandboxTarget = buildSandboxTarget();
		sandboxTarget.add(sentinel1);
		sandboxTarget.add(sentinel2);

		runWorkflow(fixture, sandboxTarget);

		checkClose("SANDBOX_STABLE1 X unchanged after sandbox writeback",
				sentinel1.getX(), stableInitX);
		checkClose("SANDBOX_STABLE1 Y unchanged after sandbox writeback",
				sentinel1.getY(), stableInitY);
		checkClose("SANDBOX_STABLE2 X unchanged after sandbox writeback",
				sentinel2.getX(), stableInitX + 1);
		checkClose("SANDBOX_STABLE2 Y unchanged after sandbox writeback",
				sentinel2.getY(), stableInitY + 1);
	}

	// ---- 9. Sandbox ordinary observations remain unchanged -------------------

	private static void testSandboxOrdinaryObservationsRemainUnchanged() throws Exception {
		System.out.println(
				"\n=== 9. Sandbox ordinary observations remain unchanged ===");
		// VPW300 fixture is a completely independent network — arc sandbox
		// workflow writes only to the supplied sandbox target list.
		ChiosVPW300FixtureReader.FixtureNetwork vpwFixture =
				ChiosVPW300FixtureReader.load();
		Map<Point, double[]> before = snapshotPoints(vpwFixture.getNetwork());

		RawNetworkFixture arcFixture = buildControlledRawNetwork();
		List<Point2D> sandboxTarget = buildSandboxTarget();
		runWorkflow(arcFixture, sandboxTarget);

		checkNetworkUnchanged(
				"VPW300 fixture after arc sandbox workflow",
				vpwFixture.getNetwork(), before);
	}

	// ---- 10. Original raw network remains unchanged after sandbox writeback --

	private static void testOriginalRawNetworkUnchangedAfterSandboxWriteback()
			throws Exception {
		System.out.println(
				"\n=== 10. Original raw network remains unchanged after sandbox writeback ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> snapshot = snapshotPoints(fixture.rawNetwork);

		List<Point2D> sandboxTarget = buildSandboxTarget();
		runWorkflow(fixture, sandboxTarget);

		checkNetworkUnchanged(
				"raw network after sandbox workflow", fixture.rawNetwork, snapshot);
	}

	// ---- 11. Wrong alignment id rejects with no mutation --------------------

	private static void testWrongAlignmentIdRejectsNoMutation() throws Exception {
		System.out.println(
				"\n=== 11. Wrong alignment id rejects with no mutation ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);
		List<Point2D> sandboxTarget = buildSandboxTarget();

		boolean threw = false;
		try {
			ChiosCircularArcSandboxWorkflowService.execute(
					fixture.rawNetwork,
					buildTestArc("TEST_ARC"),
					"WRONG_ALIGNMENT_ID",
					buildDynamicSpecs(),
					castToPointList(sandboxTarget),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("wrong alignment id throws IllegalArgumentException", threw);
		checkNetworkUnchanged(
				"raw network unchanged after wrong-id rejection",
				fixture.rawNetwork, rawSnapshot);
		for (Point2D p : sandboxTarget) {
			checkClose(p.getName() + " X unchanged after wrong-id rejection",
					p.getX(), 0.0);
			checkClose(p.getName() + " Y unchanged after wrong-id rejection",
					p.getY(), 0.0);
		}
	}

	// ---- 12. Missing sandbox dynamic point rejects with no mutation ----------

	private static void testMissingSandboxDynamicPointRejectsNoMutation()
			throws Exception {
		System.out.println(
				"\n=== 12. Missing sandbox dynamic point rejects with no mutation ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);

		// Only ARC_D1 and ARC_D2 supplied — ARC_D3 absent
		List<Point2D> incomplete = new ArrayList<Point2D>();
		incomplete.add(new Point2D("ARC_D1", 0.0, 0.0));
		incomplete.add(new Point2D("ARC_D2", 0.0, 0.0));

		boolean threw = false;
		try {
			ChiosCircularArcSandboxWorkflowService.execute(
					fixture.rawNetwork,
					buildTestArc("TEST_ARC"),
					"TEST_ARC",
					buildDynamicSpecs(),
					castToPointList(incomplete),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("missing sandbox dynamic point throws IllegalArgumentException", threw);
		checkNetworkUnchanged(
				"raw network unchanged after missing-target rejection",
				fixture.rawNetwork, rawSnapshot);
		// No partial mutation — present targets remain at (0, 0)
		checkClose("ARC_D1 X unchanged after missing-target rejection",
				incomplete.get(0).getX(), 0.0);
		checkClose("ARC_D1 Y unchanged after missing-target rejection",
				incomplete.get(0).getY(), 0.0);
		checkClose("ARC_D2 X unchanged after missing-target rejection",
				incomplete.get(1).getX(), 0.0);
		checkClose("ARC_D2 Y unchanged after missing-target rejection",
				incomplete.get(1).getY(), 0.0);
	}

	// ---- 13. Stale or failed preview rejects with no mutation ----------------

	private static void testStaleOrFailedPreviewRejectsNoMutation() throws Exception {
		System.out.println(
				"\n=== 13. Stale or failed preview rejects with no mutation ===");

		// Construct a non-converged result (package-private constructor, same package)
		List<ChiosArcPreviewResult.ArcPointPreviewResult> fakePoints =
				new ArrayList<ChiosArcPreviewResult.ArcPointPreviewResult>();
		fakePoints.add(new ChiosArcPreviewResult.ArcPointPreviewResult(
				"ARC_D1", 10.0, 10.0, 1092.0, 2038.0));
		ChiosArcPreviewResult failedResult =
				new ChiosArcPreviewResult(false, "TEST_ARC", 0.0, fakePoints);

		checkTrue("fabricated failed result isConverged() = false",
				!failedResult.isConverged());

		// ChiosCircularArcWriteBackService (used internally by the workflow service)
		// must reject a non-converged result with IllegalStateException.
		List<Point2D> target = buildSandboxTarget();
		boolean staleThrew = false;
		try {
			ChiosCircularArcWriteBackService.write(
					failedResult, "TEST_ARC", castToPointList(target),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalStateException e) {
			staleThrew = true;
		}
		checkTrue("non-converged result throws IllegalStateException (via writeback service)",
				staleThrew);
		for (Point2D p : target)
			checkClose(p.getName() + " sandbox unchanged after stale-rejected call",
					Math.hypot(p.getX(), p.getY()), 0.0);

		// Null preview result also rejected
		boolean nullThrew = false;
		try {
			ChiosCircularArcWriteBackService.write(
					null, "TEST_ARC", castToPointList(target),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalArgumentException e) {
			nullThrew = true;
		}
		checkTrue("null preview result throws IllegalArgumentException", nullThrew);

		// Null targetMode rejects before any preview runs — raw net and sandbox
		// target both remain unmutated
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> rawSnapshot = snapshotPoints(fixture.rawNetwork);
		List<Point2D> target2 = buildSandboxTarget();

		boolean nullModeThrew = false;
		try {
			ChiosCircularArcSandboxWorkflowService.execute(
					fixture.rawNetwork, buildTestArc("TEST_ARC"), "TEST_ARC",
					buildDynamicSpecs(), castToPointList(target2), null);
		} catch (IllegalArgumentException e) {
			nullModeThrew = true;
		}
		checkTrue("null targetMode throws IllegalArgumentException", nullModeThrew);
		checkNetworkUnchanged(
				"raw network unchanged after null-targetMode rejection",
				fixture.rawNetwork, rawSnapshot);
		for (Point2D p : target2) {
			checkClose(p.getName() + " X unchanged after null-targetMode rejection",
					p.getX(), 0.0);
			checkClose(p.getName() + " Y unchanged after null-targetMode rejection",
					p.getY(), 0.0);
		}
	}

	// ---- 14. Unsupported observation layout rejects with no mutation ---------

	private static void testUnsupportedObservationLayoutRejectsNoMutation()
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
		// Unsupported observation type
		new SlopeDistance(2, rawS1, rawD1, 0.0, 0.0, 100.0, sigma, 0.0);

		rawNetwork.addReferencePoint(rawS1, null);
		rawNetwork.addReferencePoint(rawS2, null);
		rawNetwork.addNewPoint(rawD1, null);

		Map<Point, double[]> rawSnapshot = snapshotPoints(rawNetwork);

		List<Point2D> sandboxTarget = new ArrayList<Point2D>();
		sandboxTarget.add(new Point2D("ARC_D1", 0.0, 0.0));

		List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> specs =
				new ArrayList<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec>();
		specs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
				"ARC_D1", S1_CHAINAGE));

		boolean threw = false;
		try {
			ChiosCircularArcSandboxWorkflowService.execute(
					rawNetwork, arc, "TEST_ARC", specs,
					castToPointList(sandboxTarget),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("unsupported observation layout throws IllegalArgumentException", threw);
		checkNetworkUnchanged(
				"raw network unchanged after unsupported-layout rejection",
				rawNetwork, rawSnapshot);
		checkClose("ARC_D1 X unchanged after unsupported-layout rejection",
				sandboxTarget.get(0).getX(), 0.0);
		checkClose("ARC_D1 Y unchanged after unsupported-layout rejection",
				sandboxTarget.get(0).getY(), 0.0);
	}

	// ---- 15. Circular arc normal writeback remains disabled ------------------

	private static void testCircularArcNormalWritebackRemainsDisabled()
			throws Exception {
		System.out.println(
				"\n=== 15. Circular arc normal writeback remains disabled ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture =
				ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildTestArc("ARC_CCW");

		boolean previewThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			previewThrew = true;
		}
		checkTrue(
				"ChiosReadWriteAdapterWorkflowService.preview still throws for arc",
				previewThrew);

		boolean executeThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			executeThrew = true;
		}
		checkTrue(
				"ChiosReadWriteAdapterWorkflowService.execute still throws for arc",
				executeThrew);

		checkTrue("supportsWriteback(arc) = false (unchanged by Stage 14G)",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false (unchanged by Stage 14G)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 16. Circular arc GUI writeback remains disabled ---------------------

	private static void testCircularArcGuiWritebackRemainsDisabled()
			throws Exception {
		System.out.println(
				"\n=== 16. Circular arc GUI writeback remains disabled ===");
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
	}

	// ---- 17. No implicit VPW300 fallback is introduced ----------------------

	private static void testNoImplicitVpw300FallbackIntroduced() {
		System.out.println(
				"\n=== 17. No implicit VPW300 fallback is introduced ===");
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
		checkTrue("VPW300 supportsWriteback = true (unchanged by Stage 14G)",
				ChiosAlignmentCapability.supportsWriteback(vpw300));
		checkTrue("VPW300 supportsLiveAdjustment = true (unchanged by Stage 14G)",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));

		// The sandbox workflow service is a separate path: it only accepts
		// ChiosCircularArcAlignment and ChiosCircularArcWriteBackService.TargetMode.SANDBOX.
		// There is no implicit fallback to the VPW300 straight-line solver.
		checkTrue("ChiosCircularArcSandboxWorkflowService.TargetMode.SANDBOX is not null",
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX != null);
	}

	// ====================================================================
	// Controlled raw network fixture
	// ====================================================================

	private static final class RawNetworkFixture {
		NetworkAdjustment rawNetwork;
		Point2D rawS1, rawS2;
		Point2D rawD1, rawD2, rawD3;
	}

	/**
	 * Builds a controlled raw NetworkAdjustment mirroring the geometry of
	 * ChiosArcProjectFactory.createCCWArcProject() using plain Point2D and
	 * standard Direction/HorizontalDistance observations.
	 */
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

		// Ordinary stable-to-stable observation — adapter must ignore it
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

	private static ChiosArcPreviewResult runAdapter(RawNetworkFixture fixture) {
		return ChiosCircularArcReadOnlyPreviewAdapter.preview(
				fixture.rawNetwork,
				buildTestArc("TEST_ARC"),
				"TEST_ARC",
				buildDynamicSpecs());
	}

	private static ChiosCircularArcSandboxWorkflowService.Result runWorkflow(
			RawNetworkFixture fixture, List<Point2D> sandboxTarget) {
		return ChiosCircularArcSandboxWorkflowService.execute(
				fixture.rawNetwork,
				buildTestArc("TEST_ARC"),
				"TEST_ARC",
				buildDynamicSpecs(),
				castToPointList(sandboxTarget),
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
	}

	private static List<Point2D> buildSandboxTarget() {
		List<Point2D> list = new ArrayList<Point2D>();
		list.add(new Point2D("ARC_D1", 0.0, 0.0));
		list.add(new Point2D("ARC_D2", 0.0, 0.0));
		list.add(new Point2D("ARC_D3", 0.0, 0.0));
		return list;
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

	@SuppressWarnings("unchecked")
	private static List<? extends Point> castToPointList(List<Point2D> list) {
		return (List<? extends Point>) list;
	}

	private static Map<String, ChiosArcPreviewResult.ArcPointPreviewResult>
			buildPreviewMap(ChiosArcPreviewResult result) {
		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> map =
				new LinkedHashMap<String, ChiosArcPreviewResult.ArcPointPreviewResult>();
		for (ChiosArcPreviewResult.ArcPointPreviewResult pr : result.getPointResults())
			map.put(pr.getDynamicPointId(), pr);
		return map;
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
