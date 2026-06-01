/***********************************************************************
 * CHIOS Stage 4: VPW300 fixture adapter gate.
 *
 * Loads vpw300_fixture.csv via ChiosVPW300FixtureReader, inspects the
 * resulting raw NetworkAdjustment with ChiosReadOnlyNetworkAdapter, then
 * builds a live CHIOS project through ChiosStraightProjectFactory and
 * verifies that it is structurally and numerically identical to the
 * hard-coded factory project exercised by ChiosStraightProjectFactoryTest.
 *
 * The eight required checks:
 *   1. stable point count
 *   2. dynamic point count
 *   3. intercept count
 *   4. observation count
 *   5. unknown column layout
 *   6. Easting/Northing convention
 *   7. live intercept admission
 *   8. production Jacobian rows
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Method;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

import no.uib.cipr.matrix.Matrix;

public class ChiosVPW300FixtureAdapterTest {
	private static final double ATOL = 1.0e-12;
	private static final double RTOL = 1.0e-10;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();

		ChiosStraightProjectSpec spec = ChiosReadOnlyNetworkAdapter.inspect(
				fixture.getNetwork(),
				fixture.getAlignment());

		ChiosStraightProjectFactory.Project project = ChiosStraightProjectFactory.createProject(spec);
		NetworkAdjustment network = project.getNetworkAdjustment();
		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		DynamicPoint2D d1 = project.getDynamicPoints().get(0);
		DynamicPoint2D d2 = project.getDynamicPoints().get(1);
		Point2D s1 = project.getStablePoints().get(0);
		Point2D s2 = project.getStablePoints().get(1);
		Matrix a = jacobian(network);

		System.out.println("=== 1. Stable / dynamic / intercept counts ===");
		checkInt("stable point count",   project.getStablePoints().size(), 2);
		checkInt("dynamic point count",  project.getDynamicPoints().size(), 2);
		checkInt("intercept count",      project.getIntercepts().size(),    1);

		System.out.println("\n=== 2. Observation count ===");
		checkInt("project observation count",     project.getObservations().size(),       8);
		checkInt("network observation count",     network.getNumberOfObservations(),      8);

		System.out.println("\n=== 3. Unknown column layout ===");
		checkTrue("stable S1 is reference (col < 0)", s1.getColInJacobiMatrix() < 0);
		checkTrue("stable S2 is reference (col < 0)", s2.getColInJacobiMatrix() < 0);
		checkInt("dynamic D1 starts at column 0",     d1.getColInJacobiMatrix(), 0);
		checkInt("dynamic D2 follows D1 by one col",  d2.getColInJacobiMatrix() - d1.getColInJacobiMatrix(), 1);
		checkInt("intercept follows dynamic block",   intercept.getColInJacobiMatrix(), 2);
		checkInt("total unknown columns",             network.getNumberOfUnknownParameters(), 3);

		System.out.println("\n=== 4. Easting/Northing convention ===");
		checkClose("fixture A northing == factory NA",
				fixture.getAlignment().getNorthing(ChiosStraightProjectFactory.VPW300_EA),
				ChiosStraightProjectFactory.VPW300_NA, 1.0e-6);
		checkClose("fixture B northing == factory NB",
				fixture.getAlignment().getNorthing(ChiosStraightProjectFactory.VPW300_EB),
				ChiosStraightProjectFactory.VPW300_NB, 1.0e-6);
		checkClose("D1 stores Easting in Y",         d1.getY(), 266198.000, 1.0e-12);
		checkClose("D1 stores derived Northing in X",
				d1.getX(), ChiosStraightProjectFactory.northing(d1.getY()), 1.0e-6);
		checkApart("D1 swapped E/N remains detectable",
				ChiosStraightProjectFactory.northing(d1.getX()), d1.getY(), 1.0);

		System.out.println("\n=== 5. Live intercept admission ===");
		checkTrue("intercept is in live unknown set", network.getUnknownParameters().contains(intercept));
		checkTrue("intercept linked to 6 observations", intercept.getObservations().size() == 6);

		System.out.println("\n=== 6. Production Jacobian rows: stable-to-dynamic ===");
		checkDynamicEnd(project.getStableToDynamicDirection(), a, d1, intercept);
		checkZeroCol(project.getStableToDynamicDirection(), a, d2);
		checkDynamicEnd(project.getStableToDynamicDistance(), a, d1, intercept);
		checkZeroCol(project.getStableToDynamicDistance(), a, d2);

		System.out.println("\n=== 7. Production Jacobian rows: dynamic-to-stable ===");
		checkDynamicStart(project.getDynamicToStableDirection(), a, d1, intercept);
		checkZeroCol(project.getDynamicToStableDirection(), a, d2);
		checkDynamicStart(project.getDynamicToStableDistance(), a, d1, intercept);
		checkZeroCol(project.getDynamicToStableDistance(), a, d2);

		System.out.println("\n=== 8. Production Jacobian rows: dynamic-to-dynamic ===");
		checkDynamicStartE(project.getDynamicToDynamicDirection(), a, d1);
		checkDynamicEndE(project.getDynamicToDynamicDirection(), a, d2);
		checkEntry("D->D direction bHat additive sum",
				a, project.getDynamicToDynamicDirection().getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(),
				project.getDynamicToDynamicDirection().diffXs() + project.getDynamicToDynamicDirection().diffXe());
		checkDynamicStartE(project.getDynamicToDynamicDistance(), a, d1);
		checkDynamicEndE(project.getDynamicToDynamicDistance(), a, d2);
		checkEntry("D->D distance bHat additive sum",
				a, project.getDynamicToDynamicDistance().getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(),
				project.getDynamicToDynamicDistance().diffXs() + project.getDynamicToDynamicDistance().diffXe());

		System.out.println("\n=== Stable-to-stable (all unknown columns zero) ===");
		checkAllDynamicColumnsZero(project.getStableToStableDirection(), a, d1, d2, intercept);
		checkAllDynamicColumnsZero(project.getStableToStableDistance(),  a, d1, d2, intercept);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS VPW300 FIXTURE ADAPTER GATE PASSED");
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

	private static void checkDynamicEnd(Observation obs, Matrix a, DynamicPoint2D d, BestFitLineIntercept intercept) {
		checkDynamicEndE(obs, a, d);
		checkEntry(label(obs) + " dynamic end bHat",
				a, obs.getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(), obs.diffXe());
	}

	private static void checkDynamicEndE(Observation obs, Matrix a, DynamicPoint2D d) {
		checkEntry(label(obs) + " dynamic end E",
				a, obs.getRowInJacobiMatrix(), d.getColInJacobiMatrix(), dynamicEndE(obs));
	}

	private static void checkDynamicStart(Observation obs, Matrix a, DynamicPoint2D d, BestFitLineIntercept intercept) {
		checkDynamicStartE(obs, a, d);
		checkEntry(label(obs) + " dynamic start bHat",
				a, obs.getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(), obs.diffXs());
	}

	private static void checkDynamicStartE(Observation obs, Matrix a, DynamicPoint2D d) {
		checkEntry(label(obs) + " dynamic start E",
				a, obs.getRowInJacobiMatrix(), d.getColInJacobiMatrix(), dynamicStartE(obs));
	}

	private static void checkZeroCol(Observation obs, Matrix a, DynamicPoint2D d) {
		checkEntry(label(obs) + " zero col for " + d.getName(),
				a, obs.getRowInJacobiMatrix(), d.getColInJacobiMatrix(), 0.0);
	}

	private static void checkAllDynamicColumnsZero(Observation obs, Matrix a,
			DynamicPoint2D d1, DynamicPoint2D d2, BestFitLineIntercept intercept) {
		int row = obs.getRowInJacobiMatrix();
		checkEntry(label(obs) + " d1 col zero",        a, row, d1.getColInJacobiMatrix(),        0.0);
		checkEntry(label(obs) + " d2 col zero",        a, row, d2.getColInJacobiMatrix(),        0.0);
		checkEntry(label(obs) + " intercept col zero", a, row, intercept.getColInJacobiMatrix(), 0.0);
	}

	private static double dynamicStartE(Observation obs) {
		return obs.diffYs() + ChiosStraightProjectFactory.VPW300_M_AL * obs.diffXs();
	}

	private static double dynamicEndE(Observation obs) {
		return obs.diffYe() + ChiosStraightProjectFactory.VPW300_M_AL * obs.diffXe();
	}

	private static String label(Observation obs) {
		return obs.getClass().getSimpleName() + "#" + obs.getId();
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
		System.out.printf("  [%s] %-44s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-44s got=% .10f expected=% .10f%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-44s |delta|=% .3f%n", ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	private static void checkEntry(String what, Matrix a, int row, int col, double expected) {
		double got = a.get(row, col);
		boolean ok = close(got, expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-44s got=% .10e expected=% .10e%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static boolean close(double a, double b) {
		return Math.abs(a - b) <= ATOL + RTOL * Math.max(Math.abs(a), Math.abs(b));
	}
}
