/***********************************************************************
 * CHIOS Stage 4: read-only adapter gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameter;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

import no.uib.cipr.matrix.Matrix;

public class ChiosReadOnlyAdapterTest {
	private static final double ATOL = 1.0e-12;
	private static final double RTOL = 1.0e-10;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testIdParser();

		Fixture fixture = buildNetwork();
		int observationsBefore = fixture.network.getNumberOfObservations();
		int unknownsBefore = fixture.network.getNumberOfUnknownParameters();
		Map<Point, Integer> columnsBefore = columns(fixture.stableA, fixture.stableB, fixture.dynamic589, fixture.dynamic612);
		checkFalse("fixture has no live intercept before adapter", hasLiveIntercept(fixture.network));

		ChiosStraightProjectSpec spec = ChiosReadOnlyNetworkAdapter.inspect(fixture.network, alignment());

		System.out.println("\n=== Read-only adapter classification ===");
		checkInt("stable points classified", spec.getStablePoints().size(), 2);
		checkInt("dynamic points classified", spec.getDynamicPoints().size(), 2);
		checkInt("dynamic groups classified", spec.getDynamicGroups().size(), 1);
		checkInt("adapter observation count", spec.getObservations().size(), 8);
		checkEquals("first dynamic alignment", spec.getDynamicPoints().get(0).getId().getAlignmentName(), "VPW300");
		checkInt("first dynamic module", spec.getDynamicPoints().get(0).getId().getModuleNumber(), 4);
		checkEquals("first dynamic side", Character.toString(spec.getDynamicPoints().get(0).getId().getSide()), "N");
		checkClose("first dynamic num", spec.getDynamicPoints().get(0).getId().getNum(), 589.0, 0.0);
		checkTrue("stable A remains stable", containsPoint(spec.getStablePoints(), fixture.stableA));
		checkTrue("stable B remains stable", containsPoint(spec.getStablePoints(), fixture.stableB));

		System.out.println("\n=== Read-only adapter non-mutation ===");
		checkInt("observation count unchanged", fixture.network.getNumberOfObservations(), observationsBefore);
		checkInt("unknown count unchanged", fixture.network.getNumberOfUnknownParameters(), unknownsBefore);
		checkColumnsUnchanged(columnsBefore);
		checkFalse("adapter inserted no live intercept", hasLiveIntercept(fixture.network));

		System.out.println("\n=== Spec can build live CHIOS project ===");
		ChiosStraightProjectFactory.Project project = ChiosStraightProjectFactory.createProject(spec);
		NetworkAdjustment builtNetwork = project.getNetworkAdjustment();
		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		Matrix a = jacobian(builtNetwork);
		checkInt("built stable count", project.getStablePoints().size(), 2);
		checkInt("built dynamic count", project.getDynamicPoints().size(), 2);
		checkInt("built intercept count", project.getIntercepts().size(), 1);
		checkInt("built observation count", builtNetwork.getNumberOfObservations(), 8);
		checkInt("built unknown columns", builtNetwork.getNumberOfUnknownParameters(), 7);
		checkTrue("built intercept is live", builtNetwork.getUnknownParameters().contains(intercept));
		checkInt("built dynamic point column gap", project.getDynamicPoints().get(1).getColInJacobiMatrix() - project.getDynamicPoints().get(0).getColInJacobiMatrix(), 1);
		checkStableStart(project.getStableToStableDirection(), a, project.getStablePoints().get(0));
		checkStableEnd(project.getStableToStableDistance(), a, project.getStablePoints().get(1));
		checkDynamicEnd(project.getStableToDynamicDirection(), a, project.getDynamicPoints().get(0), intercept);
		checkDynamicStart(project.getDynamicToStableDistance(), a, project.getDynamicPoints().get(0), intercept);
		checkDynamicStartE(project.getDynamicToDynamicDirection(), a, project.getDynamicPoints().get(0));
		checkDynamicEndE(project.getDynamicToDynamicDirection(), a, project.getDynamicPoints().get(1));
		checkEntry("built D->D direction bHat sum", a, project.getDynamicToDynamicDirection().getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(),
				project.getDynamicToDynamicDirection().diffXs() + project.getDynamicToDynamicDirection().diffXe());

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS READ-ONLY ADAPTER GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testIdParser() {
		System.out.println("=== CHIOS dynamic point id parser ===");
		ChiosDynamicPointId id = ChiosDynamicPointId.parse("VPW300(4,N,589)");
		checkEquals("group parsed", id.getAlignmentName(), "VPW300");
		checkInt("module parsed", id.getModuleNumber(), 4);
		checkEquals("side parsed", Character.toString(id.getSide()), "N");
		checkClose("num parsed", id.getNum(), 589.0, 0.0);
		expectInvalid("VPW300(4,Q,589)");
		expectInvalid("VPW300(4,n,589)");
		expectInvalid("VPW300(4,N)");
		expectInvalid("VPW300 4,N,589");
	}

	private static Fixture buildNetwork() {
		Fixture fixture = new Fixture();
		fixture.network = new NetworkAdjustment();
		fixture.stableA = new Point2D("VPW300-A", ChiosStraightProjectFactory.VPW300_NA, ChiosStraightProjectFactory.VPW300_EA);
		fixture.stableB = new Point2D("VPW300-B", ChiosStraightProjectFactory.VPW300_NB, ChiosStraightProjectFactory.VPW300_EB);
		fixture.dynamic589 = new Point2D("VPW300(4,N,589)", ChiosStraightProjectFactory.northing(266198.000), 266198.000);
		fixture.dynamic612 = new Point2D("VPW300(4,N,612)", ChiosStraightProjectFactory.northing(266030.000), 266030.000);

		new Direction(1, fixture.stableA, fixture.stableB, 0.0, 0.0, 0.0, 0.003, 0.0);
		new HorizontalDistance(2, fixture.stableA, fixture.stableB, 0.0, 0.0, 0.0, 0.003, 0.0);
		new Direction(3, fixture.stableA, fixture.dynamic589, 0.0, 0.0, 0.0, 0.003, 0.0);
		new HorizontalDistance(4, fixture.stableA, fixture.dynamic589, 0.0, 0.0, 0.0, 0.003, 0.0);
		new Direction(5, fixture.dynamic589, fixture.stableB, 0.0, 0.0, 0.0, 0.003, 0.0);
		new HorizontalDistance(6, fixture.dynamic589, fixture.stableB, 0.0, 0.0, 0.0, 0.003, 0.0);
		new Direction(7, fixture.dynamic589, fixture.dynamic612, 0.0, 0.0, 0.0, 0.003, 0.0);
		new HorizontalDistance(8, fixture.dynamic589, fixture.dynamic612, 0.0, 0.0, 0.0, 0.003, 0.0);

		addNewPoint(fixture.network, fixture.stableA);
		addNewPoint(fixture.network, fixture.stableB);
		addNewPoint(fixture.network, fixture.dynamic589);
		addNewPoint(fixture.network, fixture.dynamic612);
		return fixture;
	}

	private static ChiosStraightProjectSpec.AlignmentParameters alignment() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
	}

	private static void addNewPoint(NetworkAdjustment network, Point2D point) {
		if (!network.addNewPoint(point, null))
			throw new IllegalStateException("Point was not accepted into fixture network: " + point.getName());
	}

	private static Map<Point, Integer> columns(Point... points) {
		Map<Point, Integer> columns = new LinkedHashMap<Point, Integer>();
		for (Point point : points)
			columns.put(point, point.getColInJacobiMatrix());
		return columns;
	}

	private static void checkColumnsUnchanged(Map<Point, Integer> columnsBefore) {
		for (Map.Entry<Point, Integer> entry : columnsBefore.entrySet())
			checkInt("column unchanged for " + entry.getKey().getName(), entry.getKey().getColInJacobiMatrix(), entry.getValue().intValue());
	}

	private static boolean hasLiveIntercept(NetworkAdjustment network) {
		for (UnknownParameter parameter : network.getUnknownParameters()) {
			if (parameter instanceof BestFitLineIntercept)
				return true;
		}
		return false;
	}

	private static boolean containsPoint(Iterable<Point> points, Point expected) {
		for (Point point : points) {
			if (point == expected)
				return true;
		}
		return false;
	}

	private static Matrix jacobian(NetworkAdjustment network) throws Exception {
		Method method = NetworkAdjustment.class.getDeclaredMethod("getJacobiMatrix");
		method.setAccessible(true);
		return (Matrix)method.invoke(network);
	}

	private static void checkStableStart(Observation observation, Matrix a, Point2D stablePoint) {
		int row = observation.getRowInJacobiMatrix();
		int col = stablePoint.getColInJacobiMatrix();
		checkEntry(label(observation) + " stable start X", a, row, col, observation.diffXs());
		checkEntry(label(observation) + " stable start Y", a, row, col + 1, observation.diffYs());
	}

	private static void checkStableEnd(Observation observation, Matrix a, Point2D stablePoint) {
		int row = observation.getRowInJacobiMatrix();
		int col = stablePoint.getColInJacobiMatrix();
		checkEntry(label(observation) + " stable end X", a, row, col, observation.diffXe());
		checkEntry(label(observation) + " stable end Y", a, row, col + 1, observation.diffYe());
	}

	private static void checkDynamicStart(Observation observation, Matrix a, DynamicPoint2D dynamicPoint, BestFitLineIntercept intercept) {
		checkDynamicStartE(observation, a, dynamicPoint);
		checkEntry(label(observation) + " dynamic start bHat", a, observation.getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(), observation.diffXs());
	}

	private static void checkDynamicEnd(Observation observation, Matrix a, DynamicPoint2D dynamicPoint, BestFitLineIntercept intercept) {
		checkDynamicEndE(observation, a, dynamicPoint);
		checkEntry(label(observation) + " dynamic end bHat", a, observation.getRowInJacobiMatrix(), intercept.getColInJacobiMatrix(), observation.diffXe());
	}

	private static void checkDynamicStartE(Observation observation, Matrix a, DynamicPoint2D dynamicPoint) {
		checkEntry(label(observation) + " dynamic start E", a, observation.getRowInJacobiMatrix(), dynamicPoint.getColInJacobiMatrix(), dynamicStartE(observation));
	}

	private static void checkDynamicEndE(Observation observation, Matrix a, DynamicPoint2D dynamicPoint) {
		checkEntry(label(observation) + " dynamic end E", a, observation.getRowInJacobiMatrix(), dynamicPoint.getColInJacobiMatrix(), dynamicEndE(observation));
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

	private static void expectInvalid(String value) {
		try {
			ChiosDynamicPointId.parse(value);
			checkTrue("invalid id rejected: " + value, false);
		}
		catch (IllegalArgumentException e) {
			checkTrue("invalid id rejected: " + value, true);
		}
	}

	private static void checkTrue(String what, boolean ok) {
		if (!ok)
			failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkFalse(String what, boolean value) {
		checkTrue(what, !value);
	}

	private static void checkEquals(String what, String got, String expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-42s got=%s expected=%s%n", ok ? "PASS" : "FAIL", what, got, expected);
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

	private static boolean close(double a, double b) {
		return Math.abs(a - b) <= ATOL + RTOL * Math.max(Math.abs(a), Math.abs(b));
	}

	private static final class Fixture {
		private NetworkAdjustment network;
		private Point2D stableA;
		private Point2D stableB;
		private Point2D dynamic589;
		private Point2D dynamic612;
	}
}
