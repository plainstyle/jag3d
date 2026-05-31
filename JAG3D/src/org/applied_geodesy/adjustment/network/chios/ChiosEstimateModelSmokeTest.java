/***********************************************************************
 * Chios Stage 2 smoke test: run the real NetworkAdjustment estimate path
 * with straight-line DynamicPoint2D scatter wired into Direction and
 * HorizontalDistance production assembly.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.group.DirectionGroup;
import org.applied_geodesy.adjustment.network.observation.group.HorizontalDistanceGroup;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosEstimateModelSmokeTest {
	private static final double MAL = 0.35;
	private static final double BHAT = 25.0;
	private static int failures = 0;

	public static void main(String[] args) {
		NetworkAdjustment net = new NetworkAdjustment();

		Point2D s1 = new Point2D("S1", 10.0, 20.0);
		Point2D s2 = new Point2D("S2", 80.0, 35.0);
		s1.setStdXApriori(0.002);
		s1.setStdYApriori(0.002);
		s2.setStdXApriori(0.002);
		s2.setStdYApriori(0.002);

		BestFitLineIntercept intercept = new BestFitLineIntercept("DYN", MAL, BHAT);
		double easting = 60.0;
		DynamicPoint2D d = new DynamicPoint2D("DYN(1,N,100)", northing(easting), easting, intercept, 100.0, +1, 1, true);

		Direction direction = new Direction(1, s1, d, 0.0, 0.0, 0.0, 0.001, 0.0);
		direction.setValueApriori(direction.getValueAposteriori());
		HorizontalDistance distance = new HorizontalDistance(2, d, s1, 0.0, 0.0, 0.0, 0.001, 0.0);
		distance.setValueApriori(distance.getValueAposteriori());
		new DirectionGroup(1).add(direction);
		new HorizontalDistanceGroup(2).add(distance);

		intercept.setObservation(direction);
		intercept.setObservation(distance);

		checkTrue("addStochasticPoint(S1)", net.addStochasticPoint(s1, null));
		checkTrue("addStochasticPoint(S2)", net.addStochasticPoint(s2, null));
		checkTrue("addNewPoint(dynamic D)", net.addNewPoint(d, null));
		checkTrue("addAdditionalUnknownParameter(intercept)", net.addAdditionalUnknownParameter(intercept));

		EstimationStateType state = net.estimateModel();
		checkEquals("estimateModel status", state, EstimationStateType.ERROR_FREE_ESTIMATION);

		checkEquals("dynamic parameter type", d.getParameterType(), ParameterType.POINT2D_DYNAMIC);
		checkEquals("stable S1 parameter type", s1.getParameterType(), ParameterType.POINT2D);
		checkEquals("stable S2 parameter type", s2.getParameterType(), ParameterType.POINT2D);

		checkInt("dynamic D column", d.getColInJacobiMatrix(), 0);
		checkInt("stable S1 starts one column after D", s1.getColInJacobiMatrix(), d.getColInJacobiMatrix() + 1);
		checkInt("stable S2 starts two columns after S1", s2.getColInJacobiMatrix(), s1.getColInJacobiMatrix() + 2);
		checkInt("intercept remains live after stable point block", intercept.getColInJacobiMatrix(), s2.getColInJacobiMatrix() + 2);
		checkInt("total live columns", net.getUnknownParameters().columnsInJacobi(), intercept.getColInJacobiMatrix() + 1);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS ESTIMATE MODEL SMOKE OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static double northing(double easting) {
		return MAL * easting + BHAT;
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			fail(what, Boolean.TRUE, Boolean.FALSE);
		else
			pass(what, Boolean.TRUE);
	}

	private static void checkInt(String what, int got, int expected) {
		if (got != expected)
			fail(what, Integer.valueOf(expected), Integer.valueOf(got));
		else
			pass(what, Integer.valueOf(got));
	}

	private static void checkEquals(String what, Object got, Object expected) {
		if (!expected.equals(got))
			fail(what, expected, got);
		else
			pass(what, got);
	}

	private static void pass(String what, Object got) {
		System.out.printf("  [PASS] %-48s got=%s%n", what, got);
	}

	private static void fail(String what, Object expected, Object got) {
		failures++;
		System.out.printf("  [FAIL] %-48s got=%s expected=%s%n", what, got, expected);
	}
}
