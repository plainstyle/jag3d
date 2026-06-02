/***********************************************************************
 * CHIOS Stage 11A: alignment abstraction foundation gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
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

public class ChiosAlignmentAbstractionTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double GEOM_TOL = 1.0e-7;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC = 266200.000;
	private static final double NC = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testStraightAlignmentImplementsAbstraction();
		testVPW300ProjectionAndChainageRemainUnchanged();
		testDynamicGroupingAndOneColumnUnknownsRemain();
		testStraightLineWriteBackConvention();
		testInvalidAlignmentNameFailsWithoutMutation();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS ALIGNMENT ABSTRACTION GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testStraightAlignmentImplementsAbstraction() {
		System.out.println("=== Straight-line alignment implements ChiosAlignment ===");
		ChiosStraightProjectSpec.AlignmentParameters straight = alignment();
		ChiosAlignment contract = straight;
		ChiosDynamicPointId validId = ChiosDynamicPointId.parse("VPW300(4,N,589)");
		ChiosDynamicPointId invalidId = ChiosDynamicPointId.parse("VPW301(4,N,589)");

		checkTrue("AlignmentParameters is a ChiosAlignment", straight instanceof ChiosAlignment);
		checkEquals("alignment name", contract.getAlignmentName(), "VPW300");
		checkTrue("valid dynamic point belongs to VPW300", contract.isDynamicPointOnAlignment(validId));
		checkFalse("invalid dynamic point does not belong to VPW300", contract.isDynamicPointOnAlignment(invalidId));
		checkClose("derived Easting keeps CHIOS free coordinate",
				contract.getDerivedEasting(E589), E589, ATOL);
		checkClose("derived Northing matches straight-line factory",
				contract.getDerivedNorthing(E589), ChiosStraightProjectFactory.northing(E589), ATOL);
	}

	private static void testVPW300ProjectionAndChainageRemainUnchanged() {
		System.out.println("\n=== VPW300 projection and chainage remain unchanged ===");
		ChiosAlignment alignment = alignment();
		double n589 = ChiosStraightProjectFactory.northing(E589);
		double n612 = ChiosStraightProjectFactory.northing(E612);

		ChiosAlignmentProjection p589 = alignment.project(n589, E589);
		ChiosAlignmentProjection p612 = alignment.project(n612, E612);

		checkEquals("projection alignment name", p589.getAlignmentName(), "VPW300");
		checkClose("589 projected Easting", p589.getProjectedEasting(), E589, GEOM_TOL);
		checkClose("589 projected Northing", p589.getProjectedNorthing(), n589, GEOM_TOL);
		checkClose("589 free coordinate", p589.getFreeCoordinate(), E589, GEOM_TOL);
		checkClose("589 signed offset is zero", p589.getSignedOffset(), 0.0, GEOM_TOL);
		checkClose("612 projected Easting", p612.getProjectedEasting(), E612, GEOM_TOL);
		checkClose("612 projected Northing", p612.getProjectedNorthing(), n612, GEOM_TOL);

		double expectedScale = Math.hypot(1.0, ChiosStraightProjectFactory.VPW300_M_AL);
		double expectedMovement = expectedScale * (E612 - E589);
		double chainageMovement = p612.getChainage() - p589.getChainage();
		checkClose("chainage movement equals previous straight-line movement",
				chainageMovement, expectedMovement, GEOM_TOL);

		double observedDeltaNum = 612.0 - 589.0;
		double deltaPerMillimeter = expectedMovement / observedDeltaNum;
		ChiosChainageObservationModel.Evaluation evaluation =
				ChiosChainageObservationModel.evaluate(
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT,
						E589,
						E612,
						observedDeltaNum,
						deltaPerMillimeter,
						+1);
		checkClose("chainage model movement unchanged",
				evaluation.getPredictedMovement(), expectedMovement, GEOM_TOL);
		checkClose("chainage model predicted delta unchanged",
				evaluation.getPredictedChainageValue(), observedDeltaNum, 1.0e-10);
		checkClose("chainage residual remains zero",
				evaluation.getResidual(), 0.0, 1.0e-10);
	}

	private static void testDynamicGroupingAndOneColumnUnknownsRemain() throws Exception {
		System.out.println("\n=== Dynamic grouping and one-column unknowns remain ===");
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		ChiosStraightProjectSpec spec = ChiosReadOnlyNetworkAdapter.inspect(raw.network, alignment());
		checkInt("dynamic point count", spec.getDynamicPoints().size(), 3);
		checkInt("dynamic group count", spec.getDynamicGroups().size(), 1);
		checkEquals("group alignment", spec.getDynamicGroups().get(0).getKey().getAlignmentName(), "VPW300");
		checkTrue("group alignment parameters implement ChiosAlignment",
				spec.getDynamicGroups().get(0).getAlignmentParameters() instanceof ChiosAlignment);
		for (ChiosStraightProjectSpec.DynamicPointSpec dynamicPoint : spec.getDynamicPoints())
			checkTrue(dynamicPoint.getPoint().getName() + " validates against alignment",
					dynamicPoint.getAlignmentParameters().isDynamicPointOnAlignment(dynamicPoint.getId()));

		ChiosReadWriteAdapterWorkflowService.Result workflow =
				ChiosReadWriteAdapterWorkflowService.preview(raw.network, alignment());
		checkEquals("preview state", workflow.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);

		ChiosStraightProjectFactory.Project project = workflow.getProject();
		checkInt("live dynamic count", project.getDynamicPoints().size(), 3);
		checkInt("live intercept count", project.getIntercepts().size(), 1);
		checkInt("unknown count is dynamics plus intercept",
				project.getNetworkAdjustment().getNumberOfUnknownParameters(),
				project.getDynamicPoints().size() + project.getIntercepts().size());

		int previousCol = -1;
		for (DynamicPoint2D dynamicPoint : project.getDynamicPoints()) {
			checkEquals(dynamicPoint.getName() + " parameter type",
					dynamicPoint.getParameterType(), ParameterType.POINT2D_DYNAMIC);
			checkTrue(dynamicPoint.getName() + " has one live column",
					dynamicPoint.getColInJacobiMatrix() >= 0);
			if (previousCol >= 0)
				checkInt(dynamicPoint.getName() + " follows previous dynamic column",
						dynamicPoint.getColInJacobiMatrix() - previousCol, 1);
			previousCol = dynamicPoint.getColInJacobiMatrix();
			checkClose(dynamicPoint.getName() + " derived Northing from free Easting",
					dynamicPoint.getX(), ChiosStraightProjectFactory.northing(dynamicPoint.getY()), SOLVE_TOL);
		}

		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		checkInt("intercept follows dynamic columns",
				intercept.getColInJacobiMatrix() - previousCol, 1);
		checkEquals("intercept group", intercept.getGroupId(), "VPW300");
	}

	private static void testStraightLineWriteBackConvention() {
		System.out.println("\n=== Straight-line writeback preserves JAG3D X=N, Y=E ===");
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);
		ChiosReadWriteAdapterWorkflowService.Result workflow =
				ChiosReadWriteAdapterWorkflowService.execute(raw.network, alignment());
		checkTrue("workflow converged", workflow.getAdjustmentResult().isConverged());

		checkStableUnchanged(raw, before);
		checkDynamicWriteBack(raw.dyn589, findPointResult(workflow.getAdjustmentResult(), raw.dyn589.getName()));
		checkDynamicWriteBack(raw.dyn600, findPointResult(workflow.getAdjustmentResult(), raw.dyn600.getName()));
		checkDynamicWriteBack(raw.dyn612, findPointResult(workflow.getAdjustmentResult(), raw.dyn612.getName()));
	}

	private static void testInvalidAlignmentNameFailsWithoutMutation() {
		System.out.println("\n=== Invalid alignment name fails safely without mutation ===");
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);
		ChiosStraightProjectSpec.AlignmentParameters wrongAlignment =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW301",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkFalse("wrong alignment rejects VPW300 point",
				wrongAlignment.isDynamicPointOnAlignment(ChiosDynamicPointId.parse(raw.dyn589.getName())));

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(raw.network, wrongAlignment);
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("preview throws on invalid alignment name", threw);
		checkSnapshot("invalid-alignment", raw, before);
	}

	private static ChiosStraightProjectSpec.AlignmentParameters alignment() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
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
		for (Observation observation : before.observationValues.keySet()) {
			double[] values = before.observationValues.get(observation);
			checkClose(label + " observation " + observation.getId() + " value",
					observation.getValueApriori(), values[0], ATOL);
			checkClose(label + " observation " + observation.getId() + " std",
					observation.getStd(), values[1], ATOL);
			checkClose(label + " observation " + observation.getId() + " uncertainty distance",
					observation.getDistanceForUncertaintyModel(), values[2], ATOL);
		}
	}

	private static RawNetwork buildRawNetwork(String name589, String name600, String name612) {
		RawNetwork raw = new RawNetwork();
		raw.network = new NetworkAdjustment();

		raw.stableA = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA,
				ChiosStraightProjectFactory.VPW300_EA);
		raw.stableB = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB,
				ChiosStraightProjectFactory.VPW300_EB);
		raw.stableC = new Point2D("VPW300-C", NC, EC);

		raw.dyn589 = new Point2D(name589,
				ChiosStraightProjectFactory.northing(E589) + 0.25, E589);
		raw.dyn600 = new Point2D(name600,
				ChiosStraightProjectFactory.northing(E600) - 0.40, E600);
		raw.dyn612 = new Point2D(name612,
				ChiosStraightProjectFactory.northing(E612) + 0.15, E612);

		add(raw, new Direction(1, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0));
		add(raw, new HorizontalDistance(2, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0));
		add(raw, new Direction(3, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0));
		add(raw, new HorizontalDistance(4, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0));
		add(raw, new Direction(5, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0));
		add(raw, new HorizontalDistance(6, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0));
		add(raw, new Direction(7, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0));
		add(raw, new HorizontalDistance(8, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0));
		add(raw, new Direction(9, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0));
		add(raw, new HorizontalDistance(10, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0));
		add(raw, new Direction(11, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0));
		add(raw, new HorizontalDistance(12, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0));
		add(raw, new Direction(13, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0));
		add(raw, new HorizontalDistance(14, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0));

		addNewPoint(raw.network, raw.stableA);
		addNewPoint(raw.network, raw.stableB);
		addNewPoint(raw.network, raw.stableC);
		addNewPoint(raw.network, raw.dyn589);
		addNewPoint(raw.network, raw.dyn600);
		addNewPoint(raw.network, raw.dyn612);

		return raw;
	}

	private static void add(RawNetwork raw, Observation observation) {
		raw.observations.add(observation);
	}

	private static void addNewPoint(NetworkAdjustment network, Point2D point) {
		if (!network.addNewPoint(point, null))
			throw new IllegalStateException("Failed to add raw point: " + point.getName());
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkFalse(String what, boolean value) {
		checkTrue(what, !value);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static final class RawNetwork {
		private NetworkAdjustment network;
		private Point2D stableA;
		private Point2D stableB;
		private Point2D stableC;
		private Point2D dyn589;
		private Point2D dyn600;
		private Point2D dyn612;
		private final List<Observation> observations = new ArrayList<Observation>();
	}

	private static final class Snapshot {
		private final int observationCount;
		private final int unknownCount;
		private final Map<Point, double[]> pointCoordinates;
		private final Map<Observation, double[]> observationValues;

		private Snapshot(
				int observationCount,
				int unknownCount,
				Map<Point, double[]> pointCoordinates,
				Map<Observation, double[]> observationValues) {
			this.observationCount = observationCount;
			this.unknownCount = unknownCount;
			this.pointCoordinates = pointCoordinates;
			this.observationValues = observationValues;
		}

		private static Snapshot capture(RawNetwork raw) {
			Map<Point, double[]> points = new LinkedHashMap<Point, double[]>();
			put(points, raw.stableA);
			put(points, raw.stableB);
			put(points, raw.stableC);
			put(points, raw.dyn589);
			put(points, raw.dyn600);
			put(points, raw.dyn612);

			Map<Observation, double[]> observations = new LinkedHashMap<Observation, double[]>();
			for (Observation observation : raw.observations) {
				observations.put(observation, new double[] {
						observation.getValueApriori(),
						observation.getStd(),
						observation.getDistanceForUncertaintyModel()
				});
			}

			return new Snapshot(
					raw.network.getNumberOfObservations(),
					raw.network.getNumberOfUnknownParameters(),
					points,
					observations);
		}

		private static void put(Map<Point, double[]> points, Point point) {
			points.put(point, new double[] {
					point.getX(),
					point.getY(),
					point.getX0(),
					point.getY0()
			});
		}
	}
}
