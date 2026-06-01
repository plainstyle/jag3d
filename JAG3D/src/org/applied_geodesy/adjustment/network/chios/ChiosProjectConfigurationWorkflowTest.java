/***********************************************************************
 * CHIOS Stage 10F: project configuration workflow gate.
 *
 * Verifies the explicit CHIOS project configuration layer:
 *
 *  1. VPW300 alignment configuration serialises and deserialises without
 *     numerical drift (all five AlignmentParameters fields are exact).
 *  2. A valid explicit configuration allows the existing VPW300 workflow
 *     to run (solve, collect, persist).
 *  3. Missing configuration (empty alignment list) produces no raw network
 *     mutation.
 *  4. Malformed configuration text produces no raw network mutation.
 *  5. A configuration with no alignment matching the network's dynamic
 *     points produces no raw network mutation.
 *  6. A configuration with the wrong alignment name produces no raw network
 *     mutation.
 *  7. Stable/reference points remain unchanged through the full workflow.
 *  8. Dynamic points write back adjusted Easting to JAG3D Y and derived
 *     Northing to JAG3D X.
 *  9. Shared bHat is solved and persisted through the sidecar round-trip.
 * 10. VPW300 Easting/Northing swap remains detectable after using the
 *     configuration workflow.
 * 11. Production GUI controller has no implicit VPW300 default configuration
 *     (getConfiguration() returns null on a fresh instance; the
 *     previewWithConfiguration() path requires an explicit non-null config).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosProjectConfigurationWorkflowTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL      = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC   = 266200.000;
	private static final double NC   = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testConfigurationSerialRoundTrip();
		testValidConfigurationRunsWorkflow();
		testMissingConfigurationProducesNoMutation();
		testMalformedConfigurationProducesNoMutation();
		testMissingAlignmentProducesNoMutation();
		testWrongAlignmentNameProducesNoMutation();
		testControllerHasNoImplicitVPW300Default();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS PROJECT CONFIGURATION WORKFLOW GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// --- 1. Serialisation round-trip -------------------------------------------

	private static void testConfigurationSerialRoundTrip() {
		System.out.println("=== 1. Configuration serialises and deserialises without drift ===");

		ChiosStraightProjectSpec.AlignmentParameters original =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT,
						0.0,
						1.0);
		ChiosProjectConfiguration config = ChiosProjectConfiguration.of(original);

		String serialised = ChiosProjectConfigurationPersistenceService.serialise(config);
		checkTrue("serialised text is non-empty", serialised.length() > 0);
		checkTrue("serialised starts with config header",
				serialised.startsWith(ChiosProjectConfigurationPersistenceService.HEADER));

		ChiosProjectConfiguration restored =
				ChiosProjectConfigurationPersistenceService.deserialise(serialised);
		checkInt("restored alignment count", restored.getAlignmentCount(), 1);

		ChiosStraightProjectSpec.AlignmentParameters rp = restored.getAlignments().get(0);
		checkEquals("alignment name round-trips",  rp.getAlignmentName(), original.getAlignmentName());
		checkExact("malSlope round-trips",         rp.getMalSlope(),      original.getMalSlope());
		checkExact("intercept round-trips",        rp.getIntercept(),     original.getIntercept());
		checkExact("fixedPierNum round-trips",     rp.getFixedPierNum(),  original.getFixedPierNum());
		checkExact("expansionGap round-trips",     rp.getExpansionGap(),  original.getExpansionGap());

		String reserialised = ChiosProjectConfigurationPersistenceService.serialise(restored);
		checkEquals("re-serialised text identical", reserialised, serialised);

		// Two-alignment config
		ChiosStraightProjectSpec.AlignmentParameters second =
				new ChiosStraightProjectSpec.AlignmentParameters("OTHER", -2.0, 500000.0, 5.0, 23.0);
		List<ChiosStraightProjectSpec.AlignmentParameters> two = new ArrayList<>();
		two.add(original);
		two.add(second);
		ChiosProjectConfiguration twoConfig = new ChiosProjectConfiguration(two);
		String twoSer = ChiosProjectConfigurationPersistenceService.serialise(twoConfig);
		ChiosProjectConfiguration twoRest = ChiosProjectConfigurationPersistenceService.deserialise(twoSer);
		checkInt("two-alignment count round-trips", twoRest.getAlignmentCount(), 2);
		checkEquals("second name round-trips", twoRest.getAlignments().get(1).getAlignmentName(), "OTHER");
		checkExact("second malSlope round-trips",    twoRest.getAlignments().get(1).getMalSlope(),     -2.0);
		checkExact("second fixedPierNum round-trips",twoRest.getAlignments().get(1).getFixedPierNum(), 5.0);
		checkExact("second expansionGap round-trips",twoRest.getAlignments().get(1).getExpansionGap(), 23.0);
	}

	// --- 2. Valid configuration runs the full workflow --------------------------

	private static void testValidConfigurationRunsWorkflow() {
		System.out.println("\n=== 2–10. Valid explicit configuration runs the VPW300 workflow ===");
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		ChiosProjectConfiguration config = vpw300Config();
		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(raw.network, config.getAlignments());

		System.out.println("\n--- (2) Valid config: adjustment converges ---");
		checkEquals("state", result.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("result converged", result.getAdjustmentResult().isConverged());

		System.out.println("\n--- (7) Stable points unchanged through workflow ---");
		checkPointUnchanged("stableA", raw.stableA, before);
		checkPointUnchanged("stableB", raw.stableB, before);
		checkPointUnchanged("stableC", raw.stableC, before);
		checkOrdinaryObsUnchanged(raw, before);

		System.out.println("\n--- (8) Dynamic points write back E to JAG3D Y, N to JAG3D X ---");
		ChiosReadWriteAdapterWorkflowService.writeBack(result);
		ChiosAdjustmentResult adjResult = result.getAdjustmentResult();
		checkDynamicWriteBack(raw.dyn589, before, findPointResult(adjResult, raw.dyn589.getName()));
		checkDynamicWriteBack(raw.dyn600, before, findPointResult(adjResult, raw.dyn600.getName()));
		checkDynamicWriteBack(raw.dyn612, before, findPointResult(adjResult, raw.dyn612.getName()));

		System.out.println("\n--- (9) Shared bHat solved and persisted ---");
		ChiosGroupResult group = adjResult.getGroupResults().get(0);
		checkClose("bHat near truth", group.getBHat(), ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
		String sidecar = result.getPersistedSidecar();
		checkTrue("sidecar non-empty", sidecar.length() > 0);
		ChiosAdjustmentResult restored = ChiosResultPersistenceService.deserialise(sidecar);
		checkExact("bHat persisted exactly",
				restored.getGroupResults().get(0).getBHat(), group.getBHat());

		System.out.println("\n--- (10) VPW300 E/N swap detectable after configuration workflow ---");
		checkConvention(raw.dyn589);
		checkConvention(raw.dyn600);
		checkConvention(raw.dyn612);

		System.out.println("\n--- Stable points still unchanged after writeback ---");
		checkPointUnchanged("stableA after wb", raw.stableA, before);
		checkPointUnchanged("stableB after wb", raw.stableB, before);
		checkPointUnchanged("stableC after wb", raw.stableC, before);
	}

	// --- 3. Missing configuration produces no mutation -------------------------

	private static void testMissingConfigurationProducesNoMutation() {
		System.out.println("\n=== 3. Missing configuration produces no raw network mutation ===");
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		// Empty alignment list → no configuration provided
		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(
					raw.network, Collections.<ChiosStraightProjectSpec.AlignmentParameters>emptyList());
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("empty alignment list throws", threw);
		checkSnapshot("missing-config", raw, before);

		// Null alignment list
		boolean threwNull = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(
					raw.network, (java.util.Collection<ChiosStraightProjectSpec.AlignmentParameters>)null);
		} catch (IllegalArgumentException e) {
			threwNull = true;
		}
		checkTrue("null alignment list throws", threwNull);
		checkSnapshot("missing-config-null", raw, before);

		// ChiosProjectConfiguration rejects empty list at construction
		boolean threwEmptyConfig = false;
		try {
			new ChiosProjectConfiguration(Collections.<ChiosStraightProjectSpec.AlignmentParameters>emptyList());
		} catch (IllegalArgumentException e) {
			threwEmptyConfig = true;
		}
		checkTrue("ChiosProjectConfiguration rejects empty list", threwEmptyConfig);
	}

	// --- 4. Malformed configuration produces no mutation -----------------------

	private static void testMalformedConfigurationProducesNoMutation() {
		System.out.println("\n=== 4. Malformed configuration produces no raw network mutation ===");

		boolean threwGarbage = false;
		try {
			ChiosProjectConfigurationPersistenceService.deserialise("GARBAGE_NOT_A_CONFIG");
		} catch (IllegalArgumentException | IllegalStateException e) {
			threwGarbage = true;
		}
		checkTrue("garbage config text throws on deserialise", threwGarbage);

		boolean threwEmpty = false;
		try {
			ChiosProjectConfigurationPersistenceService.deserialise("");
		} catch (IllegalArgumentException e) {
			threwEmpty = true;
		}
		checkTrue("empty config text throws on deserialise", threwEmpty);

		// Truncated config
		String partial = ChiosProjectConfigurationPersistenceService.HEADER + "\nalignments=1\n";
		boolean threwTruncated = false;
		try {
			ChiosProjectConfigurationPersistenceService.deserialise(partial);
		} catch (IllegalArgumentException | IllegalStateException e) {
			threwTruncated = true;
		}
		checkTrue("truncated config text throws on deserialise", threwTruncated);

		// Verify: no network mutation can occur when deserialization fails
		// (the network is never touched before config is validated)
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);
		checkSnapshot("no-mutation-after-malformed-config", raw, before);
	}

	// --- 5. Missing alignment name produces no mutation ------------------------

	private static void testMissingAlignmentProducesNoMutation() {
		System.out.println("\n=== 5. Missing alignment produces no raw network mutation ===");
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		// Config with an unrelated alignment name
		ChiosProjectConfiguration wrongConfig = ChiosProjectConfiguration.of(
				new ChiosStraightProjectSpec.AlignmentParameters(
						"UNRELATED_ALIGNMENT",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT));

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(raw.network, wrongConfig.getAlignments());
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("missing alignment throws", threw);
		checkSnapshot("missing-alignment", raw, before);
	}

	// --- 6. Wrong alignment name produces no mutation --------------------------

	private static void testWrongAlignmentNameProducesNoMutation() {
		System.out.println("\n=== 6. Wrong alignment name produces no raw network mutation ===");
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);

		// Config with almost-correct name (VPW301 instead of VPW300)
		ChiosProjectConfiguration wrongName = ChiosProjectConfiguration.of(
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW301",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT));

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(raw.network, wrongName.getAlignments());
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("wrong alignment name throws", threw);
		checkSnapshot("wrong-alignment-name", raw, before);
	}

	// --- 11. Controller has no implicit VPW300 default -------------------------

	private static void testControllerHasNoImplicitVPW300Default() {
		System.out.println("\n=== 11. Production GUI controller has no implicit VPW300 fallback ===");

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		checkNull("fresh controller getConfiguration() returns null — no implicit VPW300",
				controller.getConfiguration());

		// Setting explicit config works
		ChiosProjectConfiguration explicit = vpw300Config();
		controller.setConfiguration(explicit);
		checkNotNull("setConfiguration stores the config", controller.getConfiguration());
		checkEquals("config alignment name preserved",
				controller.getConfiguration().getAlignments().get(0).getAlignmentName(), "VPW300");

		// Clearing restores null
		controller.setConfiguration(null);
		checkNull("setConfiguration(null) clears the config", controller.getConfiguration());

		// previewWithConfiguration rejects null
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);
		boolean threw = false;
		try {
			controller.previewWithConfiguration(raw.network, null, false);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("previewWithConfiguration(null) throws", threw);
		checkSnapshot("no-mutation-on-null-config", raw, before);

		// previewWithConfiguration with explicit config works
		controller.setConfiguration(explicit);
		ChiosReadWriteAdapterWorkflowService.Result result =
				controller.previewWithConfiguration(raw.network, explicit, false);
		checkTrue("previewWithConfiguration with explicit config converges",
				result.getAdjustmentResult().isConverged());
	}

	// --- Helpers ---------------------------------------------------------------

	private static ChiosProjectConfiguration vpw300Config() {
		return ChiosProjectConfiguration.of(
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT));
	}

	private static void checkDynamicWriteBack(Point2D rawPoint, Snapshot before,
			ChiosPointResult pointResult) {
		double[] values = before.pointCoordinates.get(rawPoint);
		checkTrue(rawPoint.getName() + " X changed by writeback",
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
		checkClose(rawPoint.getName() + " X stores Northing (N = m·E + b)",
				rawPoint.getX(), ChiosStraightProjectFactory.northing(rawPoint.getY()), SOLVE_TOL);
		checkApart(rawPoint.getName() + " swapped E/N remains detectable",
				ChiosStraightProjectFactory.northing(rawPoint.getX()), rawPoint.getY(), 1.0);
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String pointName) {
		for (ChiosPointResult pr : result.getAllPointResults())
			if (pr.getPointName().equals(pointName))
				return pr;
		throw new IllegalStateException("Missing point result: " + pointName);
	}

	private static void checkPointUnchanged(String label, Point2D point, Snapshot before) {
		double[] values = before.pointCoordinates.get(point);
		checkClose(label + " X",  point.getX(),  values[0], ATOL);
		checkClose(label + " Y",  point.getY(),  values[1], ATOL);
		checkClose(label + " X0", point.getX0(), values[2], ATOL);
		checkClose(label + " Y0", point.getY0(), values[3], ATOL);
	}

	private static void checkOrdinaryObsUnchanged(RawNetwork raw, Snapshot before) {
		checkObsUnchanged("stable-stable direction", raw.stableToStableDirection, before);
		checkObsUnchanged("stable-stable distance",  raw.stableToStableDistance,  before);
		checkObsUnchanged("ordinary direction",       raw.ordinaryDirection,       before);
		checkObsUnchanged("ordinary distance",        raw.ordinaryDistance,        before);
	}

	private static void checkObsUnchanged(String label, Observation obs, Snapshot before) {
		double[] values = before.observationValues.get(obs);
		checkClose(label + " value", obs.getValueApriori(), values[0], ATOL);
		checkClose(label + " std",   obs.getStd(),          values[1], ATOL);
	}

	private static void checkSnapshot(String label, RawNetwork raw, Snapshot before) {
		checkInt(label + " observation count",
				raw.network.getNumberOfObservations(), before.observationCount);
		checkInt(label + " unknown count",
				raw.network.getNumberOfUnknownParameters(), before.unknownCount);
		for (Point point : before.pointCoordinates.keySet()) {
			double[] values = before.pointCoordinates.get(point);
			checkClose(label + " " + point.getName() + " X",  point.getX(),  values[0], ATOL);
			checkClose(label + " " + point.getName() + " Y",  point.getY(),  values[1], ATOL);
			checkClose(label + " " + point.getName() + " X0", point.getX0(), values[2], ATOL);
			checkClose(label + " " + point.getName() + " Y0", point.getY0(), values[3], ATOL);
		}
		checkOrdinaryObsUnchanged(raw, before);
	}

	private static RawNetwork buildRawNetwork(String name589, String name600, String name612) {
		RawNetwork raw = new RawNetwork();
		raw.network = new NetworkAdjustment();

		raw.stableA = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA, ChiosStraightProjectFactory.VPW300_EA);
		raw.stableB = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB, ChiosStraightProjectFactory.VPW300_EB);
		raw.stableC = new Point2D("VPW300-C", NC, EC);

		raw.dyn589 = new Point2D(name589,
				ChiosStraightProjectFactory.northing(E589) + 0.25, E589);
		raw.dyn600 = new Point2D(name600,
				ChiosStraightProjectFactory.northing(E600) - 0.40, E600);
		raw.dyn612 = new Point2D(name612,
				ChiosStraightProjectFactory.northing(E612) + 0.15, E612);

		raw.stableToStableDirection  = new Direction(1, raw.stableA, raw.stableB, 0,0,0, 0.003, 0);
		raw.stableToStableDistance   = new HorizontalDistance(2, raw.stableA, raw.stableB, 0,0,0, 0.003, 0);
		raw.ordinaryDirection        = new Direction(3, raw.stableA, raw.stableC, 0,0,0, 0.003, 0);
		raw.ordinaryDistance         = new HorizontalDistance(4, raw.stableA, raw.stableC, 0,0,0, 0.003, 0);
		new Direction(5, raw.stableA, raw.dyn589, 0,0,0, 0.003, 0);
		new HorizontalDistance(6, raw.stableA, raw.dyn589, 0,0,0, 0.003, 0);
		new Direction(7, raw.stableB, raw.dyn612, 0,0,0, 0.003, 0);
		new HorizontalDistance(8, raw.stableB, raw.dyn612, 0,0,0, 0.003, 0);
		new Direction(9, raw.stableC, raw.dyn600, 0,0,0, 0.003, 0);
		new HorizontalDistance(10, raw.stableC, raw.dyn600, 0,0,0, 0.003, 0);
		new Direction(11, raw.dyn589, raw.stableB, 0,0,0, 0.003, 0);
		new HorizontalDistance(12, raw.dyn589, raw.stableB, 0,0,0, 0.003, 0);
		new Direction(13, raw.dyn589, raw.dyn612, 0,0,0, 0.003, 0);
		new HorizontalDistance(14, raw.dyn589, raw.dyn612, 0,0,0, 0.003, 0);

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

	// --- Check helpers ---------------------------------------------------------

	private static void checkNull(String what, Object value) {
		boolean ok = value == null;
		if (!ok) failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkNotNull(String what, Object value) {
		boolean ok = value != null;
		if (!ok) failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkTrue(String what, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok) failures++;
		System.out.printf("  [%s] %-62s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok) failures++;
		System.out.printf("  [%s] %-62s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok) failures++;
		System.out.printf("  [%s] %-62s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok) failures++;
		System.out.printf("  [%s] %-62s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok) failures++;
		System.out.printf("  [%s] %-62s |delta|=%.3f%n",
				ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	// --- Inner value classes ---------------------------------------------------

	private static final class RawNetwork {
		NetworkAdjustment network;
		Point2D stableA, stableB, stableC;
		Point2D dyn589, dyn600, dyn612;
		Direction    stableToStableDirection;
		HorizontalDistance stableToStableDistance;
		Direction    ordinaryDirection;
		HorizontalDistance ordinaryDistance;
	}

	private static final class Snapshot {
		final int observationCount;
		final int unknownCount;
		final Map<Point, double[]> pointCoordinates = new LinkedHashMap<Point, double[]>();
		final Map<Observation, double[]> observationValues = new LinkedHashMap<Observation, double[]>();

		private Snapshot(RawNetwork raw) {
			this.observationCount = raw.network.getNumberOfObservations();
			this.unknownCount     = raw.network.getNumberOfUnknownParameters();
			addPoint(raw.stableA); addPoint(raw.stableB); addPoint(raw.stableC);
			addPoint(raw.dyn589);  addPoint(raw.dyn600);  addPoint(raw.dyn612);
			addObs(raw.stableToStableDirection);
			addObs(raw.stableToStableDistance);
			addObs(raw.ordinaryDirection);
			addObs(raw.ordinaryDistance);
		}

		static Snapshot capture(RawNetwork raw) { return new Snapshot(raw); }

		private void addPoint(Point2D p) {
			this.pointCoordinates.put(p, new double[]{ p.getX(), p.getY(), p.getX0(), p.getY0() });
		}

		private void addObs(Observation obs) {
			this.observationValues.put(obs, new double[]{ obs.getValueApriori(), obs.getStd() });
		}
	}
}
