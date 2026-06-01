/***********************************************************************
 * CHIOS Stage 9: end-to-end VPW300 adapter workflow gate.
 *
 * Builds a realistic JAG3D-style raw network — plain Point2D objects,
 * three stable reference points, three VPW300 dynamic points, 14
 * terrestrial observations — then runs the full CHIOS pipeline:
 *
 *   ChiosReadOnlyNetworkAdapter → ChiosStraightProjectFactory →
 *   NetworkAdjustment.estimateModel() → ChiosResultWriteBackService →
 *   ChiosResultPersistenceService.serialise/deserialise
 *
 * Verifications:
 *   - raw JAG3D network is never mutated by any CHIOS stage
 *   - stable points become reference points (col < 0) in CHIOS project
 *   - dynamic points carry POINT2D_DYNAMIC type, one unknown col each
 *   - BestFitLineIntercept is exactly one live unknown
 *   - adjustment converges to truth from truth initial values
 *   - persistence round-trip produces bitwise-identical doubles
 *   - VPW300 E/N convention is protected end-to-end
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameter;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosEndToEndVPW300WorkflowTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	// Stable point C: off-line, not collinear with A and B
	private static final double EC = 266200.000;
	private static final double NC = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		RawNetwork raw = buildRawNetwork();

		// Capture original JAG3D coordinates BEFORE any CHIOS processing
		double[] origStableA = xy(raw.stableA);
		double[] origStableB = xy(raw.stableB);
		double[] origStableC = xy(raw.stableC);
		double[] origDyn589  = xy(raw.dyn589);
		double[] origDyn600  = xy(raw.dyn600);
		double[] origDyn612  = xy(raw.dyn612);
		int rawObsCount = raw.network.getNumberOfObservations();
		int rawUnkCount = raw.network.getNumberOfUnknownParameters();

		System.out.println("=== Step 1: ChiosReadOnlyNetworkAdapter ===");
		ChiosStraightProjectSpec.AlignmentParameters alignment =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		ChiosStraightProjectSpec spec = ChiosReadOnlyNetworkAdapter.inspect(raw.network, alignment);

		checkInt("stable points classified", spec.getStablePoints().size(), 3);
		checkInt("dynamic points classified", spec.getDynamicPoints().size(), 3);
		checkInt("dynamic groups classified", spec.getDynamicGroups().size(), 1);
		checkInt("observations captured", spec.getObservations().size(), 14);
		checkEquals("group alignment name", spec.getDynamicGroups().get(0).getKey().getAlignmentName(), "VPW300");

		System.out.println("\n=== Step 2: Adapter did not mutate raw network ===");
		checkInt("raw obs count unchanged", raw.network.getNumberOfObservations(), rawObsCount);
		checkInt("raw unk count unchanged", raw.network.getNumberOfUnknownParameters(), rawUnkCount);
		checkXYUnchanged("stableA", raw.stableA, origStableA);
		checkXYUnchanged("stableB", raw.stableB, origStableB);
		checkXYUnchanged("stableC", raw.stableC, origStableC);
		checkXYUnchanged("dyn589 raw", raw.dyn589, origDyn589);
		checkXYUnchanged("dyn600 raw", raw.dyn600, origDyn600);
		checkXYUnchanged("dyn612 raw", raw.dyn612, origDyn612);

		System.out.println("\n=== Step 3: ChiosStraightProjectFactory ===");
		ChiosStraightProjectFactory.Project project = ChiosStraightProjectFactory.createProject(spec);
		NetworkAdjustment chiosNetwork = project.getNetworkAdjustment();
		chiosNetwork.setMaximalNumberOfIterations(20);

		System.out.println("\n=== Step 4: Structural invariants of CHIOS project ===");
		checkInt("stable point count", project.getStablePoints().size(), 3);
		checkInt("dynamic point count", project.getDynamicPoints().size(), 3);
		checkInt("intercept count", project.getIntercepts().size(), 1);
		// 3 dynamic × 1 col each + 1 intercept = 4 unknowns
		checkInt("CHIOS unknown column count", chiosNetwork.getNumberOfUnknownParameters(), 4);

		for (Point2D sp : project.getStablePoints())
			checkTrue("stable " + sp.getName() + " is reference (col<0)",
					sp.getColInJacobiMatrix() < 0);

		int prevCol = -1;
		for (DynamicPoint2D dp : project.getDynamicPoints()) {
			checkEquals("dynamic " + dp.getName() + " type is POINT2D_DYNAMIC",
					dp.getParameterType(), ParameterType.POINT2D_DYNAMIC);
			if (prevCol >= 0)
				checkInt("dynamic col gap = 1 for " + dp.getName(),
						dp.getColInJacobiMatrix() - prevCol, 1);
			prevCol = dp.getColInJacobiMatrix();
		}

		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		checkInt("exactly one live BestFitLineIntercept", countLiveIntercepts(chiosNetwork), 1);
		checkTrue("all three dynamic points share the intercept",
				project.getDynamicPoints().get(0).getIntercept() == intercept &&
				project.getDynamicPoints().get(1).getIntercept() == intercept &&
				project.getDynamicPoints().get(2).getIntercept() == intercept);

		System.out.println("\n=== Step 5: estimateModel() convergence ===");
		EstimationStateType state = chiosNetwork.estimateModel();
		checkEquals("estimateModel state", state, EstimationStateType.ERROR_FREE_ESTIMATION);

		DynamicPoint2D chiosDyn589 = findDynamic(project, "VPW300(4,N,589)");
		DynamicPoint2D chiosDyn600 = findDynamic(project, "VPW300(4,N,600)");
		DynamicPoint2D chiosDyn612 = findDynamic(project, "VPW300(4,N,612)");

		checkClose("dyn589 Easting converged", chiosDyn589.getEasting(), E589, SOLVE_TOL);
		checkClose("dyn600 Easting converged", chiosDyn600.getEasting(), E600, SOLVE_TOL);
		checkClose("dyn612 Easting converged", chiosDyn612.getEasting(), E612, SOLVE_TOL);
		checkClose("shared bHat converged",
				intercept.getValue(), ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);

		System.out.println("\n=== Step 6: Derived Northing consistency ===");
		checkClose("dyn589 N = m·E+bHat", chiosDyn589.getX(),
				intercept.getMalSlope() * chiosDyn589.getEasting() + intercept.getValue(), ATOL);
		checkClose("dyn600 N = m·E+bHat", chiosDyn600.getX(),
				intercept.getMalSlope() * chiosDyn600.getEasting() + intercept.getValue(), ATOL);
		checkClose("dyn612 N = m·E+bHat", chiosDyn612.getX(),
				intercept.getMalSlope() * chiosDyn612.getEasting() + intercept.getValue(), ATOL);

		System.out.println("\n=== Step 7: Stable points remain reference after solve ===");
		for (Point2D sp : project.getStablePoints())
			checkTrue("stable " + sp.getName() + " still reference (col<0) after solve",
					sp.getColInJacobiMatrix() < 0);

		System.out.println("\n=== Step 8: ChiosResultWriteBackService ===");
		ChiosAdjustmentResult result = ChiosResultWriteBackService.collect(project, state);
		checkTrue("result is converged", result.isConverged());
		checkInt("result group count", result.getGroupResults().size(), 1);
		checkInt("result point count", result.getAllPointResults().size(), 3);

		System.out.println("\n=== Step 9: ChiosResultPersistenceService round-trip ===");
		String serialised = ChiosResultPersistenceService.serialise(result);
		checkTrue("serialised text is non-empty", serialised.length() > 0);
		checkTrue("serialised starts with header",
				serialised.startsWith(ChiosResultPersistenceService.HEADER));

		ChiosAdjustmentResult restored = ChiosResultPersistenceService.deserialise(serialised);
		checkEquals("converged round-trips", restored.isConverged(), result.isConverged());
		checkExact("maxAbsDx round-trips", restored.getMaxAbsDx(), result.getMaxAbsDx());
		checkInt("group count round-trips",
				restored.getGroupResults().size(), result.getGroupResults().size());

		ChiosGroupResult origGroup = result.getGroupResults().get(0);
		ChiosGroupResult restGroup = restored.getGroupResults().get(0);
		checkEquals("groupName round-trips", restGroup.getGroupName(), origGroup.getGroupName());
		checkExact("bHat round-trips", restGroup.getBHat(), origGroup.getBHat());
		checkExact("sigmaBHat round-trips", restGroup.getSigmaBHat(), origGroup.getSigmaBHat());
		checkInt("obsCount round-trips",
				restGroup.getSourceObservationCount(), origGroup.getSourceObservationCount());

		for (int i = 0; i < origGroup.getPointResults().size(); i++) {
			ChiosPointResult op = origGroup.getPointResults().get(i);
			ChiosPointResult rp = restGroup.getPointResults().get(i);
			String tag = op.getPointName();
			checkEquals(tag + " name", rp.getPointName(), op.getPointName());
			checkExact(tag + " easting exact", rp.getAdjustedEasting(), op.getAdjustedEasting());
			checkExact(tag + " northing exact", rp.getDerivedNorthing(), op.getDerivedNorthing());
			checkExact(tag + " sigma exact", rp.getSigmaEasting(), op.getSigmaEasting());
		}

		String reserialised = ChiosResultPersistenceService.serialise(restored);
		checkEquals("re-serialised text identical", reserialised, serialised);

		System.out.println("\n=== Step 10: Original raw JAG3D coordinates unchanged after solve ===");
		checkXYUnchanged("stableA after solve", raw.stableA, origStableA);
		checkXYUnchanged("stableB after solve", raw.stableB, origStableB);
		checkXYUnchanged("stableC after solve", raw.stableC, origStableC);
		checkXYUnchanged("dyn589 raw after solve", raw.dyn589, origDyn589);
		checkXYUnchanged("dyn600 raw after solve", raw.dyn600, origDyn600);
		checkXYUnchanged("dyn612 raw after solve", raw.dyn612, origDyn612);

		System.out.println("\n=== Step 11: VPW300 E/N convention protected end-to-end ===");
		for (ChiosPointResult pr : restored.getAllPointResults())
			checkApart(pr.getPointName() + " adjustedEasting != derivedNorthing",
					pr.getAdjustedEasting(), pr.getDerivedNorthing(), 100.0);
		checkClose("589 adjustedEasting near truth",
				findPointResult(restored, "VPW300(4,N,589)").getAdjustedEasting(), E589, SOLVE_TOL);
		checkClose("600 adjustedEasting near truth",
				findPointResult(restored, "VPW300(4,N,600)").getAdjustedEasting(), E600, SOLVE_TOL);
		checkClose("612 adjustedEasting near truth",
				findPointResult(restored, "VPW300(4,N,612)").getAdjustedEasting(), E612, SOLVE_TOL);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS END-TO-END VPW300 WORKFLOW OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	/**
	 * Builds a realistic JAG3D-style raw network:
	 *   3 stable reference points (VPW300-A, VPW300-B, VPW300-C)
	 *   3 VPW300 dynamic points (plain Point2D, not yet DynamicPoint2D)
	 *  14 Direction + HorizontalDistance observations from truth geometry
	 * All points added as addNewPoint(), as a JAG3D project would have them
	 * before any CHIOS stage runs.
	 */
	private static RawNetwork buildRawNetwork() {
		RawNetwork raw = new RawNetwork();
		raw.network = new NetworkAdjustment();

		raw.stableA = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA,
				ChiosStraightProjectFactory.VPW300_EA);
		raw.stableB = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB,
				ChiosStraightProjectFactory.VPW300_EB);
		// VPW300-C: off-line, not collinear with A+B, provides diversity
		raw.stableC = new Point2D("VPW300-C", NC, EC);

		double n589 = ChiosStraightProjectFactory.northing(E589);
		double n600 = ChiosStraightProjectFactory.northing(E600);
		double n612 = ChiosStraightProjectFactory.northing(E612);
		raw.dyn589 = new Point2D("VPW300(4,N,589)", n589, E589);
		raw.dyn600 = new Point2D("VPW300(4,N,600)", n600, E600);
		raw.dyn612 = new Point2D("VPW300(4,N,612)", n612, E612);

		// 14 observations covering all four required dynamic/stable patterns.
		// No groups or setValueApriori needed — the factory's copyObservation
		// recomputes observed values from the CHIOS geometry.
		new Direction(1,  raw.stableA, raw.stableB, 0,0,0, 0.003, 0); // stable→stable
		new HorizontalDistance(2,  raw.stableA, raw.stableB, 0,0,0, 0.003, 0);
		new Direction(3,  raw.stableA, raw.stableC, 0,0,0, 0.003, 0); // extra stable→stable
		new HorizontalDistance(4,  raw.stableA, raw.stableC, 0,0,0, 0.003, 0);
		new Direction(5,  raw.stableA, raw.dyn589, 0,0,0, 0.003, 0);  // stable→dynamic
		new HorizontalDistance(6,  raw.stableA, raw.dyn589, 0,0,0, 0.003, 0);
		new Direction(7,  raw.stableB, raw.dyn612, 0,0,0, 0.003, 0);  // extra stable→dynamic
		new HorizontalDistance(8,  raw.stableB, raw.dyn612, 0,0,0, 0.003, 0);
		new Direction(9,  raw.stableC, raw.dyn600, 0,0,0, 0.003, 0);  // stable-C→dynamic
		new HorizontalDistance(10, raw.stableC, raw.dyn600, 0,0,0, 0.003, 0);
		new Direction(11, raw.dyn589,  raw.stableB, 0,0,0, 0.003, 0); // dynamic→stable
		new HorizontalDistance(12, raw.dyn589,  raw.stableB, 0,0,0, 0.003, 0);
		new Direction(13, raw.dyn589,  raw.dyn612, 0,0,0, 0.003, 0);  // dynamic→dynamic
		new HorizontalDistance(14, raw.dyn589,  raw.dyn612, 0,0,0, 0.003, 0);

		// addNewPoint for all: simulates JAG3D loading (no reference/dynamic distinction yet)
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

	private static DynamicPoint2D findDynamic(ChiosStraightProjectFactory.Project project, String name) {
		for (DynamicPoint2D dp : project.getDynamicPoints())
			if (dp.getName().equals(name))
				return dp;
		throw new IllegalStateException("Dynamic point not found in CHIOS project: " + name);
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String name) {
		for (ChiosPointResult pr : result.getAllPointResults())
			if (pr.getPointName().equals(name))
				return pr;
		throw new IllegalStateException("Point result not found: " + name);
	}

	private static int countLiveIntercepts(NetworkAdjustment network) {
		int count = 0;
		for (UnknownParameter parameter : network.getUnknownParameters())
			if (parameter instanceof BestFitLineIntercept && parameter.getColInJacobiMatrix() >= 0)
				count++;
		return count;
	}

	private static double[] xy(Point2D p) {
		return new double[]{p.getX(), p.getY()};
	}

	private static void checkXYUnchanged(String what, Point2D p, double[] orig) {
		checkClose(what + " X unchanged", p.getX(), orig[0], ATOL);
		checkClose(what + " Y unchanged", p.getY(), orig[1], ATOL);
	}

	private static void checkTrue(String what, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok) failures++;
		System.out.printf("  [%s] %-56s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok) failures++;
		System.out.printf("  [%s] %-56s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok) failures++;
		System.out.printf("  [%s] %-56s got=% .12f expected=% .12f tol=% .1e%n",
				ok ? "PASS" : "FAIL", what, got, expected, tolerance);
	}

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok) failures++;
		System.out.printf("  [%s] %-56s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok) failures++;
		System.out.printf("  [%s] %-56s |delta|=%.3f%n",
				ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	private static final class RawNetwork {
		NetworkAdjustment network;
		Point2D stableA, stableB, stableC;
		Point2D dyn589, dyn600, dyn612;
	}
}
