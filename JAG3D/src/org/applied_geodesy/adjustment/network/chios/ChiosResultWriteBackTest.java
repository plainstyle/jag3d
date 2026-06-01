/***********************************************************************
 * CHIOS Stage 7: result writeback gate.
 *
 * Runs the VPW300 solve fixture (same observation geometry as Stage 6)
 * and verifies:
 *   - original JAG3D stable-point coordinates are unchanged post-solve
 *   - result objects contain correct E, derived N, bHat, group name, chainage
 *   - each dynamic point remains exactly one unknown column
 *   - the shared intercept remains exactly one live unknown
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.List;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameter;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;
import org.applied_geodesy.adjustment.network.observation.group.DirectionGroup;
import org.applied_geodesy.adjustment.network.observation.group.HorizontalDistanceGroup;

public class ChiosResultWriteBackTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E612 = 266030.000;
	private static final double DIRECTION_STD = 1.0e-6;
	private static final double DISTANCE_STD = 1.0e-3;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		Fixture fixture = buildFixture();

		System.out.println("=== Capture stable coords before solve ===");
		double stableAx0 = fixture.stableA.getX0();
		double stableAy0 = fixture.stableA.getY0();
		double stableBx0 = fixture.stableB.getX0();
		double stableBy0 = fixture.stableB.getY0();
		double stableAx  = fixture.stableA.getX();
		double stableAy  = fixture.stableA.getY();
		double stableBx  = fixture.stableB.getX();
		double stableBy  = fixture.stableB.getY();

		System.out.println("\n=== VPW300 solve ===");
		EstimationStateType state = fixture.network.estimateModel();
		checkEquals("estimateModel status", state, EstimationStateType.ERROR_FREE_ESTIMATION);

		System.out.println("\n=== Collect CHIOS results ===");
		ChiosAdjustmentResult result = ChiosResultWriteBackService.collect(
				fixture.network,
				fixture.dynamicPoints,
				fixture.intercepts,
				state);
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
		checkClose("stable A X0 unchanged", fixture.stableA.getX0(), stableAx0, ATOL);
		checkClose("stable A Y0 unchanged", fixture.stableA.getY0(), stableAy0, ATOL);
		checkClose("stable B X0 unchanged", fixture.stableB.getX0(), stableBx0, ATOL);
		checkClose("stable B Y0 unchanged", fixture.stableB.getY0(), stableBy0, ATOL);
		checkClose("stable A X unchanged", fixture.stableA.getX(), stableAx, ATOL);
		checkClose("stable A Y unchanged", fixture.stableA.getY(), stableAy, ATOL);
		checkClose("stable B X unchanged", fixture.stableB.getX(), stableBx, ATOL);
		checkClose("stable B Y unchanged", fixture.stableB.getY(), stableBy, ATOL);

		System.out.println("\n=== Dynamic point remains one unknown column ===");
		DynamicPoint2D d589 = fixture.dynamicPoints.get(0);
		DynamicPoint2D d612 = fixture.dynamicPoints.get(1);
		checkTrue("D589 column assigned", d589.getColInJacobiMatrix() >= 0);
		checkTrue("D612 column assigned", d612.getColInJacobiMatrix() >= 0);
		checkInt("D589 and D612 are adjacent (gap == 1)", d612.getColInJacobiMatrix() - d589.getColInJacobiMatrix(), 1);

		System.out.println("\n=== Shared intercept remains one live unknown ===");
		BestFitLineIntercept intercept = fixture.intercepts.get(0);
		checkTrue("bHat column assigned", intercept.getColInJacobiMatrix() >= 0);
		checkInt("live intercept count", countLiveIntercepts(fixture.network), 1);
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

	private static Fixture buildFixture() {
		Fixture f = new Fixture();
		f.network = new NetworkAdjustment();
		f.network.setMaximalNumberOfIterations(20);

		f.stableA = new Point2D("VPW300-A", ChiosStraightProjectFactory.VPW300_NA, ChiosStraightProjectFactory.VPW300_EA);
		f.stableB = new Point2D("VPW300-B", ChiosStraightProjectFactory.VPW300_NB, ChiosStraightProjectFactory.VPW300_EB);
		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", ChiosStraightProjectFactory.VPW300_M_AL, ChiosStraightProjectFactory.VPW300_B_HAT);

		DynamicPoint2D d589 = dynamicPoint("VPW300(4,N,589)", E589, intercept, 589.0);
		DynamicPoint2D d612 = dynamicPoint("VPW300(4,N,612)", E612, intercept, 612.0);
		f.dynamicPoints.add(d589);
		f.dynamicPoints.add(d612);
		f.intercepts.add(intercept);

		DirectionGroup dirGroup = new DirectionGroup(1);
		HorizontalDistanceGroup distGroup = new HorizontalDistanceGroup(2);

		observedDirection(dirGroup, 1, f.stableA, f.stableB);
		observedDistance(distGroup, 2, f.stableA, f.stableB);
		Direction d1 = observedDirection(dirGroup, 3, f.stableA, d589);
		HorizontalDistance h1 = observedDistance(distGroup, 4, f.stableA, d589);
		Direction d2 = observedDirection(dirGroup, 5, d589, f.stableB);
		HorizontalDistance h2 = observedDistance(distGroup, 6, d589, f.stableB);
		Direction d3 = observedDirection(dirGroup, 7, d589, d612);
		HorizontalDistance h3 = observedDistance(distGroup, 8, d589, d612);
		Direction d4 = observedDirection(dirGroup, 9, f.stableB, d612);
		HorizontalDistance h4 = observedDistance(distGroup, 10, f.stableB, d612);

		intercept.setObservation(d1);
		intercept.setObservation(h1);
		intercept.setObservation(d2);
		intercept.setObservation(h2);
		intercept.setObservation(d3);
		intercept.setObservation(h3);
		intercept.setObservation(d4);
		intercept.setObservation(h4);

		checkTrue("addReferencePoint(stable A)", f.network.addReferencePoint(f.stableA, null));
		checkTrue("addReferencePoint(stable B)", f.network.addReferencePoint(f.stableB, null));
		checkTrue("addNewPoint(dynamic 589)", f.network.addNewPoint(d589, null));
		checkTrue("addNewPoint(dynamic 612)", f.network.addNewPoint(d612, null));
		checkTrue("addAdditionalUnknownParameter(bHat)", f.network.addAdditionalUnknownParameter(intercept));

		return f;
	}

	private static Direction observedDirection(DirectionGroup group, int id, Point2D start, Point2D end) {
		Direction d = new Direction(id, start, end, 0.0, 0.0, 0.0, DIRECTION_STD, 0.0);
		group.add(d);
		d.setValueApriori(d.getValueAposteriori());
		return d;
	}

	private static HorizontalDistance observedDistance(HorizontalDistanceGroup group, int id, Point2D start, Point2D end) {
		HorizontalDistance h = new HorizontalDistance(id, start, end, 0.0, 0.0, 0.0, DISTANCE_STD, 0.0);
		group.add(h);
		h.setValueApriori(h.getValueAposteriori());
		return h;
	}

	private static DynamicPoint2D dynamicPoint(String name, double easting, BestFitLineIntercept intercept, double num) {
		return new DynamicPoint2D(name, northing(easting), easting, intercept, num, +1, 4, true);
	}

	private static double northing(double easting) {
		return ChiosStraightProjectFactory.VPW300_M_AL * easting + ChiosStraightProjectFactory.VPW300_B_HAT;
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

	private static final class Fixture {
		NetworkAdjustment network;
		Point2D stableA;
		Point2D stableB;
		final List<DynamicPoint2D> dynamicPoints = new ArrayList<DynamicPoint2D>();
		final List<BestFitLineIntercept> intercepts = new ArrayList<BestFitLineIntercept>();
	}
}
