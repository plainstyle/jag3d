/***********************************************************************
 * CHIOS Stage 7 (refactored Stage 8): result writeback gate.
 *
 * Uses ChiosStraightProjectFactory.createVPW300Project() directly to
 * build the solve fixture, then verifies:
 *   - original JAG3D stable-point coordinates are unchanged post-solve
 *   - result objects contain correct E, derived N, bHat, group name, chainage
 *   - each dynamic point remains exactly one unknown column
 *   - the shared intercept remains exactly one live unknown
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameter;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosResultWriteBackTest {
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

		System.out.println("=== Capture stable coords before solve ===");
		double stableAx0 = stableA.getX0();
		double stableAy0 = stableA.getY0();
		double stableBx0 = stableB.getX0();
		double stableBy0 = stableB.getY0();
		double stableAx  = stableA.getX();
		double stableAy  = stableA.getY();
		double stableBx  = stableB.getX();
		double stableBy  = stableB.getY();

		System.out.println("\n=== VPW300 solve ===");
		EstimationStateType state = network.estimateModel();
		checkEquals("estimateModel status", state, EstimationStateType.ERROR_FREE_ESTIMATION);

		System.out.println("\n=== Collect CHIOS results ===");
		ChiosAdjustmentResult result = ChiosResultWriteBackService.collect(project, state);
		checkTrue("result is converged", result.isConverged());
		checkInt("group count", result.getGroupResults().size(), 1);
		checkInt("total point count", result.getAllPointResults().size(), 2);

		ChiosGroupResult group = result.getGroupResults().get(0);
		System.out.println("\n=== Group result: " + group.getGroupName() + " ===");
		checkEquals("group name", group.getGroupName(), "VPW300");
		checkClose("group bHat", group.getBHat(), ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
		checkTrue("group converged", group.isConverged());
		checkInt("source observation count > 0", group.getSourceObservationCount() > 0 ? 1 : 0, 1);

		System.out.println("\n=== Point results ===");
		ChiosPointResult pr589 = findPointResult(result, "VPW300(4,N,589)");
		ChiosPointResult pr612 = findPointResult(result, "VPW300(4,N,612)");
		checkTrue("result for D589 found", pr589 != null);
		checkTrue("result for D612 found", pr612 != null);

		checkEquals("D589 group name in result", pr589.getGroupName(), "VPW300");
		checkClose("D589 chainage", pr589.getChainage(), 589.0, ATOL);
		checkClose("D589 adjusted Easting", pr589.getAdjustedEasting(), E589, SOLVE_TOL);
		checkClose("D589 derived Northing", pr589.getDerivedNorthing(),
				ChiosStraightProjectFactory.VPW300_M_AL * E589 + ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);

		checkEquals("D612 group name in result", pr612.getGroupName(), "VPW300");
		checkClose("D612 chainage", pr612.getChainage(), 612.0, ATOL);
		checkClose("D612 adjusted Easting", pr612.getAdjustedEasting(), E612, SOLVE_TOL);
		checkClose("D612 derived Northing", pr612.getDerivedNorthing(),
				ChiosStraightProjectFactory.VPW300_M_AL * E612 + ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);

		System.out.println("\n=== Original JAG3D stable coordinates unchanged ===");
		checkClose("stable A X0 unchanged", stableA.getX0(), stableAx0, ATOL);
		checkClose("stable A Y0 unchanged", stableA.getY0(), stableAy0, ATOL);
		checkClose("stable B X0 unchanged", stableB.getX0(), stableBx0, ATOL);
		checkClose("stable B Y0 unchanged", stableB.getY0(), stableBy0, ATOL);
		checkClose("stable A X unchanged", stableA.getX(), stableAx, ATOL);
		checkClose("stable A Y unchanged", stableA.getY(), stableAy, ATOL);
		checkClose("stable B X unchanged", stableB.getX(), stableBx, ATOL);
		checkClose("stable B Y unchanged", stableB.getY(), stableBy, ATOL);

		System.out.println("\n=== Dynamic point remains one unknown column ===");
		checkTrue("D589 column assigned", d589.getColInJacobiMatrix() >= 0);
		checkTrue("D612 column assigned", d612.getColInJacobiMatrix() >= 0);
		checkInt("D589 and D612 are adjacent (gap == 1)", d612.getColInJacobiMatrix() - d589.getColInJacobiMatrix(), 1);

		System.out.println("\n=== Shared intercept remains one live unknown ===");
		checkTrue("bHat column assigned", intercept.getColInJacobiMatrix() >= 0);
		checkInt("live intercept count", countLiveIntercepts(network), 1);
		checkTrue("D589 and D612 share same intercept instance",
				d589.getIntercept() == intercept && d612.getIntercept() == intercept);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS RESULT WRITEBACK OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String pointName) {
		for (ChiosPointResult pr : result.getAllPointResults()) {
			if (pointName.equals(pr.getPointName()))
				return pr;
		}
		return null;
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
}
