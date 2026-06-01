/***********************************************************************
 * CHIOS Stage 3 (updated Stage 8): VPW300-style straight-line project
 * factory gate.
 *
 * Builds a real NetworkAdjustment through the non-GUI project factory and
 * verifies live unknown admission plus the production Jacobian rows.
 *
 * Stage 8 update: stable points are reference points (not unknowns), so
 * the network has 3 unknowns (d589 col 0, d612 col 1, bHat col 2) and
 * stable-point partial columns no longer appear in the Jacobi matrix.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Method;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

import no.uib.cipr.matrix.Matrix;

public class ChiosStraightProjectFactoryTest {
	private static final double ATOL = 1.0e-12;
	private static final double RTOL = 1.0e-10;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		ChiosStraightProjectFactory.Project project = ChiosStraightProjectFactory.createVPW300Project();
		NetworkAdjustment network = project.getNetworkAdjustment();
		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		DynamicPoint2D d1 = project.getDynamicPoints().get(0);
		DynamicPoint2D d2 = project.getDynamicPoints().get(1);
		Point2D s1 = project.getStablePoints().get(0);
		Point2D s2 = project.getStablePoints().get(1);
		Matrix a = jacobian(network);

		System.out.println("=== VPW300 straight-line project factory counts ===");
		checkInt("stable point count", project.getStablePoints().size(), 2);
		checkInt("dynamic point count", project.getDynamicPoints().size(), 2);
		checkInt("intercept count", project.getIntercepts().size(), 1);
		checkInt("factory observation count", project.getObservations().size(), 8);
		checkInt("NetworkAdjustment observation count", network.getNumberOfObservations(), 8);
		checkInt("NetworkAdjustment unknown columns", network.getNumberOfUnknownParameters(), 3);

		System.out.println("\n=== VPW300 Easting/Northing convention ===");
		checkClose("A northing from factory line", ChiosStraightProjectFactory.northing(ChiosStraightProjectFactory.VPW300_EA), ChiosStraightProjectFactory.VPW300_NA, 1.0e-6);
		checkClose("B northing from factory line", ChiosStraightProjectFactory.northing(ChiosStraightProjectFactory.VPW300_EB), ChiosStraightProjectFactory.VPW300_NB, 1.0e-6);
		checkClose("D1 stores Easting in Y", d1.getY(), 266198.000, 1.0e-12);
		checkClose("D1 stores derived Northing in X", d1.getX(), ChiosStraightProjectFactory.northing(d1.getY()), 1.0e-6);
		checkApart("D1 swapped E/N remains detectable", ChiosStraightProjectFactory.northing(d1.getX()), d1.getY(), 1.0);

		System.out.println("\n=== Live unknown layout (stable = reference, not unknown) ===");
		checkTrue("stable S1 is a reference point (col < 0)", s1.getColInJacobiMatrix() < 0);
		checkTrue("stable S2 is a reference point (col < 0)", s2.getColInJacobiMatrix() < 0);
		checkInt("dynamic D1 one-column start", d1.getColInJacobiMatrix(), 0);
		checkInt("dynamic D2 follows D1 by one column", d2.getColInJacobiMatrix() - d1.getColInJacobiMatrix(), 1);
		checkInt("intercept follows dynamic block", intercept.getColInJacobiMatrix(), 2);
		checkTrue("intercept is in live unknown set", network.getUnknownParameters().contains(intercept));
		checkTrue("intercept is linked to observations", intercept.getObservations().size() == 6);

		System.out.println("\n=== Production Jacobian rows: stable-to-dynamic ===");
		checkDynamicEnd(project.getStableToDynamicDirection(), a, d1, intercept);
		checkZeroColumns(project.getStableToDynamicDirection(), a, d2);
		checkDynamicEnd(project.getStableToDynamicDistance(), a, d1, intercept);
		checkZeroColumns(project.getStableToDynamicDistance(), a, d2);

		System.out.println("\n=== Production Jacobian rows: dynamic-to-stable ===");
		checkDynamicStart(project.getDynamicToStableDirection(), a, d1, intercept);
		checkZeroColumns(project.getDynamicToStableDirection(), a, d2);
		checkDynamicStart(project.getDynamicToStableDistance(), a, d1, intercept);
		checkZeroColumns(project.getDynamicToStableDistance(), a, d2);

		System.out.println("\n=== Production Jacobian rows: dynamic-to-dynamic ===");
		checkDynamicStartE(project.getDynamicToDynamicDirection(), a, d1);
		checkDynamicEndE(project.getDynamicToDynamicDirection(), a, d2);
		checkEntry("D->D direction bHat additive sum", a, project.getDynamicToDynamicDirection().getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(),
				project.getDynamicToDynamicDirection().diffXs() + project.getDynamicToDynamicDirection().diffXe());
		checkDynamicStartE(project.getDynamicToDynamicDistance(), a, d1);
		checkDynamicEndE(project.getDynamicToDynamicDistance(), a, d2);
		checkEntry("D->D distance bHat additive sum", a, project.getDynamicToDynamicDistance().getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(),
				project.getDynamicToDynamicDistance().diffXs() + project.getDynamicToDynamicDistance().diffXe());

		System.out.println("\n=== Production Jacobian rows: stable-to-stable (all unknowns zero) ===");
		checkAllDynamicColumnsZero(project.getStableToStableDirection(), a, d1, d2, intercept);
		checkAllDynamicColumnsZero(project.getStableToStableDistance(), a, d1, d2, intercept);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS STRAIGHT PROJECT FACTORY GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static Matrix jacobian(NetworkAdjustment network) throws Exception {
		Method method = NetworkAdjustment.class.getDeclaredMethod("getJacobiMatrix");
		method.setAccessible(true);
		return (Matrix)method.invoke(network);
	}

	private static void checkDynamicStart(Observation observation, Matrix a, DynamicPoint2D dynamicPoint, BestFitLineIntercept intercept) {
		checkDynamicStartE(observation, a, dynamicPoint);
		checkEntry(label(observation) + " dynamic start bHat", a, observation.getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(), observation.diffXs());
	}

	private static void checkDynamicStartE(Observation observation, Matrix a, DynamicPoint2D dynamicPoint) {
		int row = observation.getRowInJacobiMatrix();
		checkEntry(label(observation) + " dynamic start E", a, row, dynamicPoint.getColInJacobiMatrix(), dynamicStartE(observation));
	}

	private static void checkDynamicEnd(Observation observation, Matrix a, DynamicPoint2D dynamicPoint, BestFitLineIntercept intercept) {
		checkDynamicEndE(observation, a, dynamicPoint);
		checkEntry(label(observation) + " dynamic end bHat", a, observation.getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(), observation.diffXe());
	}

	private static void checkDynamicEndE(Observation observation, Matrix a, DynamicPoint2D dynamicPoint) {
		int row = observation.getRowInJacobiMatrix();
		checkEntry(label(observation) + " dynamic end E", a, row, dynamicPoint.getColInJacobiMatrix(), dynamicEndE(observation));
	}

	private static void checkZeroColumns(Observation observation, Matrix a, DynamicPoint2D point) {
		int row = observation.getRowInJacobiMatrix();
		checkEntry(label(observation) + " zero col for " + point.getName(), a, row, point.getColInJacobiMatrix(), 0.0);
	}

	private static void checkAllDynamicColumnsZero(Observation observation, Matrix a,
			DynamicPoint2D d1, DynamicPoint2D d2, BestFitLineIntercept intercept) {
		int row = observation.getRowInJacobiMatrix();
		checkEntry(label(observation) + " d1 col zero", a, row, d1.getColInJacobiMatrix(), 0.0);
		checkEntry(label(observation) + " d2 col zero", a, row, d2.getColInJacobiMatrix(), 0.0);
		checkEntry(label(observation) + " intercept col zero", a, row, intercept.getColInJacobiMatrix(), 0.0);
	}

	private static double dynamicStartE(Observation observation) {
		return observation.diffYs() + ChiosStraightProjectFactory.VPW300_M_AL * observation.diffXs();
	}

	private static double dynamicEndE(Observation observation) {
		return observation.diffYe() + ChiosStraightProjectFactory.VPW300_M_AL * observation.diffXe();
	}

	private static String label(Observation observation) {
		return observation.getClass().getSimpleName() + "#" + observation.getId();
	}

	private static void checkTrue(String what, boolean ok) {
		if (!ok)
			failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-42s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkEntry(String what, Matrix a, int row, int col, double expected) {
		double got = a.get(row, col);
		boolean ok = close(got, expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-42s got=% .10e expected=% .10e%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-42s got=% .10f expected=% .10f%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		double gap = Math.abs(a - b);
		boolean ok = gap >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-42s |delta|=% .3f%n", ok ? "PASS" : "FAIL", what, gap);
	}

	private static boolean close(double a, double b) {
		return Math.abs(a - b) <= ATOL + RTOL * Math.max(Math.abs(a), Math.abs(b));
	}
}
