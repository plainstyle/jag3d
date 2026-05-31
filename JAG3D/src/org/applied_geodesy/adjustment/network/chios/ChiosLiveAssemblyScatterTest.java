/***********************************************************************
 * CHIOS Stage 2: live NetworkAdjustment design-row scatter verification.
 *
 * This test uses the real NetworkAdjustment point/parameter admission path
 * and its own Jacobian assembly method. Expected values are computed from
 * the real Direction/HorizontalDistance partials and the straight-line
 * dynamic transform, not by calling DynamicScatter.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Method;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

import no.uib.cipr.matrix.Matrix;

public class ChiosLiveAssemblyScatterTest {
	private static final double MAL = -0.5;
	private static final double BHAT = 2350.0;
	private static final double ATOL = 1.0e-12;
	private static final double RTOL = 1.0e-10;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		System.out.println("=== Live NetworkAdjustment assembly scatter (Direction) ===");
		testStableToDynamic(true);
		testDynamicToStable(true);
		testDynamicToDynamic(true);
		testStableToStable(true);

		System.out.println("\n=== Live NetworkAdjustment assembly scatter (HorizontalDistance) ===");
		testStableToDynamic(false);
		testDynamicToStable(false);
		testDynamicToDynamic(false);
		testStableToStable(false);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("LIVE ASSEMBLY SCATTER OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testStableToDynamic(boolean direction) throws Exception {
		String tag = tag(direction) + " S->D";
		NetworkAdjustment net = new NetworkAdjustment();
		BestFitLineIntercept b = intercept();
		Point2D stable = new Point2D(tag + " S", 1000.0, 2000.0);
		DynamicPoint2D dynamic = dynamicPoint(tag + " D", 2300.0, b);

		Observation primary = observation(direction, 1, stable, dynamic);
		observation(direction, 2, stable, new Point2D(tag + " QS", 930.0, 2130.0));
		Observation filler = observation(direction, 3, dynamic, new Point2D(tag + " QD", 1210.0, 2670.0));
		link(b, primary, filler);

		checkTrue(tag + " add stable", net.addNewPoint(stable, null));
		checkTrue(tag + " add dynamic", net.addNewPoint(dynamic, null));
		checkTrue(tag + " add bHat", net.addAdditionalUnknownParameter(b));

		Matrix a = jacobian(net);
		int row = primary.getRowInJacobiMatrix();
		checkRow(tag + " primary row assigned", row >= 0);

		checkEntry(tag + " stable X", a, row, stable.getColInJacobiMatrix(), primary.diffXs());
		checkEntry(tag + " stable Y", a, row, stable.getColInJacobiMatrix() + 1, primary.diffYs());
		checkEntry(tag + " dynamic E", a, row, dynamic.getColInJacobiMatrix(), dynamicEndE(primary));
		checkEntry(tag + " bHat", a, row, b.getColInJacobiMatrix(), primary.diffXe());
	}

	private static void testDynamicToStable(boolean direction) throws Exception {
		String tag = tag(direction) + " D->S";
		NetworkAdjustment net = new NetworkAdjustment();
		BestFitLineIntercept b = intercept();
		DynamicPoint2D dynamic = dynamicPoint(tag + " D", 2300.0, b);
		Point2D stable = new Point2D(tag + " S", 1000.0, 2000.0);

		Observation primary = observation(direction, 1, dynamic, stable);
		Observation filler = observation(direction, 2, dynamic, new Point2D(tag + " QD", 1210.0, 2670.0));
		observation(direction, 3, stable, new Point2D(tag + " QS", 930.0, 2130.0));
		link(b, primary, filler);

		checkTrue(tag + " add dynamic", net.addNewPoint(dynamic, null));
		checkTrue(tag + " add stable", net.addNewPoint(stable, null));
		checkTrue(tag + " add bHat", net.addAdditionalUnknownParameter(b));

		Matrix a = jacobian(net);
		int row = primary.getRowInJacobiMatrix();
		checkRow(tag + " primary row assigned", row >= 0);

		checkEntry(tag + " dynamic E", a, row, dynamic.getColInJacobiMatrix(), dynamicStartE(primary));
		checkEntry(tag + " bHat", a, row, b.getColInJacobiMatrix(), primary.diffXs());
		checkEntry(tag + " stable X", a, row, stable.getColInJacobiMatrix(), primary.diffXe());
		checkEntry(tag + " stable Y", a, row, stable.getColInJacobiMatrix() + 1, primary.diffYe());
	}

	private static void testDynamicToDynamic(boolean direction) throws Exception {
		String tag = tag(direction) + " D->D";
		NetworkAdjustment net = new NetworkAdjustment();
		BestFitLineIntercept b = intercept();
		DynamicPoint2D d1 = dynamicPoint(tag + " D1", 2300.0, b);
		DynamicPoint2D d2 = dynamicPoint(tag + " D2", 2600.0, b);

		Observation primary = observation(direction, 1, d1, d2);
		Observation filler1 = observation(direction, 2, d1, new Point2D(tag + " Q1", 1210.0, 2670.0));
		Observation filler2 = observation(direction, 3, d2, new Point2D(tag + " Q2", 950.0, 2840.0));
		link(b, primary, filler1, filler2);

		checkTrue(tag + " add d1", net.addNewPoint(d1, null));
		checkTrue(tag + " add d2", net.addNewPoint(d2, null));
		checkTrue(tag + " add bHat", net.addAdditionalUnknownParameter(b));

		Matrix a = jacobian(net);
		int row = primary.getRowInJacobiMatrix();
		double bHatExpected = primary.diffXs() + primary.diffXe();
		checkRow(tag + " primary row assigned", row >= 0);

		checkEntry(tag + " d1 E", a, row, d1.getColInJacobiMatrix(), dynamicStartE(primary));
		checkEntry(tag + " d2 E", a, row, d2.getColInJacobiMatrix(), dynamicEndE(primary));
		checkEntry(tag + " bHat sum", a, row, b.getColInJacobiMatrix(), bHatExpected);
		checkDifferent(tag + " bHat not start overwrite", a.get(row, b.getColInJacobiMatrix()), primary.diffXs());
		checkDifferent(tag + " bHat not end overwrite", a.get(row, b.getColInJacobiMatrix()), primary.diffXe());
	}

	private static void testStableToStable(boolean direction) throws Exception {
		String tag = tag(direction) + " S->S";
		NetworkAdjustment net = new NetworkAdjustment();
		Point2D s1 = new Point2D(tag + " S1", 1000.0, 2000.0);
		Point2D s2 = new Point2D(tag + " S2", 1300.0, 2150.0);

		Observation primary = observation(direction, 1, s1, s2);
		observation(direction, 2, s1, new Point2D(tag + " Q1", 930.0, 2130.0));
		observation(direction, 3, s2, new Point2D(tag + " Q2", 1420.0, 2210.0));

		checkTrue(tag + " add s1", net.addNewPoint(s1, null));
		checkTrue(tag + " add s2", net.addNewPoint(s2, null));

		Matrix a = jacobian(net);
		int row = primary.getRowInJacobiMatrix();
		checkRow(tag + " primary row assigned", row >= 0);

		checkEntry(tag + " s1 X unchanged", a, row, s1.getColInJacobiMatrix(), primary.diffXs());
		checkEntry(tag + " s1 Y unchanged", a, row, s1.getColInJacobiMatrix() + 1, primary.diffYs());
		checkEntry(tag + " s2 X unchanged", a, row, s2.getColInJacobiMatrix(), primary.diffXe());
		checkEntry(tag + " s2 Y unchanged", a, row, s2.getColInJacobiMatrix() + 1, primary.diffYe());
	}

	private static Matrix jacobian(NetworkAdjustment net) throws Exception {
		Method method = NetworkAdjustment.class.getDeclaredMethod("getJacobiMatrix");
		method.setAccessible(true);
		return (Matrix)method.invoke(net);
	}

	private static Observation observation(boolean direction, int id, Point start, Point end) {
		return direction
				? new Direction(id, start, end, 0.0, 0.0, 0.0, 1.0, 0.0)
				: new HorizontalDistance(id, start, end, 0.0, 0.0, 0.0, 1.0, 0.0);
	}

	private static BestFitLineIntercept intercept() {
		return new BestFitLineIntercept("VPW300", MAL, BHAT);
	}

	private static DynamicPoint2D dynamicPoint(String name, double easting, BestFitLineIntercept b) {
		return new DynamicPoint2D(name, northing(easting), easting, b, easting, +1, 4, true);
	}

	private static void link(BestFitLineIntercept b, Observation... observations) {
		for (Observation observation : observations)
			b.setObservation(observation);
	}

	private static double dynamicStartE(Observation observation) {
		return observation.diffYs() + MAL * observation.diffXs();
	}

	private static double dynamicEndE(Observation observation) {
		return observation.diffYe() + MAL * observation.diffXe();
	}

	private static double northing(double easting) {
		return MAL * easting + BHAT;
	}

	private static String tag(boolean direction) {
		return direction ? "DIR" : "DIST";
	}

	private static void checkTrue(String what, boolean value) {
		checkRow(what, value);
	}

	private static void checkRow(String what, boolean ok) {
		if (!ok)
			failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkEntry(String what, Matrix a, int row, int col, double expected) {
		double got = a.get(row, col);
		boolean ok = close(got, expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-33s got=% .10e expected=% .10e%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkDifferent(String what, double got, double forbidden) {
		boolean ok = !close(got, forbidden);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-33s got=% .10e forbidden=% .10e%n",
				ok ? "PASS" : "FAIL", what, got, forbidden);
	}

	private static boolean close(double a, double b) {
		return Math.abs(a - b) <= ATOL + RTOL * Math.max(Math.abs(a), Math.abs(b));
	}
}
