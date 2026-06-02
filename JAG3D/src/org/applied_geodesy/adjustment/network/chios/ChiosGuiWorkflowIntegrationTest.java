/***********************************************************************
 * CHIOS Stage 10D: GUI workflow integration gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosGuiWorkflowIntegrationTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC = 266200.000;
	private static final double NC = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testPreviewAndExplicitWriteBack();
		testInvalidSyntaxProducesNoMutation();
		testMissingAlignmentProducesNoMutation();
		testWrongAlignmentNameProducesNoMutation();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS GUI WORKFLOW INTEGRATION GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testPreviewAndExplicitWriteBack() throws Exception {
		System.out.println("=== GUI workflow preview and explicit writeback ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.preview(raw.network, false, alignment());

		System.out.println("\n--- Preview result displayed in GUI result model ---");
		checkEquals("preview state", preview.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("preview result converged", preview.getAdjustmentResult().isConverged());
		ChiosGuiResultTableModel model = controller.getResultModel();
		checkEquals("model state", model.getState(), ChiosGuiResultTableModel.State.READY);
		checkInt("model row count", model.getRows().size(), 3);
		checkEquals("model convention label", model.getConventionLabel(), ChiosGuiResultTableModel.CONVENTION_LABEL);
		checkEquals("first displayed point", model.getRows().get(0).getPointId(), raw.dyn589.getName());

		System.out.println("\n--- Preview-only run leaves raw network unchanged ---");
		checkSnapshot("preview-only", raw, before);

		System.out.println("\n--- Explicit GUI writeback updates dynamic raw points only ---");
		controller.writeBackPendingResult();
		checkTrue("pending preview consumed after writeback",
				!controller.hasPendingWriteBack());
		checkEquals("model state after writeback",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.COMMITTED);
		checkStableUnchanged(raw, before);
		checkOrdinaryObservationsUnchanged(raw, before);
		checkInt("writeback observation count",
				raw.network.getNumberOfObservations(), before.observationCount);
		checkInt("writeback unknown count",
				raw.network.getNumberOfUnknownParameters(), before.unknownCount);

		ChiosAdjustmentResult result = preview.getAdjustmentResult();
		checkDynamicWriteBack(raw.dyn589, before, findPointResult(result, raw.dyn589.getName()));
		checkDynamicWriteBack(raw.dyn600, before, findPointResult(result, raw.dyn600.getName()));
		checkDynamicWriteBack(raw.dyn612, before, findPointResult(result, raw.dyn612.getName()));

		System.out.println("\n--- VPW300 E/N swap remains detectable after GUI-triggered writeback ---");
		checkConvention(raw.dyn589);
		checkConvention(raw.dyn600);
		checkConvention(raw.dyn612);
	}

	private static void testInvalidSyntaxProducesNoMutation() {
		System.out.println("\n=== Invalid syntax produces no GUI mutation ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,Q,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		assertPreviewFailureNoMutation("invalid syntax", raw,
				Collections.singletonList(alignment()));
	}

	private static void testMissingAlignmentProducesNoMutation() {
		System.out.println("\n=== Missing alignment produces no GUI mutation ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		assertPreviewFailureNoMutation("missing alignment", raw,
				Collections.<ChiosStraightProjectSpec.AlignmentParameters>emptyList());
	}

	private static void testWrongAlignmentNameProducesNoMutation() {
		System.out.println("\n=== Wrong alignment name produces no GUI mutation ===");
		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		ChiosStraightProjectSpec.AlignmentParameters wrongAlignment =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW301",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		assertPreviewFailureNoMutation("wrong alignment name", raw,
				Collections.singletonList(wrongAlignment));
	}

	private static void assertPreviewFailureNoMutation(
			String label,
			RawNetwork raw,
			Collection<ChiosStraightProjectSpec.AlignmentParameters> alignments) {
		Snapshot before = Snapshot.capture(raw);
		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		boolean threw = false;
		try {
			controller.preview(raw.network, alignments, false);
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("exception thrown: " + label, threw);
		checkSnapshot(label, raw, before);
		checkEquals(label + " model state",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.ERROR);
	}

	private static void checkDynamicWriteBack(Point2D rawPoint, Snapshot before, ChiosPointResult pointResult) {
		double[] values = before.pointCoordinates.get(rawPoint);
		checkTrue(rawPoint.getName() + " X changed by explicit writeback",
				Math.abs(rawPoint.getX() - values[0]) > ATOL);
		checkClose(rawPoint.getName() + " adjusted Easting in JAG3D Y",
				rawPoint.getY(), pointResult.getAdjustedEasting(), ATOL);
		checkClose(rawPoint.getName() + " derived Northing in JAG3D X",
				rawPoint.getX(), pointResult.getDerivedNorthing(), ATOL);
		checkClose(rawPoint.getName() + " persisted Easting in Y0",
				rawPoint.getY0(), pointResult.getAdjustedEasting(), ATOL);
		checkClose(rawPoint.getName() + " persisted Northing in X0",
				rawPoint.getX0(), pointResult.getDerivedNorthing(), ATOL);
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
				ChiosStraightProjectFactory.northing(E589) + 0.25, E589);
		raw.dyn600 = new Point2D(dynamic600Name,
				ChiosStraightProjectFactory.northing(E600) - 0.40, E600);
		raw.dyn612 = new Point2D(dynamic612Name,
				ChiosStraightProjectFactory.northing(E612) + 0.15, E612);

		raw.stableToStableDirection =
				new Direction(1, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		raw.stableToStableDistance =
				new HorizontalDistance(2, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		raw.ordinaryDirection =
				new Direction(3, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
		raw.ordinaryDistance =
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
		return ChiosGuiWorkflowController.defaultVPW300Alignment();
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
		checkObservationUnchanged("ordinary direction", raw.ordinaryDirection, before);
		checkObservationUnchanged("ordinary distance", raw.ordinaryDistance, before);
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
		private Direction ordinaryDirection;
		private HorizontalDistance ordinaryDistance;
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
			addObservation(raw.ordinaryDirection);
			addObservation(raw.ordinaryDistance);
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
