/***********************************************************************
 * CHIOS Stage 8: factory solvability gate.
 *
 * Verifies that ChiosStraightProjectFactory.createVPW300Project() builds
 * a genuinely solvable network:
 *   - stable control points are reference points (not unknown columns)
 *   - dynamic points retain exactly one unknown column each
 *   - shared BestFitLineIntercept is exactly one live unknown
 *   - estimateModel() converges to truth from truth initial values
 *   - original JAG3D stable-point coordinates are unchanged post-solve
 *   - VPW300 E/N convention is correct (swapped coords are detectable)
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameter;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosStraightProjectFactorySolvableTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E612 = 266030.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		ChiosStraightProjectFactory.Project project = ChiosStraightProjectFactory.createVPW300Project();
		NetworkAdjustment network = project.getNetworkAdjustment();
		network.setMaximalNumberOfIterations(20);

		Point2D stableA = project.getStablePoints().get(0);
		Point2D stableB = project.getStablePoints().get(1);
		DynamicPoint2D d589 = project.getDynamicPoints().get(0);
		DynamicPoint2D d612 = project.getDynamicPoints().get(1);
		BestFitLineIntercept intercept = project.getIntercepts().get(0);

		System.out.println("=== VPW300 E/N convention ===");
		checkApart("swapped E/N is detectable: northing(E589) != N589",
				ChiosStraightProjectFactory.northing(E589), E589, 1.0);
		checkClose("d589 Y stores Easting", d589.getY(), E589, ATOL);
		checkClose("d612 Y stores Easting", d612.getY(), E612, ATOL);
		checkClose("d589 X stores derived Northing", d589.getX(),
				ChiosStraightProjectFactory.VPW300_M_AL * E589 + ChiosStraightProjectFactory.VPW300_B_HAT, 1.0e-6);

		System.out.println("\n=== Stable points are reference points ===");
		checkTrue("stableA col < 0 (not an unknown)", stableA.getColInJacobiMatrix() < 0);
		checkTrue("stableB col < 0 (not an unknown)", stableB.getColInJacobiMatrix() < 0);
		checkInt("network unknown count = 3", network.getNumberOfUnknownParameters(), 3);

		System.out.println("\n=== Dynamic points: one unknown column each ===");
		checkInt("d589 at col 0", d589.getColInJacobiMatrix(), 0);
		checkInt("d612 follows d589 by one column", d612.getColInJacobiMatrix() - d589.getColInJacobiMatrix(), 1);
		checkEquals("d589 parameter type is POINT2D_DYNAMIC",
				d589.getParameterType(), ParameterType.POINT2D_DYNAMIC);
		checkEquals("d612 parameter type is POINT2D_DYNAMIC",
				d612.getParameterType(), ParameterType.POINT2D_DYNAMIC);

		System.out.println("\n=== Shared intercept: one live unknown ===");
		checkInt("intercept at col 2", intercept.getColInJacobiMatrix(), 2);
		checkInt("live intercept count", countLiveIntercepts(network), 1);
		checkTrue("d589 and d612 share the same intercept", d589.getIntercept() == intercept && d612.getIntercept() == intercept);

		System.out.println("\n=== Capture stable coords before solve ===");
		double ax = stableA.getX(), ay = stableA.getY();
		double bx = stableB.getX(), by = stableB.getY();
		double ax0 = stableA.getX0(), ay0 = stableA.getY0();
		double bx0 = stableB.getX0(), by0 = stableB.getY0();

		System.out.println("\n=== estimateModel() solves to truth ===");
		EstimationStateType state = network.estimateModel();
		checkEquals("estimateModel converged", state, EstimationStateType.ERROR_FREE_ESTIMATION);

		System.out.println("\n=== Converged dynamic values ===");
		checkClose("d589 Easting converged to truth", d589.getEasting(), E589, SOLVE_TOL);
		checkClose("d612 Easting converged to truth", d612.getEasting(), E612, SOLVE_TOL);
		checkClose("shared bHat converged to truth", intercept.getValue(), ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
		checkClose("d589 derived Northing",
				d589.getX(), intercept.getMalSlope() * d589.getEasting() + intercept.getValue(), ATOL);
		checkClose("d612 derived Northing",
				d612.getX(), intercept.getMalSlope() * d612.getEasting() + intercept.getValue(), ATOL);

		System.out.println("\n=== Stable coords unchanged after solve ===");
		checkClose("stableA X unchanged", stableA.getX(), ax, ATOL);
		checkClose("stableA Y unchanged", stableA.getY(), ay, ATOL);
		checkClose("stableB X unchanged", stableB.getX(), bx, ATOL);
		checkClose("stableB Y unchanged", stableB.getY(), by, ATOL);
		checkClose("stableA X0 unchanged", stableA.getX0(), ax0, ATOL);
		checkClose("stableA Y0 unchanged", stableA.getY0(), ay0, ATOL);
		checkClose("stableB X0 unchanged", stableB.getX0(), bx0, ATOL);
		checkClose("stableB Y0 unchanged", stableB.getY0(), by0, ATOL);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS STRAIGHT PROJECT FACTORY SOLVABLE OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static int countLiveIntercepts(NetworkAdjustment network) {
		int count = 0;
		for (UnknownParameter parameter : network.getUnknownParameters()) {
			if (parameter instanceof BestFitLineIntercept && parameter.getColInJacobiMatrix() >= 0)
				count++;
		}
		return count;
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
		System.out.printf("  [%s] %-52s got=%s expected=%s%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-52s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-52s got=% .12f expected=% .12f tol=% .1e%n",
				ok ? "PASS" : "FAIL", what, got, expected, tolerance);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-52s |delta|=% .3f%n", ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}
}
