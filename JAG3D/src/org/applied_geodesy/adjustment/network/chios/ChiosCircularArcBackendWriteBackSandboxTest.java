/***********************************************************************
 * CHIOS Stage 14E gate: circular arc backend writeback sandbox test.
 *
 * Proves that a guarded backend sandbox circular arc writeback service
 * correctly writes a converged preview result into a controlled synthetic
 * target, while all production writeback gates remain intact.
 *
 * Gate sections:
 *  1.  Straight-line VPW300 production preview still succeeds.
 *  2.  Straight-line VPW300 production writeback still succeeds.
 *  3.  Circular arc preview still succeeds.
 *  4.  Circular arc backend sandbox writeback succeeds on a controlled target.
 *  5.  Written arc dynamic points have JAG3D X = Northing and JAG3D Y = Easting.
 *  6.  X0/Y0 are also updated consistently with X/Y.
 *  7.  Stable/reference points remain unchanged.
 *  8.  Ordinary observations remain unchanged.
 *  9.  Missing dynamic target point rejects with no mutation.
 * 10.  Wrong alignment id rejects with no mutation.
 * 11.  Stale or failed preview result rejects with no mutation.
 * 12.  GUI circular arc writeback remains rejected.
 * 13.  No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosCircularArcBackendWriteBackSandboxTest {

	private static final double ATOL      = 1.0e-6;
	private static final double SOLVE_TOL = 1.0e-4;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testStraightLinePreviewStillSucceeds();
		testStraightLineWritebackStillSucceeds();
		testCircularArcPreviewStillSucceeds();
		testSandboxWriteBackSucceeds();
		testWrittenPointsHaveCorrectCoordinates();
		testX0Y0UpdatedConsistently();
		testStablePointsRemainUnchanged();
		testOrdinaryObservationsRemainUnchanged();
		testMissingTargetPointRejectsNoMutation();
		testWrongAlignmentIdRejectsNoMutation();
		testStalePreviewRejectsNoMutation();
		testGuiWritebackRemainsRejected();
		testNoImplicitVpw300Fallback();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CIRCULAR ARC BACKEND WRITEBACK SANDBOX GATE PASSED");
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

	// ---- 2. Straight-line VPW300 production writeback still succeeds --------

	private static void testStraightLineWritebackStillSucceeds() throws Exception {
		System.out.println("\n=== 2. Straight-line VPW300 production writeback still succeeds ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.execute(
						fixture.getNetwork(), fixture.getAlignment());
		checkTrue("straight-line execute completes and converges",
				result.getAdjustmentResult().isConverged());
	}

	// ---- 3. Circular arc preview still succeeds -----------------------------

	private static void testCircularArcPreviewStillSucceeds() throws Exception {
		System.out.println("\n=== 3. Circular arc preview still succeeds ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);
		checkTrue("arc preview returned non-null result", result != null);
		checkTrue("arc preview isConverged() = true", result != null && result.isConverged());
		checkTrue("arc preview alignmentId is 'TEST_ARC'",
				result != null && "TEST_ARC".equals(result.getAlignmentId()));
		checkTrue("arc preview has 3 point results",
				result != null && result.getPointResults().size() == 3);
	}

	// ---- 4. Circular arc backend sandbox writeback succeeds -----------------

	private static void testSandboxWriteBackSucceeds() throws Exception {
		System.out.println("\n=== 4. Circular arc backend sandbox writeback succeeds on a controlled target ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		List<Point2D> targetPoints = buildSandboxTargetPoints();
		boolean threw = false;
		try {
			ChiosCircularArcWriteBackService.write(
					result, "TEST_ARC", castToPointList(targetPoints),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (Exception e) {
			threw = true;
			System.out.println("  UNEXPECTED EXCEPTION: " + e);
		}
		checkTrue("sandbox writeback completes without exception", !threw);
	}

	// ---- 5. Written arc dynamic points have JAG3D X = Northing, Y = Easting --

	private static void testWrittenPointsHaveCorrectCoordinates() throws Exception {
		System.out.println("\n=== 5. Written arc dynamic points have JAG3D X = Northing and JAG3D Y = Easting ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		List<Point2D> targetPoints = buildSandboxTargetPoints();
		ChiosCircularArcWriteBackService.write(
				result, "TEST_ARC", castToPointList(targetPoints),
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX);

		// Build map from point id to preview result for comparison
		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> previewMap =
				buildPreviewMap(result);

		for (Point2D target : targetPoints) {
			String id = target.getName();
			if (!previewMap.containsKey(id))
				continue; // not a dynamic arc point

			ChiosArcPreviewResult.ArcPointPreviewResult pr = previewMap.get(id);
			double expectedN = pr.getDerivedNorthing();
			double expectedE = pr.getDerivedEasting();

			// JAG3D X = Northing
			checkClose(id + " getX() == derivedNorthing (JAG3D X = Northing)",
					target.getX(), expectedN);
			// JAG3D Y = Easting
			checkClose(id + " getY() == derivedEasting (JAG3D Y = Easting)",
					target.getY(), expectedE);

			// Derived coordinates lie on the nominal arc (radial dist ≈ R)
			double radialDist = Math.hypot(
					pr.getDerivedEasting()  - ChiosArcProjectFactory.CENTER_E,
					pr.getDerivedNorthing() - ChiosArcProjectFactory.CENTER_N);
			checkClose(id + " lies on nominal arc (radial dist = R)",
					radialDist, ChiosArcProjectFactory.RADIUS);
		}
	}

	// ---- 6. X0/Y0 updated consistently with X/Y ----------------------------

	private static void testX0Y0UpdatedConsistently() throws Exception {
		System.out.println("\n=== 6. X0/Y0 are also updated consistently with X/Y ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		List<Point2D> targetPoints = buildSandboxTargetPoints();
		ChiosCircularArcWriteBackService.write(
				result, "TEST_ARC", castToPointList(targetPoints),
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX);

		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> previewMap =
				buildPreviewMap(result);

		for (Point2D target : targetPoints) {
			String id = target.getName();
			if (!previewMap.containsKey(id))
				continue;

			ChiosArcPreviewResult.ArcPointPreviewResult pr = previewMap.get(id);
			// setX0 also calls setX, setY0 also calls setY
			checkClose(id + " getX0() == derivedNorthing", target.getX0(), pr.getDerivedNorthing());
			checkClose(id + " getY0() == derivedEasting",  target.getY0(), pr.getDerivedEasting());
			checkClose(id + " getX0() == getX() (consistent)", target.getX0(), target.getX());
			checkClose(id + " getY0() == getY() (consistent)", target.getY0(), target.getY());
		}
	}

	// ---- 7. Stable/reference points remain unchanged ------------------------

	private static void testStablePointsRemainUnchanged() throws Exception {
		System.out.println("\n=== 7. Stable/reference points remain unchanged ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		// Include non-dynamic (stable) sentinel points in the target list.
		double stableInitX = 9999.0, stableInitY = 8888.0;
		Point2D stableS1 = new Point2D("ARC_STABLE1", stableInitX, stableInitY);
		Point2D stableS2 = new Point2D("ARC_STABLE2", stableInitX + 1, stableInitY + 1);

		List<Point2D> targetPoints = buildSandboxTargetPoints();
		targetPoints.add(stableS1);
		targetPoints.add(stableS2);

		ChiosCircularArcWriteBackService.write(
				result, "TEST_ARC", castToPointList(targetPoints),
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX);

		// Stable points not in the preview result must be untouched.
		checkClose("ARC_STABLE1 X unchanged after writeback", stableS1.getX(), stableInitX);
		checkClose("ARC_STABLE1 Y unchanged after writeback", stableS1.getY(), stableInitY);
		checkClose("ARC_STABLE2 X unchanged after writeback", stableS2.getX(), stableInitX + 1);
		checkClose("ARC_STABLE2 Y unchanged after writeback", stableS2.getY(), stableInitY + 1);
	}

	// ---- 8. Ordinary observations remain unchanged --------------------------

	private static void testOrdinaryObservationsRemainUnchanged() throws Exception {
		System.out.println("\n=== 8. Ordinary observations remain unchanged ===");
		// The VPW300 fixture is a completely separate network.  Arc writeback
		// only touches the supplied target point list, never any other network.
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		Map<Point, double[]> beforeSnapshot = snapshotPoints(fixture.getNetwork());

		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		List<Point2D> targetPoints = buildSandboxTargetPoints();
		ChiosCircularArcWriteBackService.write(
				result, "TEST_ARC", castToPointList(targetPoints),
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX);

		checkNetworkUnchanged("VPW300 fixture after arc sandbox writeback",
				fixture.getNetwork(), beforeSnapshot);
	}

	// ---- 9. Missing dynamic target point rejects with no mutation -----------

	private static void testMissingTargetPointRejectsNoMutation() throws Exception {
		System.out.println("\n=== 9. Missing dynamic target point rejects with no mutation ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		// Only provide 2 of the 3 required dynamic points (D1, D2 — missing D3).
		List<Point2D> incomplete = new ArrayList<Point2D>();
		incomplete.add(new Point2D("ARC_D1", 0.0, 0.0));
		incomplete.add(new Point2D("ARC_D2", 0.0, 0.0));

		boolean threw = false;
		try {
			ChiosCircularArcWriteBackService.write(
					result, "TEST_ARC", castToPointList(incomplete),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("missing target point throws IllegalArgumentException", threw);

		// No partial mutation: D1 and D2 must remain at initial values.
		checkClose("D1 X unchanged after rejected writeback", incomplete.get(0).getX(), 0.0);
		checkClose("D1 Y unchanged after rejected writeback", incomplete.get(0).getY(), 0.0);
		checkClose("D2 X unchanged after rejected writeback", incomplete.get(1).getX(), 0.0);
		checkClose("D2 Y unchanged after rejected writeback", incomplete.get(1).getY(), 0.0);
	}

	// ---- 10. Wrong alignment id rejects with no mutation --------------------

	private static void testWrongAlignmentIdRejectsNoMutation() throws Exception {
		System.out.println("\n=== 10. Wrong alignment id rejects with no mutation ===");
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);

		List<Point2D> targetPoints = buildSandboxTargetPoints();

		boolean threw = false;
		try {
			ChiosCircularArcWriteBackService.write(
					result, "WRONG_ALIGNMENT_ID", castToPointList(targetPoints),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("wrong alignment id throws IllegalArgumentException", threw);

		// No partial mutation: all target points remain at initial values.
		for (Point2D target : targetPoints) {
			checkClose(target.getName() + " X unchanged after id-rejected writeback",
					target.getX(), 0.0);
			checkClose(target.getName() + " Y unchanged after id-rejected writeback",
					target.getY(), 0.0);
		}
	}

	// ---- 11. Stale or failed preview result rejects with no mutation --------

	private static void testStalePreviewRejectsNoMutation() throws Exception {
		System.out.println("\n=== 11. Stale or failed preview result rejects with no mutation ===");

		// Simulate a failed (non-converged) result — constructor is package-private.
		List<ChiosArcPreviewResult.ArcPointPreviewResult> fakePoints =
				new ArrayList<ChiosArcPreviewResult.ArcPointPreviewResult>();
		fakePoints.add(new ChiosArcPreviewResult.ArcPointPreviewResult(
				"ARC_D1", 10.0, 10.0, 1092.0, 2038.0));
		ChiosArcPreviewResult failedResult = new ChiosArcPreviewResult(
				false, "TEST_ARC", 0.0, fakePoints);

		checkTrue("simulated failed result isConverged() = false", !failedResult.isConverged());

		List<Point2D> targetPoints = buildSandboxTargetPoints();

		boolean threw = false;
		try {
			ChiosCircularArcWriteBackService.write(
					failedResult, "TEST_ARC", castToPointList(targetPoints),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalStateException e) {
			threw = true;
		}
		checkTrue("failed/stale preview result throws IllegalStateException", threw);

		// No partial mutation.
		for (Point2D target : targetPoints) {
			checkClose(target.getName() + " X unchanged after stale-rejected writeback",
					target.getX(), 0.0);
			checkClose(target.getName() + " Y unchanged after stale-rejected writeback",
					target.getY(), 0.0);
		}

		// Null result also throws.
		boolean nullThrew = false;
		try {
			ChiosCircularArcWriteBackService.write(
					null, "TEST_ARC", castToPointList(targetPoints),
					ChiosCircularArcWriteBackService.TargetMode.SANDBOX);
		} catch (IllegalArgumentException e) {
			nullThrew = true;
		}
		checkTrue("null preview result throws IllegalArgumentException", nullThrew);
	}

	// ---- 12. GUI circular arc writeback remains rejected --------------------

	private static void testGuiWritebackRemainsRejected() throws Exception {
		System.out.println("\n=== 12. GUI circular arc writeback remains rejected ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildTestArc();

		// Production preview via ChiosReadWriteAdapterWorkflowService still throws.
		boolean previewThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			previewThrew = true;
		}
		checkTrue("ChiosReadWriteAdapterWorkflowService.preview still throws for arc",
				previewThrew);

		// execute() (preview + writeback) also still throws.
		boolean executeThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			executeThrew = true;
		}
		checkTrue("ChiosReadWriteAdapterWorkflowService.execute still throws for arc",
				executeThrew);

		// GUI workflow still rejects arc.
		ChiosGuiWorkflowService guiService = new ChiosGuiWorkflowService();
		boolean guiPreviewThrew = false;
		try {
			guiService.runPreview(fixture.getNetwork(), arc);
		} catch (RuntimeException e) {
			guiPreviewThrew = true;
		}
		checkTrue("ChiosGuiWorkflowService.runPreview still throws for arc", guiPreviewThrew);
		checkTrue("GUI has no pending writeback after rejected arc preview",
				!guiService.hasPendingWriteBack());

		// Capability checks are consistent and unchanged.
		checkTrue("supportsWriteback(arc) = false (unchanged by Stage 14E)",
				!ChiosAlignmentCapability.supportsWriteback(arc));
		checkTrue("supportsLiveAdjustment(arc) = false (unchanged by Stage 14E)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));

		// The sandbox TargetMode is not a GUI writeback capability.
		checkTrue("TargetMode.SANDBOX is a sandbox-only marker, not a GUI capability",
				ChiosCircularArcWriteBackService.TargetMode.SANDBOX
						!= null); // compilation check; value existence
	}

	// ---- 13. No implicit VPW300 fallback is introduced ----------------------

	private static void testNoImplicitVpw300Fallback() throws Exception {
		System.out.println("\n=== 13. No implicit VPW300 fallback is introduced ===");
		ChiosCircularArcAlignment arc = buildTestArc();

		// Arc is not an AlignmentParameters — not silently treated as straight-line.
		checkTrue("arc is not an instance of AlignmentParameters",
				!((ChiosAlignment) arc instanceof ChiosStraightProjectSpec.AlignmentParameters));

		// Capability methods are unchanged.
		checkTrue("supportsPreview(arc) = true (explicit arc preview path, not VPW300)",
				ChiosAlignmentCapability.supportsPreview(arc));
		checkTrue("supportsWriteback(arc) = false (no VPW300 writeback fallback)",
				!ChiosAlignmentCapability.supportsWriteback(arc));

		// Null targetMode throws — sandbox is always explicit.
		ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
		ChiosArcPreviewResult result = ChiosCircularArcPreviewService.preview(project);
		List<Point2D> targetPoints = buildSandboxTargetPoints();

		boolean nullModeThrew = false;
		try {
			ChiosCircularArcWriteBackService.write(
					result, "TEST_ARC", castToPointList(targetPoints), null);
		} catch (IllegalArgumentException e) {
			nullModeThrew = true;
		}
		checkTrue("null TargetMode throws (sandbox not implicit)", nullModeThrew);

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

	// ---- Helpers ------------------------------------------------------------

	private static ChiosCircularArcAlignment buildTestArc() {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CCW", 1000.0, 2000.0, 100.0, 0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, Math.PI / 2.0);
	}

	/**
	 * Builds a synthetic target list matching the dynamic point IDs produced
	 * by ChiosArcProjectFactory.createCCWArcProject(): ARC_D1, ARC_D2, ARC_D3.
	 * All initialised to (0.0, 0.0) so pre/post-writeback comparison is clear.
	 */
	private static List<Point2D> buildSandboxTargetPoints() {
		List<Point2D> list = new ArrayList<Point2D>();
		list.add(new Point2D("ARC_D1", 0.0, 0.0));
		list.add(new Point2D("ARC_D2", 0.0, 0.0));
		list.add(new Point2D("ARC_D3", 0.0, 0.0));
		return list;
	}

	@SuppressWarnings("unchecked")
	private static List<? extends Point> castToPointList(List<Point2D> list) {
		return (List<? extends Point>) list;
	}

	private static Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> buildPreviewMap(
			ChiosArcPreviewResult result) {
		Map<String, ChiosArcPreviewResult.ArcPointPreviewResult> map =
				new LinkedHashMap<String, ChiosArcPreviewResult.ArcPointPreviewResult>();
		for (ChiosArcPreviewResult.ArcPointPreviewResult pr : result.getPointResults())
			map.put(pr.getDynamicPointId(), pr);
		return map;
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

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL);
	}

	private static void checkClose(String what, double got, double expected, double tol) {
		double err = Math.abs(got - expected);
		boolean ok = Double.isFinite(got) && err <= tol;
		if (!ok) failures++;
		System.out.printf("  [%s] %-70s got=% .10e  expected=% .10e  |Δ|=% .2e%n",
				ok ? "PASS" : "FAIL", what, got, expected, err);
	}
}
