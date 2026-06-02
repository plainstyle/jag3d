/***********************************************************************
 * CHIOS Stage 11B: alignment threading gate.
 *
 * Proves that:
 * - The read-only adapter and workflow services operate through the
 *   ChiosAlignment interface without requiring AlignmentParameters directly.
 * - Straight-line VPW300 results are numerically unchanged.
 * - JAG3D X = Northing, JAG3D Y = Easting are preserved after writeback.
 * - Stable points remain unchanged.
 * - Dynamic points remain one-column CHIOS unknowns.
 * - No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosAlignmentThreadingTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC = 266200.000;
	private static final double NC = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testAdapterAcceptsChiosAlignmentInterface();
		testWorkflowAcceptsChiosAlignmentInterface();
		testWorkflowPreviewAcceptsChiosAlignmentInterface();
		testCollectionOfAlignmentsViaInterface();
		testVPW300ResultsUnchangedThroughInterface();
		testStablePointsUnchangedAfterThreadedWriteback();
		testDynamicPointsAreOneColumnUnknowns();
		testWritebackPreservesXNorthingYEasting();
		testNoImplicitFallbackOnWrongAlignmentName();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS ALIGNMENT THREADING GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testAdapterAcceptsChiosAlignmentInterface() {
		System.out.println("=== Adapter accepts ChiosAlignment interface ===");
		// Assign AlignmentParameters to the interface type — the adapter must
		// accept the interface without requiring the concrete class.
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");

		ChiosStraightProjectSpec spec = ChiosReadOnlyNetworkAdapter.inspect(raw.network, alignment);
		checkInt("stable points classified via interface", spec.getStablePoints().size(), 3);
		checkInt("dynamic points classified via interface", spec.getDynamicPoints().size(), 3);
		checkInt("dynamic groups via interface", spec.getDynamicGroups().size(), 1);
		checkEquals("alignment name preserved", spec.getDynamicGroups().get(0).getKey().getAlignmentName(), "VPW300");
		checkTrue("spec alignment implements ChiosAlignment",
				spec.getDynamicGroups().get(0).getAlignmentParameters() instanceof ChiosAlignment);
	}

	private static void testWorkflowAcceptsChiosAlignmentInterface() {
		System.out.println("\n=== Read-write workflow accepts ChiosAlignment interface (execute) ===");
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.execute(raw.network, alignment);
		checkTrue("execute converged via interface", result.getAdjustmentResult().isConverged());
		checkEquals("execute state via interface", result.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("sidecar non-empty", result.getPersistedSidecar() != null && !result.getPersistedSidecar().isEmpty());
		checkStableUnchanged(raw, before);
	}

	private static void testWorkflowPreviewAcceptsChiosAlignmentInterface() {
		System.out.println("\n=== Read-write workflow accepts ChiosAlignment interface (preview) ===");
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(raw.network, alignment);
		checkTrue("preview converged via interface", result.getAdjustmentResult().isConverged());
		checkSnapshot("preview leaves raw network unchanged", raw, before);
	}

	private static void testCollectionOfAlignmentsViaInterface() {
		System.out.println("\n=== Collection<ChiosAlignment> accepted by adapter and workflow ===");
		List<ChiosAlignment> alignments = new ArrayList<ChiosAlignment>();
		alignments.add(straightAlignment());

		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		ChiosStraightProjectSpec spec = new ChiosReadOnlyNetworkAdapter(alignments).inspect(raw.network);
		checkInt("adapter collection: dynamic count", spec.getDynamicPoints().size(), 3);

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(raw.network, (Collection<ChiosAlignment>) alignments);
		checkTrue("workflow collection: converged", result.getAdjustmentResult().isConverged());
	}

	private static void testVPW300ResultsUnchangedThroughInterface() {
		System.out.println("\n=== VPW300 results unchanged when called through ChiosAlignment interface ===");
		// Reference run using the concrete type directly.
		ChiosStraightProjectSpec.AlignmentParameters concrete = straightAlignmentConcrete();
		RawNetwork rawRef = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		ChiosReadWriteAdapterWorkflowService.Result refResult =
				ChiosReadWriteAdapterWorkflowService.execute(rawRef.network, concrete);

		// Interface run — fresh raw network with identical geometry.
		ChiosAlignment iface = straightAlignment();
		RawNetwork rawIface = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		ChiosReadWriteAdapterWorkflowService.Result ifaceResult =
				ChiosReadWriteAdapterWorkflowService.execute(rawIface.network, iface);

		ChiosGroupResult refGroup = refResult.getAdjustmentResult().getGroupResults().get(0);
		ChiosGroupResult ifaceGroup = ifaceResult.getAdjustmentResult().getGroupResults().get(0);
		checkExact("bHat identical via interface", ifaceGroup.getBHat(), refGroup.getBHat());
		checkClose("bHat matches VPW300 truth",
				ifaceGroup.getBHat(), ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);

		for (ChiosPointResult refPt : refResult.getAdjustmentResult().getAllPointResults()) {
			ChiosPointResult ifacePt = findPointResult(ifaceResult.getAdjustmentResult(), refPt.getPointName());
			checkExact(refPt.getPointName() + " adjusted Easting identical via interface",
					ifacePt.getAdjustedEasting(), refPt.getAdjustedEasting());
			checkExact(refPt.getPointName() + " derived Northing identical via interface",
					ifacePt.getDerivedNorthing(), refPt.getDerivedNorthing());
		}
	}

	private static void testStablePointsUnchangedAfterThreadedWriteback() {
		System.out.println("\n=== Stable points unchanged after writeback via interface ===");
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		ChiosReadWriteAdapterWorkflowService.execute(raw.network, alignment);

		checkPointUnchanged("stable A", raw.stableA, before);
		checkPointUnchanged("stable B", raw.stableB, before);
		checkPointUnchanged("stable C", raw.stableC, before);
	}

	private static void testDynamicPointsAreOneColumnUnknowns() {
		System.out.println("\n=== Dynamic points are one-column CHIOS unknowns via interface ===");
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(raw.network, alignment);
		ChiosStraightProjectFactory.Project project = result.getProject();

		checkInt("dynamic count", project.getDynamicPoints().size(), 3);
		checkInt("intercept count", project.getIntercepts().size(), 1);
		checkInt("total unknowns",
				project.getNetworkAdjustment().getNumberOfUnknownParameters(),
				project.getDynamicPoints().size() + project.getIntercepts().size());

		int prevCol = -1;
		for (DynamicPoint2D dp : project.getDynamicPoints()) {
			checkEquals(dp.getName() + " parameter type",
					dp.getParameterType(), ParameterType.POINT2D_DYNAMIC);
			checkTrue(dp.getName() + " has live column", dp.getColInJacobiMatrix() >= 0);
			if (prevCol >= 0)
				checkInt(dp.getName() + " follows previous column",
						dp.getColInJacobiMatrix() - prevCol, 1);
			prevCol = dp.getColInJacobiMatrix();
		}

		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		checkInt("intercept follows dynamic columns", intercept.getColInJacobiMatrix() - prevCol, 1);

		for (Point2D stablePoint : project.getStablePoints())
			checkTrue("stable " + stablePoint.getName() + " reference col < 0",
					stablePoint.getColInJacobiMatrix() < 0);
	}

	private static void testWritebackPreservesXNorthingYEasting() {
		System.out.println("\n=== Writeback preserves JAG3D X=Northing Y=Easting via interface ===");
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.execute(raw.network, alignment);
		ChiosAdjustmentResult adjustmentResult = result.getAdjustmentResult();

		checkDynamicWriteBack(raw.dyn589, findPointResult(adjustmentResult, raw.dyn589.getName()));
		checkDynamicWriteBack(raw.dyn600, findPointResult(adjustmentResult, raw.dyn600.getName()));
		checkDynamicWriteBack(raw.dyn612, findPointResult(adjustmentResult, raw.dyn612.getName()));
	}

	private static void testNoImplicitFallbackOnWrongAlignmentName() {
		System.out.println("\n=== No implicit fallback: wrong alignment name fails safely ===");
		ChiosAlignment wrongAlignment = new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW301",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(raw.network, wrongAlignment);
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("wrong alignment name throws without mutation", threw);
		checkSnapshot("wrong-alignment-name", raw, before);
	}

	// -------------------------------------------------------------------------
	// Helpers
	// -------------------------------------------------------------------------

	private static ChiosAlignment straightAlignment() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
	}

	private static ChiosStraightProjectSpec.AlignmentParameters straightAlignmentConcrete() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
	}

	private static RawNetwork buildRawNetwork(String name589, String name600, String name612) {
		RawNetwork raw = new RawNetwork();
		raw.network = new NetworkAdjustment();

		raw.stableA = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA, ChiosStraightProjectFactory.VPW300_EA);
		raw.stableB = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB, ChiosStraightProjectFactory.VPW300_EB);
		raw.stableC = new Point2D("VPW300-C", NC, EC);

		raw.dyn589 = new Point2D(name589, ChiosStraightProjectFactory.northing(E589), E589);
		raw.dyn600 = new Point2D(name600, ChiosStraightProjectFactory.northing(E600), E600);
		raw.dyn612 = new Point2D(name612, ChiosStraightProjectFactory.northing(E612), E612);

		new Direction(1, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(2, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		new Direction(3, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(4, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
		new Direction(5, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(6, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0);
		new Direction(7, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(8, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0);
		new Direction(9, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(10, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0);
		new Direction(11, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(12, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0);
		new Direction(13, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(14, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0);

		addNewPoint(raw.network, raw.stableA);
		addNewPoint(raw.network, raw.stableB);
		addNewPoint(raw.network, raw.stableC);
		addNewPoint(raw.network, raw.dyn589);
		addNewPoint(raw.network, raw.dyn600);
		addNewPoint(raw.network, raw.dyn612);

		return raw;
	}

	private static void addNewPoint(NetworkAdjustment network, Point2D point) {
		if (!network.addNewPoint(point, null))
			throw new IllegalStateException("Failed to add raw point: " + point.getName());
	}

	private static void checkDynamicWriteBack(Point2D rawPoint, ChiosPointResult pointResult) {
		checkClose(rawPoint.getName() + " adjusted Easting in JAG3D Y",
				rawPoint.getY(), pointResult.getAdjustedEasting(), ATOL);
		checkClose(rawPoint.getName() + " derived Northing in JAG3D X",
				rawPoint.getX(), pointResult.getDerivedNorthing(), ATOL);
		checkClose(rawPoint.getName() + " persisted Easting in Y0",
				rawPoint.getY0(), pointResult.getAdjustedEasting(), ATOL);
		checkClose(rawPoint.getName() + " persisted Northing in X0",
				rawPoint.getX0(), pointResult.getDerivedNorthing(), ATOL);
		checkClose(rawPoint.getName() + " X=N from straight alignment",
				rawPoint.getX(), ChiosStraightProjectFactory.northing(rawPoint.getY()), SOLVE_TOL);
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String pointName) {
		for (ChiosPointResult pointResult : result.getAllPointResults())
			if (pointResult.getPointName().equals(pointName))
				return pointResult;
		throw new IllegalStateException("Missing CHIOS point result: " + pointName);
	}

	private static void checkStableUnchanged(RawNetwork raw, Snapshot before) {
		checkPointUnchanged("stable A", raw.stableA, before);
		checkPointUnchanged("stable B", raw.stableB, before);
		checkPointUnchanged("stable C", raw.stableC, before);
	}

	private static void checkPointUnchanged(String label, Point point, Snapshot before) {
		double[] values = before.pointCoordinates.get(point);
		checkClose(label + " X", point.getX(), values[0], ATOL);
		checkClose(label + " Y", point.getY(), values[1], ATOL);
		checkClose(label + " X0", point.getX0(), values[2], ATOL);
		checkClose(label + " Y0", point.getY0(), values[3], ATOL);
	}

	private static void checkSnapshot(String label, RawNetwork raw, Snapshot before) {
		checkInt(label + " observation count",
				raw.network.getNumberOfObservations(), before.observationCount);
		checkInt(label + " unknown count",
				raw.network.getNumberOfUnknownParameters(), before.unknownCount);
		for (Point point : before.pointCoordinates.keySet()) {
			double[] values = before.pointCoordinates.get(point);
			checkClose(label + " " + point.getName() + " X", point.getX(), values[0], ATOL);
			checkClose(label + " " + point.getName() + " Y", point.getY(), values[1], ATOL);
			checkClose(label + " " + point.getName() + " X0", point.getX0(), values[2], ATOL);
			checkClose(label + " " + point.getName() + " Y0", point.getY0(), values[3], ATOL);
		}
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}

	private static final class RawNetwork {
		NetworkAdjustment network;
		Point2D stableA;
		Point2D stableB;
		Point2D stableC;
		Point2D dyn589;
		Point2D dyn600;
		Point2D dyn612;
	}

	private static final class Snapshot {
		final int observationCount;
		final int unknownCount;
		final Map<Point, double[]> pointCoordinates = new LinkedHashMap<Point, double[]>();

		private Snapshot(RawNetwork raw) {
			this.observationCount = raw.network.getNumberOfObservations();
			this.unknownCount = raw.network.getNumberOfUnknownParameters();
			addPoint(raw.stableA);
			addPoint(raw.stableB);
			addPoint(raw.stableC);
			addPoint(raw.dyn589);
			addPoint(raw.dyn600);
			addPoint(raw.dyn612);
		}

		static Snapshot capture(RawNetwork raw) {
			return new Snapshot(raw);
		}

		private void addPoint(Point point) {
			this.pointCoordinates.put(point, new double[] {
					point.getX(), point.getY(), point.getX0(), point.getY0()
			});
		}
	}
}
