/***********************************************************************
 * CHIOS Stage 6: VPW300 straight-line adjustment solve gate.
 *
 * Builds a real NetworkAdjustment with VPW300-style stable points,
 * straight-line dynamic points, one shared bHat, and exact terrestrial
 * observations generated from truth geometry. The solve starts from
 * perturbed dynamic Eastings and bHat and must return to truth.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.observation.group.DirectionGroup;
import org.applied_geodesy.adjustment.network.observation.group.HorizontalDistanceGroup;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameter;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

import no.uib.cipr.matrix.Matrix;

public class ChiosVPW300AdjustmentSolveTest {
	private static final double E589 = 266198.000;
	private static final double E612 = 266030.000;
	private static final double PERTURB_E589 = 0.450;
	private static final double PERTURB_E612 = -0.380;
	private static final double PERTURB_BHAT = 0.700;
	private static final double DIRECTION_STD = 1.0e-6;
	private static final double DISTANCE_STD = 1.0e-3;
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ANGLE_TOL = 1.0e-10;
	private static final double DISTANCE_TOL = 1.0e-5;
	private static final double ATOL = 1.0e-12;
	private static final double RTOL = 1.0e-10;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		Fixture fixture = buildFixture();

		System.out.println("=== VPW300 truth and initial perturbation ===");
		checkClose("truth alignment slope", fixture.intercept.getMalSlope(), ChiosStraightProjectFactory.VPW300_M_AL, 0.0);
		checkClose("truth bHat", ChiosStraightProjectFactory.VPW300_B_HAT,
				ChiosStraightProjectFactory.VPW300_NA - ChiosStraightProjectFactory.VPW300_M_AL * ChiosStraightProjectFactory.VPW300_EA, 0.0);
		checkClose("perturbed D589 Easting", fixture.dynamic589.getEasting(), E589 + PERTURB_E589, 0.0);
		checkClose("perturbed D612 Easting", fixture.dynamic612.getEasting(), E612 + PERTURB_E612, 0.0);
		checkClose("perturbed bHat", fixture.intercept.getValue(), ChiosStraightProjectFactory.VPW300_B_HAT + PERTURB_BHAT, 0.0);
		checkClose("stable-stable direction unchanged by perturbation", fixture.stableToStableDirection.getValueAposteriori(), fixture.stableToStableDirectionTruth, ANGLE_TOL);
		checkClose("stable-stable distance unchanged by perturbation", fixture.stableToStableDistance.getValueAposteriori(), fixture.stableToStableDistanceTruth, DISTANCE_TOL);

		System.out.println("\n=== Real NetworkAdjustment solve ===");
		EstimationStateType state = fixture.network.estimateModel();
		checkEquals("estimateModel status", state, EstimationStateType.ERROR_FREE_ESTIMATION);
		checkClose("max |dx| at convergence", fixture.network.getMaxAbsDx(), 0.0, fixture.network.getConvergenceThreshold());

		System.out.println("\n=== Converged dynamic line values ===");
		checkClose("D589 Easting", fixture.dynamic589.getEasting(), E589, SOLVE_TOL);
		checkClose("D612 Easting", fixture.dynamic612.getEasting(), E612, SOLVE_TOL);
		checkClose("D589 derived Northing", fixture.dynamic589.getX(), northing(E589), SOLVE_TOL);
		checkClose("D612 derived Northing", fixture.dynamic612.getX(), northing(E612), SOLVE_TOL);
		checkClose("shared bHat", fixture.intercept.getValue(), ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
		checkClose("alignment slope remains fixed", fixture.intercept.getMalSlope(), ChiosStraightProjectFactory.VPW300_M_AL, 0.0);
		checkTrue("dynamic points share one bHat", fixture.dynamic589.getIntercept() == fixture.intercept && fixture.dynamic612.getIntercept() == fixture.intercept);
		checkClose("D589 Northing remains derived", fixture.dynamic589.getX(),
				fixture.intercept.getMalSlope() * fixture.dynamic589.getEasting() + fixture.intercept.getValue(), ATOL);
		checkClose("D612 Northing remains derived", fixture.dynamic612.getX(),
				fixture.intercept.getMalSlope() * fixture.dynamic612.getEasting() + fixture.intercept.getValue(), ATOL);

		System.out.println("\n=== Live unknown-column contract ===");
		checkInt("total unknown columns", fixture.network.getNumberOfUnknownParameters(), 3);
		checkInt("D589 column", fixture.dynamic589.getColInJacobiMatrix(), 0);
		checkInt("D612 follows D589 by one column", fixture.dynamic612.getColInJacobiMatrix() - fixture.dynamic589.getColInJacobiMatrix(), 1);
		checkInt("bHat follows two dynamic columns", fixture.intercept.getColInJacobiMatrix() - fixture.dynamic612.getColInJacobiMatrix(), 1);
		checkInt("live BestFitLineIntercept count", countLiveIntercepts(fixture.network), 1);
		checkTrue("network contains shared bHat", fixture.network.getUnknownParameters().contains(fixture.intercept));

		System.out.println("\n=== Ordinary stable-to-stable observation stayed ordinary ===");
		Matrix jacobian = jacobian(fixture.network);
		checkStableObservationUnchanged(fixture.stableToStableDirection, fixture.stableToStableDirectionValue, fixture.stableToStableDirectionTruth, jacobian, fixture);
		checkStableObservationUnchanged(fixture.stableToStableDistance, fixture.stableToStableDistanceValue, fixture.stableToStableDistanceTruth, jacobian, fixture);

		System.out.println("\n=== Observation residuals at truth ===");
		for (Observation observation : fixture.observations)
			checkClose(observation.getClass().getSimpleName() + "#" + observation.getId() + " residual",
					observation.getObservationalError(), 0.0, observation instanceof Direction ? ANGLE_TOL : DISTANCE_TOL);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS VPW300 ADJUSTMENT SOLVE OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static Fixture buildFixture() {
		Fixture fixture = new Fixture();
		fixture.network = new NetworkAdjustment();
		fixture.network.setMaximalNumberOfIterations(20);

		fixture.stableA = new Point2D("VPW300-A", ChiosStraightProjectFactory.VPW300_NA, ChiosStraightProjectFactory.VPW300_EA);
		fixture.stableB = new Point2D("VPW300-B", ChiosStraightProjectFactory.VPW300_NB, ChiosStraightProjectFactory.VPW300_EB);
		fixture.intercept = new BestFitLineIntercept("VPW300", ChiosStraightProjectFactory.VPW300_M_AL, ChiosStraightProjectFactory.VPW300_B_HAT);
		fixture.dynamic589 = dynamicPoint("VPW300(4,N,589)", E589, fixture.intercept, 589.0);
		fixture.dynamic612 = dynamicPoint("VPW300(4,N,612)", E612, fixture.intercept, 612.0);

		DirectionGroup directions = new DirectionGroup(1);
		HorizontalDistanceGroup distances = new HorizontalDistanceGroup(2);

		fixture.stableToStableDirection = observedDirection(directions, 1, fixture.stableA, fixture.stableB);
		fixture.stableToStableDistance = observedDistance(distances, 2, fixture.stableA, fixture.stableB);
		fixture.observations.add(fixture.stableToStableDirection);
		fixture.observations.add(fixture.stableToStableDistance);

		Direction stableToDynamic589Direction = observedDirection(directions, 3, fixture.stableA, fixture.dynamic589);
		HorizontalDistance stableToDynamic589Distance = observedDistance(distances, 4, fixture.stableA, fixture.dynamic589);
		Direction dynamic589ToStableDirection = observedDirection(directions, 5, fixture.dynamic589, fixture.stableB);
		HorizontalDistance dynamic589ToStableDistance = observedDistance(distances, 6, fixture.dynamic589, fixture.stableB);
		Direction dynamic589ToDynamic612Direction = observedDirection(directions, 7, fixture.dynamic589, fixture.dynamic612);
		HorizontalDistance dynamic589ToDynamic612Distance = observedDistance(distances, 8, fixture.dynamic589, fixture.dynamic612);
		Direction stableToDynamic612Direction = observedDirection(directions, 9, fixture.stableB, fixture.dynamic612);
		HorizontalDistance stableToDynamic612Distance = observedDistance(distances, 10, fixture.stableB, fixture.dynamic612);

		link(fixture.intercept,
				stableToDynamic589Direction,
				stableToDynamic589Distance,
				dynamic589ToStableDirection,
				dynamic589ToStableDistance,
				dynamic589ToDynamic612Direction,
				dynamic589ToDynamic612Distance,
				stableToDynamic612Direction,
				stableToDynamic612Distance);
		fixture.observations.add(stableToDynamic589Direction);
		fixture.observations.add(stableToDynamic589Distance);
		fixture.observations.add(dynamic589ToStableDirection);
		fixture.observations.add(dynamic589ToStableDistance);
		fixture.observations.add(dynamic589ToDynamic612Direction);
		fixture.observations.add(dynamic589ToDynamic612Distance);
		fixture.observations.add(stableToDynamic612Direction);
		fixture.observations.add(stableToDynamic612Distance);

		fixture.stableToStableDirectionValue = fixture.stableToStableDirection.getValueApriori();
		fixture.stableToStableDistanceValue = fixture.stableToStableDistance.getValueApriori();
		fixture.stableToStableDirectionTruth = fixture.stableToStableDirection.getValueAposteriori();
		fixture.stableToStableDistanceTruth = fixture.stableToStableDistance.getValueAposteriori();

		perturbInitialDynamicValues(fixture);

		checkTrue("addReferencePoint(stable A)", fixture.network.addReferencePoint(fixture.stableA, null));
		checkTrue("addReferencePoint(stable B)", fixture.network.addReferencePoint(fixture.stableB, null));
		checkTrue("addNewPoint(dynamic 589)", fixture.network.addNewPoint(fixture.dynamic589, null));
		checkTrue("addNewPoint(dynamic 612)", fixture.network.addNewPoint(fixture.dynamic612, null));
		checkTrue("addAdditionalUnknownParameter(bHat)", fixture.network.addAdditionalUnknownParameter(fixture.intercept));

		return fixture;
	}

	private static Direction observedDirection(DirectionGroup group, int id, Point2D start, Point2D end) {
		Direction direction = new Direction(id, start, end, 0.0, 0.0, 0.0, DIRECTION_STD, 0.0);
		group.add(direction);
		direction.setValueApriori(direction.getValueAposteriori());
		return direction;
	}

	private static HorizontalDistance observedDistance(HorizontalDistanceGroup group, int id, Point2D start, Point2D end) {
		HorizontalDistance distance = new HorizontalDistance(id, start, end, 0.0, 0.0, 0.0, DISTANCE_STD, 0.0);
		group.add(distance);
		distance.setValueApriori(distance.getValueAposteriori());
		return distance;
	}

	private static DynamicPoint2D dynamicPoint(String name, double easting, BestFitLineIntercept intercept, double num) {
		return new DynamicPoint2D(name, northing(easting), easting, intercept, num, +1, 4, true);
	}

	private static void perturbInitialDynamicValues(Fixture fixture) {
		fixture.intercept.setValue(ChiosStraightProjectFactory.VPW300_B_HAT + PERTURB_BHAT);
		setDynamicInitialValue(fixture.dynamic589, E589 + PERTURB_E589);
		setDynamicInitialValue(fixture.dynamic612, E612 + PERTURB_E612);
	}

	private static void setDynamicInitialValue(DynamicPoint2D point, double easting) {
		point.setY0(easting);
		point.setX0(point.getMalSlope() * easting + point.getIntercept().getValue());
		point.updateDerivedNorthing();
	}

	private static void link(BestFitLineIntercept intercept, Observation... observations) {
		for (Observation observation : observations)
			intercept.setObservation(observation);
	}

	private static double northing(double easting) {
		return ChiosStraightProjectFactory.VPW300_M_AL * easting + ChiosStraightProjectFactory.VPW300_B_HAT;
	}

	private static Matrix jacobian(NetworkAdjustment network) throws Exception {
		Method method = NetworkAdjustment.class.getDeclaredMethod("getJacobiMatrix");
		method.setAccessible(true);
		return (Matrix)method.invoke(network);
	}

	private static int countLiveIntercepts(NetworkAdjustment network) {
		int count = 0;
		for (UnknownParameter parameter : network.getUnknownParameters()) {
			if (parameter instanceof BestFitLineIntercept && parameter.getColInJacobiMatrix() >= 0)
				count++;
		}
		return count;
	}

	private static void checkStableObservationUnchanged(
			Observation observation,
			double valueAprioriBefore,
			double valueAposterioriTruth,
			Matrix jacobian,
			Fixture fixture) {
		double tolerance = observation instanceof Direction ? ANGLE_TOL : DISTANCE_TOL;
		int row = observation.getRowInJacobiMatrix();
		checkTrue(label(observation) + " row assigned", row >= 0);
		checkClose(label(observation) + " observed value unchanged", observation.getValueApriori(), valueAprioriBefore, tolerance);
		checkClose(label(observation) + " calculated value unchanged", observation.getValueAposteriori(), valueAposterioriTruth, tolerance);
		checkEntry(label(observation) + " no D589 column", jacobian, row, fixture.dynamic589.getColInJacobiMatrix(), 0.0);
		checkEntry(label(observation) + " no D612 column", jacobian, row, fixture.dynamic612.getColInJacobiMatrix(), 0.0);
		checkEntry(label(observation) + " no bHat column", jacobian, row, fixture.intercept.getColInJacobiMatrix(), 0.0);
	}

	private static String label(Observation observation) {
		return observation.getClass().getSimpleName() + "#" + observation.getId();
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
		System.out.printf("  [%s] %-48s got=%s expected=%s%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-48s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-48s got=% .12f expected=% .12f tol=% .1e%n",
				ok ? "PASS" : "FAIL", what, got, expected, tolerance);
	}

	private static void checkEntry(String what, Matrix matrix, int row, int col, double expected) {
		double got = matrix.get(row, col);
		boolean ok = Math.abs(got - expected) <= ATOL + RTOL * Math.max(Math.abs(got), Math.abs(expected));
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-48s got=% .10e expected=% .10e%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static final class Fixture {
		private NetworkAdjustment network;
		private Point2D stableA;
		private Point2D stableB;
		private DynamicPoint2D dynamic589;
		private DynamicPoint2D dynamic612;
		private BestFitLineIntercept intercept;
		private Direction stableToStableDirection;
		private HorizontalDistance stableToStableDistance;
		private double stableToStableDirectionValue;
		private double stableToStableDistanceValue;
		private double stableToStableDirectionTruth;
		private double stableToStableDistanceTruth;
		private final List<Observation> observations = new ArrayList<Observation>();
	}
}
