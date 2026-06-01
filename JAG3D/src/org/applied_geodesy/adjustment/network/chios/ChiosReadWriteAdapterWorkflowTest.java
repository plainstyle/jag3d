/***********************************************************************
 * CHIOS Stage 9B: read-write adapter workflow gate.
 *
 * Verifies the production backend workflow:
 *   raw NetworkAdjustment -> read-only adapter -> live CHIOS project
 *   -> estimateModel() -> result collection -> result sidecar
 *   -> converged-only write-back into the original raw dynamic points.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.LinkedHashMap;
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

public class ChiosReadWriteAdapterWorkflowTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC = 266200.000;
	private static final double NC = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testSuccessfulReadWriteWorkflow();
		testInvalidSyntaxProducesNoMutation();
		testMissingAlignmentProducesNoMutation();
		testWrongAlignmentNameProducesNoMutation();
		testAdjustmentFailureProducesNoMutation();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS READ-WRITE ADAPTER WORKFLOW GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testSuccessfulReadWriteWorkflow() throws Exception {
		System.out.println("=== Successful read-write workflow ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		System.out.println("\n--- Raw network unchanged before write-back ---");
		ChiosStraightProjectSpec preflightSpec =
				ChiosReadOnlyNetworkAdapter.inspect(raw.network, alignment());
		ChiosStraightProjectFactory.Project preflightProject =
				ChiosStraightProjectFactory.createProject(preflightSpec);
		EstimationStateType preflightState =
				preflightProject.getNetworkAdjustment().estimateModel();
		ChiosAdjustmentResult preflightResult =
				ChiosResultWriteBackService.collect(preflightProject, preflightState);
		ChiosResultPersistenceService.serialise(preflightResult);
		checkSnapshot("pre-writeback", raw, before);

		System.out.println("\n--- Workflow execution ---");
		ChiosReadWriteAdapterWorkflowService.Result workflow =
				ChiosReadWriteAdapterWorkflowService.execute(raw.network, alignment());
		checkEquals("workflow state", workflow.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("workflow result converged", workflow.getAdjustmentResult().isConverged());
		checkTrue("sidecar starts with header",
				workflow.getPersistedSidecar().startsWith(ChiosResultPersistenceService.HEADER));

		System.out.println("\n--- Live CHIOS project remains one-column dynamic ---");
		ChiosStraightProjectFactory.Project project = workflow.getProject();
		checkInt("stable points", project.getStablePoints().size(), 3);
		checkInt("dynamic points", project.getDynamicPoints().size(), 3);
		checkInt("intercepts", project.getIntercepts().size(), 1);
		checkInt("unknown columns",
				project.getNetworkAdjustment().getNumberOfUnknownParameters(),
				project.getDynamicPoints().size() + project.getIntercepts().size());
		for (Point2D stablePoint : project.getStablePoints())
			checkTrue("stable " + stablePoint.getName() + " reference col",
					stablePoint.getColInJacobiMatrix() < 0);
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
		}
		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		checkInt("intercept follows dynamic columns",
				intercept.getColInJacobiMatrix() - previousCol, 1);

		System.out.println("\n--- Stable points and ordinary observations unchanged ---");
		checkStableUnchanged(raw, before);
		checkOrdinaryObservationsUnchanged(raw, before);

		System.out.println("\n--- Dynamic raw points contain adjusted E/N values ---");
		ChiosAdjustmentResult result = workflow.getAdjustmentResult();
		checkDynamicWriteBack(raw.dyn589, findPointResult(result, raw.dyn589.getName()));
		checkDynamicWriteBack(raw.dyn600, findPointResult(result, raw.dyn600.getName()));
		checkDynamicWriteBack(raw.dyn612, findPointResult(result, raw.dyn612.getName()));

		System.out.println("\n--- Shared bHat solved and persisted ---");
		ChiosAdjustmentResult persisted =
				ChiosResultPersistenceService.deserialise(workflow.getPersistedSidecar());
		ChiosGroupResult persistedGroup = persisted.getGroupResults().get(0);
		ChiosGroupResult liveGroup = result.getGroupResults().get(0);
		checkEquals("persisted group name", persistedGroup.getGroupName(), "VPW300");
		checkExact("persisted bHat exact", persistedGroup.getBHat(), liveGroup.getBHat());
		checkClose("persisted bHat solved",
				persistedGroup.getBHat(), ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
		checkInt("persisted point count",
				persisted.getAllPointResults().size(), result.getAllPointResults().size());

		System.out.println("\n--- VPW300 E/N swap remains detectable after write-back ---");
		checkConvention(raw.dyn589);
		checkConvention(raw.dyn600);
		checkConvention(raw.dyn612);
	}

	private static void testInvalidSyntaxProducesNoMutation() {
		System.out.println("\n=== Invalid syntax produces no mutation ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,Q,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		assertWorkflowFailureNoMutation("invalid syntax", raw, alignment());
	}

	private static void testMissingAlignmentProducesNoMutation() {
		System.out.println("\n=== Missing alignment produces no mutation ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);
		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(
					raw.network,
					new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>());
		}
		catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("exception thrown: missing alignment", threw);
		checkSnapshot("missing alignment", raw, before);
	}

	private static void testWrongAlignmentNameProducesNoMutation() {
		System.out.println("\n=== Wrong alignment name produces no mutation ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		ChiosStraightProjectSpec.AlignmentParameters wrongAlignment =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW301",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		assertWorkflowFailureNoMutation("wrong alignment name", raw, wrongAlignment);
	}

	private static void testAdjustmentFailureProducesNoMutation() {
		System.out.println("\n=== Adjustment/factory failure (no dynamic observations) produces no mutation ===");
		// dynNoObs has no connected observations, so the live CHIOS project's alignment
		// intercept would have 0 linked observations.  addAdditionalUnknownParameter()
		// rejects it and the factory throws IllegalStateException before any writeback.
		//
		// NetworkAdjustment.addNewPoint() requires dim >= observation count, so a Point2D
		// with no observations cannot be added as an unknown.  We register dynNoObs as a
		// stochastic point instead: it ends up in allPoints (visible to the adapter) but
		// contributes no observations to projectObservations.
		NetworkAdjustment network = new NetworkAdjustment();
		Point2D stableA = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA, ChiosStraightProjectFactory.VPW300_EA);
		Point2D stableB = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB, ChiosStraightProjectFactory.VPW300_EB);
		Point2D dynNoObs = new Point2D("VPW300(4,N,589)",
				ChiosStraightProjectFactory.northing(E589), E589);

		// Only stable-to-stable observations; none involve dynNoObs.
		new Direction(1, stableA, stableB, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(2, stableA, stableB, 0, 0, 0, 0.003, 0);

		addNewPoint(network, stableA);
		addNewPoint(network, stableB);
		if (!network.addStochasticPoint(dynNoObs, null))
			throw new IllegalStateException("Failed to register dynNoObs as stochastic point");

		double dynX = dynNoObs.getX(), dynY = dynNoObs.getY();
		double dynX0 = dynNoObs.getX0(), dynY0 = dynNoObs.getY0();

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(network, alignment());
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}

		checkTrue("exception thrown: adjustment failure", threw);
		checkClose("adj-failure dyn X unchanged", dynNoObs.getX(), dynX, ATOL);
		checkClose("adj-failure dyn Y unchanged", dynNoObs.getY(), dynY, ATOL);
		checkClose("adj-failure dyn X0 unchanged", dynNoObs.getX0(), dynX0, ATOL);
		checkClose("adj-failure dyn Y0 unchanged", dynNoObs.getY0(), dynY0, ATOL);
	}

	private static void assertWorkflowFailureNoMutation(
			String label,
			RawNetwork raw,
			ChiosStraightProjectSpec.AlignmentParameters alignment) {
		Snapshot before = Snapshot.capture(raw);
		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(raw.network, alignment);
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("exception thrown: " + label, threw);
		checkSnapshot(label, raw, before);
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
		checkClose(rawPoint.getName() + " N = m*E+b",
				rawPoint.getX(), ChiosStraightProjectFactory.northing(rawPoint.getY()), SOLVE_TOL);
	}

	private static void checkConvention(Point2D rawPoint) {
		checkClose(rawPoint.getName() + " X stores Northing",
				rawPoint.getX(), ChiosStraightProjectFactory.northing(rawPoint.getY()), SOLVE_TOL);
		checkApart(rawPoint.getName() + " swapped E/N detectable",
				ChiosStraightProjectFactory.northing(rawPoint.getX()), rawPoint.getY(), 1.0);
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String pointName) {
		for (ChiosPointResult pointResult : result.getAllPointResults())
			if (pointResult.getPointName().equals(pointName))
				return pointResult;
		throw new IllegalStateException("Missing point result: " + pointName);
	}

	private static RawNetwork buildRawNetwork(
			String dynamic589Name,
			String dynamic600Name,
			String dynamic612Name) {
		RawNetwork raw = new RawNetwork();
		raw.network = new NetworkAdjustment();

		raw.stableA = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA,
				ChiosStraightProjectFactory.VPW300_EA);
		raw.stableB = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB,
				ChiosStraightProjectFactory.VPW300_EB);
		raw.stableC = new Point2D("VPW300-C", NC, EC);

		raw.dyn589 = new Point2D(dynamic589Name,
				ChiosStraightProjectFactory.northing(E589), E589);
		raw.dyn600 = new Point2D(dynamic600Name,
				ChiosStraightProjectFactory.northing(E600), E600);
		raw.dyn612 = new Point2D(dynamic612Name,
				ChiosStraightProjectFactory.northing(E612), E612);

		raw.stableToStableDirection =
				new Direction(1, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		raw.stableToStableDistance =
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

	private static ChiosStraightProjectSpec.AlignmentParameters alignment() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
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
		checkOrdinaryObservationsUnchanged(raw, before);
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

	private static void checkOrdinaryObservationsUnchanged(RawNetwork raw, Snapshot before) {
		checkObservationUnchanged("stable-stable direction", raw.stableToStableDirection, before);
		checkObservationUnchanged("stable-stable distance", raw.stableToStableDistance, before);
	}

	private static void checkObservationUnchanged(String label, Observation observation, Snapshot before) {
		double[] values = before.observationValues.get(observation);
		checkClose(label + " value", observation.getValueApriori(), values[0], ATOL);
		checkClose(label + " std", observation.getStd(), values[1], ATOL);
		checkClose(label + " uncertainty distance",
				observation.getDistanceForUncertaintyModel(), values[2], ATOL);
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

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s |delta|=%.3f%n",
				ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	private static final class RawNetwork {
		private NetworkAdjustment network;
		private Point2D stableA;
		private Point2D stableB;
		private Point2D stableC;
		private Point2D dyn589;
		private Point2D dyn600;
		private Point2D dyn612;
		private Direction stableToStableDirection;
		private HorizontalDistance stableToStableDistance;
	}

	private static final class Snapshot {
		private final int observationCount;
		private final int unknownCount;
		private final Map<Point, double[]> pointCoordinates =
				new LinkedHashMap<Point, double[]>();
		private final Map<Observation, double[]> observationValues =
				new LinkedHashMap<Observation, double[]>();

		private Snapshot(RawNetwork raw) {
			this.observationCount = raw.network.getNumberOfObservations();
			this.unknownCount = raw.network.getNumberOfUnknownParameters();
			addPoint(raw.stableA);
			addPoint(raw.stableB);
			addPoint(raw.stableC);
			addPoint(raw.dyn589);
			addPoint(raw.dyn600);
			addPoint(raw.dyn612);
			addObservation(raw.stableToStableDirection);
			addObservation(raw.stableToStableDistance);
		}

		static Snapshot capture(RawNetwork raw) {
			return new Snapshot(raw);
		}

		private void addPoint(Point point) {
			this.pointCoordinates.put(point, new double[] {
					point.getX(),
					point.getY(),
					point.getX0(),
					point.getY0()
			});
		}

		private void addObservation(Observation observation) {
			this.observationValues.put(observation, new double[] {
					observation.getValueApriori(),
					observation.getStd(),
					observation.getDistanceForUncertaintyModel()
			});
		}
	}
}
