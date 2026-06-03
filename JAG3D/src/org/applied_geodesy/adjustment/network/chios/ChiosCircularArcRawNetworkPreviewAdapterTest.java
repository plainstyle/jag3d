/***********************************************************************
 * CHIOS Stage 14F gate: circular arc raw-network preview adapter test.
 *
 * Proves that the read-only preview adapter can inspect a raw JAG3D
 * NetworkAdjustment, classify arc dynamic points, build an isolated
 * preview project, run preview, and return results without mutating
 * the raw network.
 *
 * Gate sections:
 *  1.  Straight-line VPW300 production preview still succeeds.
 *  2.  Straight-line VPW300 production writeback still succeeds.
 *  3.  Circular arc config loads through the alignment registry.
 *  4.  Circular arc raw-network preview succeeds on a controlled raw network.
 *  5.  Raw-network preview returns derived E/N and adjusted chainage.
 *  6.  Preview causes no raw network mutation.
 *  7.  Stable/reference points remain unchanged after preview.
 *  8.  Ordinary observations remain unchanged after preview.
 *  9.  Wrong alignment id rejects with no mutation.
 * 10.  Missing dynamic target rejects with no mutation.
 * 11.  Unsupported circular arc observation layout rejects with no mutation.
 * 12.  Circular arc normal writeback remains disabled.
 * 13.  Circular arc GUI writeback remains disabled.
 * 14.  No implicit VPW300 fallback is introduced.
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

public class ChiosCircularArcRawNetworkPreviewAdapterTest {

	private static final double ATOL      = 1.0e-6;
	private static final double SOLVE_TOL = 1.0e-4;
	private static int failures = 0;

	// Arc constants (same as ChiosArcProjectFactory)
	private static final double CENTER_E  = ChiosArcProjectFactory.CENTER_E;
	private static final double CENTER_N  = ChiosArcProjectFactory.CENTER_N;
	private static final double RADIUS    = ChiosArcProjectFactory.RADIUS;
	private static final double SWEEP     = ChiosArcProjectFactory.SWEEP;
	private static final double ARC_LEN   = ChiosArcProjectFactory.ARC_LEN;

	private static final double STABLE1_E = ChiosArcProjectFactory.STABLE1_E;
	private static final double STABLE1_N = ChiosArcProjectFactory.STABLE1_N;
	private static final double STABLE2_E = ChiosArcProjectFactory.STABLE2_E;
	private static final double STABLE2_N = ChiosArcProjectFactory.STABLE2_N;

	private static final double S1_CHAINAGE = ChiosArcProjectFactory.S1_CHAINAGE;
	private static final double S2_CHAINAGE = ChiosArcProjectFactory.S2_CHAINAGE;
	private static final double S3_CHAINAGE = ChiosArcProjectFactory.S3_CHAINAGE;

	public static void main(String[] args) throws Exception {
		testStraightLinePreviewStillSucceeds();
		testStraightLineWritebackStillSucceeds();
		testCircularArcConfigLoadsViaRegistry();
		testRawNetworkPreviewSucceeds();
		testRawNetworkPreviewReturnsDerivedValues();
		testPreviewCausesNoRawNetworkMutation();
		testStablePointsRemainUnchanged();
		testOrdinaryObservationsRemainUnchanged();
		testWrongAlignmentIdRejectsNoMutation();
		testMissingDynamicTargetRejectsNoMutation();
		testUnsupportedObservationLayoutRejectsNoMutation();
		testCircularArcNormalWritebackRemainsDisabled();
		testCircularArcGuiWritebackRemainsDisabled();
		testNoImplicitVpw300Fallback();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println(
					"CHIOS CIRCULAR ARC RAW-NETWORK PREVIEW ADAPTER GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Straight-line VPW300 production preview still succeeds ----------

	private static void testStraightLinePreviewStillSucceeds() throws Exception {
		System.out.println(
				"=== 1. Straight-line VPW300 production preview still succeeds ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture =
				ChiosVPW300FixtureReader.load();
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

	// ---- 2. Straight-line VPW300 production writeback still succeeds --------

	private static void testStraightLineWritebackStillSucceeds() throws Exception {
		System.out.println(
				"\n=== 2. Straight-line VPW300 production writeback still succeeds ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture =
				ChiosVPW300FixtureReader.load();
		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.execute(
						fixture.getNetwork(), fixture.getAlignment());
		checkTrue("straight-line execute converges",
				result.getAdjustmentResult().isConverged());
	}

	// ---- 3. Circular arc config loads through the alignment registry --------

	private static void testCircularArcConfigLoadsViaRegistry() {
		System.out.println(
				"\n=== 3. Circular arc config loads through the alignment registry ===");
		ChiosAlignmentConfig config = ChiosAlignmentConfig.circularArc(
				"TEST_ARC", CENTER_E, CENTER_N, RADIUS, 0.0, SWEEP,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);

		checkTrue("config kind is CIRCULAR_ARC",
				config.getKind() == ChiosAlignmentConfig.Kind.CIRCULAR_ARC);

		ChiosAlignment alignment = ChiosAlignmentRegistry.create(config);
		checkTrue("registry returns a ChiosCircularArcAlignment",
				alignment instanceof ChiosCircularArcAlignment);

		ChiosCircularArcAlignment arc = (ChiosCircularArcAlignment) alignment;
		checkTrue("alignment name matches",
				"TEST_ARC".equals(arc.getAlignmentName()));
		checkClose("center Easting matches", arc.getCenterEasting(), CENTER_E);
		checkClose("center Northing matches", arc.getCenterNorthing(), CENTER_N);
		checkClose("radius matches", arc.getRadius(), RADIUS);
	}

	// ---- 4. Circular arc raw-network preview succeeds -----------------------

	private static void testRawNetworkPreviewSucceeds() throws Exception {
		System.out.println(
				"\n=== 4. Circular arc raw-network preview succeeds on controlled raw network ===");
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

	// ---- 5. Preview returns derived E/N and adjusted chainage ---------------

	private static void testRawNetworkPreviewReturnsDerivedValues() throws Exception {
		System.out.println(
				"\n=== 5. Raw-network preview returns derived E/N and adjusted chainage ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		ChiosArcPreviewResult result = runAdapter(fixture);

		// Derived E/N must be finite and non-zero
		for (ChiosArcPreviewResult.ArcPointPreviewResult pt : result.getPointResults()) {
			checkTrue(pt.getDynamicPointId() + " derived Easting is finite",
					Double.isFinite(pt.getDerivedEasting()));
			checkTrue(pt.getDynamicPointId() + " derived Northing is finite",
					Double.isFinite(pt.getDerivedNorthing()));
			checkTrue(pt.getDynamicPointId() + " derived Easting != 0",
					Math.abs(pt.getDerivedEasting()) > 1.0);
			checkTrue(pt.getDynamicPointId() + " derived Northing != 0",
					Math.abs(pt.getDerivedNorthing()) > 1.0);

			// All derived points must lie on the nominal arc (radial dist ≈ R)
			double radialDist = Math.hypot(
					pt.getDerivedEasting()  - CENTER_E,
					pt.getDerivedNorthing() - CENTER_N);
			checkClose(pt.getDynamicPointId() + " lies on arc (radial dist = R)",
					radialDist, RADIUS);
		}

		// Chainages must be positive and strictly increasing
		List<ChiosArcPreviewResult.ArcPointPreviewResult> pts =
				result.getPointResults();
		checkEquals("preview has exactly 3 point results",
				Integer.valueOf(pts.size()), Integer.valueOf(3));
		for (ChiosArcPreviewResult.ArcPointPreviewResult pt : pts)
			checkTrue(pt.getDynamicPointId() + " adjusted chainage > 0",
					pt.getAdjustedChainage() > 0.0);
		checkTrue("adjusted chainages are strictly increasing",
				pts.get(0).getAdjustedChainage() < pts.get(1).getAdjustedChainage()
				&& pts.get(1).getAdjustedChainage() < pts.get(2).getAdjustedChainage());

		// Shared radial offset converges to 0 for exact synthetic geometry
		checkTrue("shared radial offset is finite",
				Double.isFinite(result.getSharedRadialOffset()));
		checkClose("shared radial offset converges to 0 (exact geometry)",
				result.getSharedRadialOffset(), 0.0);
	}

	// ---- 6. Preview causes no raw network mutation --------------------------

	private static void testPreviewCausesNoRawNetworkMutation() throws Exception {
		System.out.println(
				"\n=== 6. Preview causes no raw network mutation ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> snapshot = snapshotPoints(fixture.rawNetwork);

		runAdapter(fixture);

		checkNetworkUnchanged("raw network after arc preview",
				fixture.rawNetwork, snapshot);
	}

	// ---- 7. Stable/reference points remain unchanged ------------------------

	private static void testStablePointsRemainUnchanged() throws Exception {
		System.out.println(
				"\n=== 7. Stable/reference points remain unchanged after preview ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		double beforeS1X  = fixture.rawS1.getX();
		double beforeS1Y  = fixture.rawS1.getY();
		double beforeS1X0 = fixture.rawS1.getX0();
		double beforeS1Y0 = fixture.rawS1.getY0();
		double beforeS2X  = fixture.rawS2.getX();
		double beforeS2Y  = fixture.rawS2.getY();

		runAdapter(fixture);

		checkClose("rawS1 X unchanged", fixture.rawS1.getX(),  beforeS1X);
		checkClose("rawS1 Y unchanged", fixture.rawS1.getY(),  beforeS1Y);
		checkClose("rawS1 X0 unchanged", fixture.rawS1.getX0(), beforeS1X0);
		checkClose("rawS1 Y0 unchanged", fixture.rawS1.getY0(), beforeS1Y0);
		checkClose("rawS2 X unchanged", fixture.rawS2.getX(),  beforeS2X);
		checkClose("rawS2 Y unchanged", fixture.rawS2.getY(),  beforeS2Y);
	}

	// ---- 8. Ordinary observations remain unchanged --------------------------

	private static void testOrdinaryObservationsRemainUnchanged() throws Exception {
		System.out.println(
				"\n=== 8. Ordinary observations remain unchanged after preview ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();

		// Snapshot all raw observation a priori values
		List<double[]> obsSnapshot = snapshotObservations(fixture.rawNetwork);

		runAdapter(fixture);

		// Verify all observations' a priori values are unchanged
		List<org.applied_geodesy.adjustment.network.observation.Observation> rawObs =
				readProjectObservations(fixture.rawNetwork);
		checkEquals("observation count unchanged",
				Integer.valueOf(rawObs.size()), Integer.valueOf(obsSnapshot.size()));
		for (int i = 0; i < rawObs.size(); i++) {
			checkClose("observation[" + i + "] value unchanged",
					rawObs.get(i).getValueApriori(), obsSnapshot.get(i)[0]);
		}
	}

	// ---- 9. Wrong alignment id rejects with no mutation ---------------------

	private static void testWrongAlignmentIdRejectsNoMutation() throws Exception {
		System.out.println(
				"\n=== 9. Wrong alignment id rejects with no mutation ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> snapshot = snapshotPoints(fixture.rawNetwork);

		ChiosCircularArcAlignment correctArc = buildTestArc("TEST_ARC");
		List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> specs =
				buildDynamicSpecs();

		boolean threw = false;
		try {
			ChiosCircularArcReadOnlyPreviewAdapter.preview(
					fixture.rawNetwork, correctArc, "WRONG_ALIGNMENT_ID", specs);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("wrong alignment id throws IllegalArgumentException", threw);
		checkNetworkUnchanged(
				"raw network unchanged after wrong-id rejection",
				fixture.rawNetwork, snapshot);

		// Wrong arc name (not matching expectedAlignmentId) also rejects
		ChiosCircularArcAlignment wrongArc = buildTestArc("WRONG_ARC");
		boolean threw2 = false;
		try {
			ChiosCircularArcReadOnlyPreviewAdapter.preview(
					fixture.rawNetwork, wrongArc, "TEST_ARC", specs);
		} catch (IllegalArgumentException e) {
			threw2 = true;
		}
		checkTrue("arc with wrong name rejects when expectedAlignmentId = 'TEST_ARC'",
				threw2);
		checkNetworkUnchanged(
				"raw network unchanged after wrong-arc-name rejection",
				fixture.rawNetwork, snapshot);
	}

	// ---- 10. Missing dynamic target rejects with no mutation ----------------

	private static void testMissingDynamicTargetRejectsNoMutation() throws Exception {
		System.out.println(
				"\n=== 10. Missing dynamic target rejects with no mutation ===");
		RawNetworkFixture fixture = buildControlledRawNetwork();
		Map<Point, double[]> snapshot = snapshotPoints(fixture.rawNetwork);

		ChiosCircularArcAlignment arc = buildTestArc("TEST_ARC");

		// Spec references a point name that is NOT in the raw network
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
			ChiosCircularArcReadOnlyPreviewAdapter.preview(
					fixture.rawNetwork, arc, "TEST_ARC", badSpecs);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("missing dynamic target throws IllegalArgumentException", threw);
		checkNetworkUnchanged(
				"raw network unchanged after missing-target rejection",
				fixture.rawNetwork, snapshot);
	}

	// ---- 11. Unsupported observation layout rejects -------------------------

	private static void testUnsupportedObservationLayoutRejectsNoMutation()
			throws Exception {
		System.out.println(
				"\n=== 11. Unsupported circular arc observation layout rejects ===");

		// Build a raw network with a SlopeDistance observation involving a dynamic point
		NetworkAdjustment rawNetwork = new NetworkAdjustment();

		ChiosCircularArcAlignment arc = buildTestArc("TEST_ARC");
		ChiosCircularArcAlignment.ArcPoint p1 = arc.pointAt(S1_CHAINAGE, 0.0);

		// Stable and dynamic plain points
		Point2D rawS1 = new Point2D("ARC_S1", STABLE1_N, STABLE1_E);
		Point2D rawS2 = new Point2D("ARC_S2", STABLE2_N, STABLE2_E);
		Point2D rawD1 = new Point2D("ARC_D1", p1.getNorthing(), p1.getEasting());

		double sigma = 0.001;
		// One supported direction (gives D1 its first observation)
		Direction dir = new Direction(1, rawS1, rawD1, 0.0, 0.0, 0.0, sigma, 0.0);
		dir.setValueApriori(dir.getValueAposteriori());

		// One UNSUPPORTED observation (SlopeDistance) involving the dynamic point
		SlopeDistance slope = new SlopeDistance(2, rawS1, rawD1, 0.0, 0.0, 100.0,
				sigma, 0.0);

		rawNetwork.addReferencePoint(rawS1, null);
		rawNetwork.addReferencePoint(rawS2, null);
		rawNetwork.addNewPoint(rawD1, null);

		Map<Point, double[]> snapshot = snapshotPoints(rawNetwork);

		List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> specs =
				new ArrayList<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec>();
		specs.add(new ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec(
				"ARC_D1", S1_CHAINAGE));

		boolean threw = false;
		try {
			ChiosCircularArcReadOnlyPreviewAdapter.preview(
					rawNetwork, arc, "TEST_ARC", specs);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("unsupported observation type throws IllegalArgumentException", threw);
		checkNetworkUnchanged(
				"raw network unchanged after unsupported-type rejection",
				rawNetwork, snapshot);
	}

	// ---- 12. Circular arc normal writeback remains disabled -----------------

	private static void testCircularArcNormalWritebackRemainsDisabled()
			throws Exception {
		System.out.println(
				"\n=== 12. Circular arc normal writeback remains disabled ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture =
				ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildTestArc("ARC_CCW");

		boolean previewThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(
					fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			previewThrew = true;
		}
		checkTrue(
				"ChiosReadWriteAdapterWorkflowService.preview still throws for arc",
				previewThrew);

		boolean executeThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(
					fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			executeThrew = true;
		}
		checkTrue(
				"ChiosReadWriteAdapterWorkflowService.execute still throws for arc",
				executeThrew);

		checkTrue("supportsWriteback(arc) = false",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false (unchanged)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
	}

	// ---- 13. Circular arc GUI writeback remains disabled --------------------

	private static void testCircularArcGuiWritebackRemainsDisabled()
			throws Exception {
		System.out.println(
				"\n=== 13. Circular arc GUI writeback remains disabled ===");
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
		checkTrue("ChiosGuiWorkflowService.runPreview throws for arc",
				guiPreviewThrew);
		checkTrue("GUI has no pending writeback after rejected arc preview",
				!guiService.hasPendingWriteBack());
		checkTrue("GUI pending result is null after rejected arc preview",
				guiService.getPendingResult() == null);
	}

	// ---- 14. No implicit VPW300 fallback ------------------------------------

	private static void testNoImplicitVpw300Fallback() {
		System.out.println(
				"\n=== 14. No implicit VPW300 fallback is introduced ===");
		ChiosCircularArcAlignment arc = buildTestArc("ARC_CCW");

		checkTrue("arc is not an instance of AlignmentParameters",
				!((ChiosAlignment) arc
						instanceof ChiosStraightProjectSpec.AlignmentParameters));

		checkTrue("supportsPreview(arc) = true (explicit arc preview path)",
				ChiosAlignmentCapability.supportsPreview(arc));

		checkTrue("supportsWriteback(arc) = false (not a VPW300 fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));

		// Adapter rejects null rawNetwork — no silent pass-through
		boolean nullNetworkThrew = false;
		try {
			ChiosCircularArcReadOnlyPreviewAdapter.preview(
					null, arc, "ARC_CCW", buildDynamicSpecs());
		} catch (IllegalArgumentException e) {
			nullNetworkThrew = true;
		}
		checkTrue("null rawNetwork throws", nullNetworkThrew);

		// Adapter rejects null arc
		boolean nullArcThrew = false;
		try {
			ChiosCircularArcReadOnlyPreviewAdapter.preview(
					new NetworkAdjustment(), null, "ARC_CCW", buildDynamicSpecs());
		} catch (IllegalArgumentException e) {
			nullArcThrew = true;
		}
		checkTrue("null arc throws", nullArcThrew);

		// VPW300 straight-line capabilities are unchanged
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

	// ====================================================================
	// Controlled raw network fixture
	// ====================================================================

	private static final class RawNetworkFixture {
		NetworkAdjustment rawNetwork;
		Point2D rawS1, rawS2;
		Point2D rawD1, rawD2, rawD3;
	}

	/**
	 * Builds a controlled raw NetworkAdjustment that mirrors the geometry of
	 * ChiosArcProjectFactory.createCCWArcProject() but uses plain Point2D and
	 * standard Direction/HorizontalDistance observations.  This is the "raw"
	 * input that the adapter must inspect and classify without mutation.
	 *
	 * Arc: centre (1000,2000), R=100m, CCW, start=0, sweep=π/2
	 * Stable: ARC_S1=(1500,2000), ARC_S2=(1000,2300)
	 * Dynamic: ARC_D1 (s=L/4), ARC_D2 (s=L/2), ARC_D3 (s=3L/4)
	 *
	 * Observations:
	 *   Directions from S1:      S1→D1, S1→D2, S1→D3
	 *   HorizDistances:          S1→D1, S1→D2, S1→D3, D1→D2, D2→S1
	 *   Ordinary (stable-only):  S1→S2  (direction)
	 */
	private static RawNetworkFixture buildControlledRawNetwork() {
		ChiosCircularArcAlignment arc = buildTestArc("TEST_ARC");

		// Exact arc positions of dynamic points
		ChiosCircularArcAlignment.ArcPoint p1 = arc.pointAt(S1_CHAINAGE, 0.0);
		ChiosCircularArcAlignment.ArcPoint p2 = arc.pointAt(S2_CHAINAGE, 0.0);
		ChiosCircularArcAlignment.ArcPoint p3 = arc.pointAt(S3_CHAINAGE, 0.0);

		// Stable plain points (JAG3D: X=Northing, Y=Easting)
		Point2D rawS1 = new Point2D("ARC_S1", STABLE1_N, STABLE1_E);
		Point2D rawS2 = new Point2D("ARC_S2", STABLE2_N, STABLE2_E);

		// Dynamic plain points at exact arc positions
		Point2D rawD1 = new Point2D("ARC_D1", p1.getNorthing(), p1.getEasting());
		Point2D rawD2 = new Point2D("ARC_D2", p2.getNorthing(), p2.getEasting());
		Point2D rawD3 = new Point2D("ARC_D3", p3.getNorthing(), p3.getEasting());

		double sigma = 0.001;

		// Directions from S1 to dynamic points (arc-involving)
		Direction dirS1D1 = new Direction(1, rawS1, rawD1, 0.0, 0.0, 0.0, sigma, 0.0);
		dirS1D1.setValueApriori(dirS1D1.getValueAposteriori());

		Direction dirS1D2 = new Direction(2, rawS1, rawD2, 0.0, 0.0, 0.0, sigma, 0.0);
		dirS1D2.setValueApriori(dirS1D2.getValueAposteriori());

		Direction dirS1D3 = new Direction(3, rawS1, rawD3, 0.0, 0.0, 0.0, sigma, 0.0);
		dirS1D3.setValueApriori(dirS1D3.getValueAposteriori());

		// Distances (arc-involving)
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

		// Ordinary stable-to-stable direction (must be ignored by adapter)
		Direction ordinaryS1S2 = new Direction(
				9, rawS1, rawS2, 0.0, 0.0, 0.0, sigma, 0.0);
		ordinaryS1S2.setValueApriori(ordinaryS1S2.getValueAposteriori());

		// Build raw network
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

		RawNetworkFixture fixture = new RawNetworkFixture();
		fixture.rawNetwork = rawNetwork;
		fixture.rawS1 = rawS1;
		fixture.rawS2 = rawS2;
		fixture.rawD1 = rawD1;
		fixture.rawD2 = rawD2;
		fixture.rawD3 = rawD3;
		return fixture;
	}

	private static ChiosArcPreviewResult runAdapter(RawNetworkFixture fixture) {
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
			Field field = NetworkAdjustment.class.getDeclaredField(
					"projectObservations");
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

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok) failures++;
		System.out.printf("  [%s] %-60s got=%s  expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL);
	}

	private static void checkClose(String what, double got, double expected,
			double tol) {
		double err = Math.abs(got - expected);
		boolean ok = Double.isFinite(got) && err <= tol;
		if (!ok) failures++;
		System.out.printf(
				"  [%s] %-60s got=% .10e  expected=% .10e  |Δ|=% .2e%n",
				ok ? "PASS" : "FAIL", what, got, expected, err);
	}
}
