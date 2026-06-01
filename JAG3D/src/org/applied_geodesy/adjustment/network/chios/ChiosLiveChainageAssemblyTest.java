/***********************************************************************
 * CHIOS Stage 10B: live chainage observation assembly gate.
 *
 * Proves that a ChiosChainageObservation participates correctly in
 * NetworkAdjustment.estimateModel() and that its Jacobian entries and
 * residuals are consistent with the isolated ChiosChainageObservationModel.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosLiveChainageAssemblyTest {

	private static final double E589 = ChiosStraightProjectFactory.VPW300_EA - 50.079;  // 266198.000
	private static final double E612 = ChiosStraightProjectFactory.VPW300_EA - 218.079; // ≈ 266030.000
	private static final double MAL  = ChiosStraightProjectFactory.VPW300_M_AL;
	private static final double BHAT = ChiosStraightProjectFactory.VPW300_B_HAT;

	private static final double ATOL = 1.0e-9;
	private static final double RTOL = 1.0e-9;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testChainageObservationParticipatesInAdjustment();
		testJacobianMatchesModel();
		testResidualMatchesModel();
		testDynamicPointRemainsOneColumn();
		testBhatRemainsLiveUnknown();
		testStablePointsNotMutated();
		testInvalidSyntaxRejectedBeforeMutation();
		testMissingAlignmentRejectedBeforeMutation();
		testWrongAlignmentNameRejectedBeforeMutation();
		testSwapDetectable();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS LIVE CHAINAGE ASSEMBLY GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ------------------------------------------------------------------
	// 1. Full adjustment smoke test via ChiosStraightProjectFactory
	// ------------------------------------------------------------------
	private static void testChainageObservationParticipatesInAdjustment() throws Exception {
		System.out.println("=== Chainage observation participates in estimateModel() ===");
		ChiosStraightProjectFactory.ProjectWithChainage pwc =
				ChiosStraightProjectFactory.createVPW300ProjectWithChainage();
		ChiosStraightProjectFactory.Project project = pwc.getProject();
		ChiosChainageObservation chainageObs = pwc.getChainageObservation();

		EstimationStateType state = project.getNetworkAdjustment().estimateModel();
		checkEquals("adjustment state", state, EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("chainage obs row assigned",
				chainageObs.getRowInJacobiMatrix() >= 0);
		checkClose("chainage initial residual near zero",
				chainageObs.getObservationalError(), 0.0, 1.0e-4);
	}

	// ------------------------------------------------------------------
	// 2. Jacobian partial-derivative match with ChiosChainageObservationModel
	// ------------------------------------------------------------------
	private static void testJacobianMatchesModel() {
		System.out.println("\n=== Jacobian matches ChiosChainageObservationModel ===");
		double[] result = buildChainageObservation();
		double dynamicConstantPerMillimeter = result[0];
		double observedDelta = result[1];
		int sideSign = +1;

		// Build a standalone observation (don't need a full network)
		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", MAL, BHAT);
		DynamicPoint2D refPoint = new DynamicPoint2D(
				"VPW300(4,N,589)-J", northing(E589), E589, intercept, 589.0, sideSign, 4, true);
		DynamicPoint2D tgtPoint = new DynamicPoint2D(
				"VPW300(4,N,612)-J", northing(E612), E612, intercept, 612.0, sideSign, 4, true);

		ChiosChainageObservation obs = new ChiosChainageObservation(
				1, refPoint, tgtPoint, observedDelta, dynamicConstantPerMillimeter, sideSign, 0.005);

		ChiosChainageObservationModel.Evaluation evaluation =
				ChiosChainageObservationModel.evaluate(
						MAL, BHAT, E589, E612,
						observedDelta, dynamicConstantPerMillimeter, sideSign);
		ChiosChainageObservationModel.Partials modelPartials = evaluation.getPartials();

		checkClose("diffYs  == model dE_ref",
				obs.diffYs(), modelPartials.getResidualWrtReferenceEasting());
		checkClose("diffYe  == model dE_target",
				obs.diffYe(), modelPartials.getResidualWrtTargetEasting());
		checkClose("diffXs  == model dbHat (=0)",
				obs.diffXs(), modelPartials.getResidualWrtBHat());
		checkClose("diffXe  == 0 (bHat cancels)",
				obs.diffXe(), 0.0);
		// diffYe must equal -diffYs for the default Observation implementation
		checkClose("diffYe  == -diffYs",
				obs.diffYe(), -obs.diffYs());
	}

	// ------------------------------------------------------------------
	// 3. Residual consistency with ChiosChainageObservationModel
	// ------------------------------------------------------------------
	private static void testResidualMatchesModel() {
		System.out.println("\n=== Residual matches ChiosChainageObservationModel ===");
		double[] result = buildChainageObservation();
		double dynamicConstantPerMillimeter = result[0];
		double observedDelta = result[1];
		int sideSign = +1;

		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", MAL, BHAT);
		DynamicPoint2D refPoint = new DynamicPoint2D(
				"VPW300(4,N,589)-R", northing(E589), E589, intercept, 589.0, sideSign, 4, true);
		DynamicPoint2D tgtPoint = new DynamicPoint2D(
				"VPW300(4,N,612)-R", northing(E612), E612, intercept, 612.0, sideSign, 4, true);

		// Observed == predicted → residual = 0
		ChiosChainageObservation obsExact = new ChiosChainageObservation(
				1, refPoint, tgtPoint, observedDelta, dynamicConstantPerMillimeter, sideSign, 0.005);
		checkClose("exact residual = 0",
				obsExact.getObservationalError(), 0.0, ATOL);

		// Perturb observed value → residual is predictable
		double perturbedDelta = observedDelta + 5.0;
		ChiosChainageObservation obsPerturbed = new ChiosChainageObservation(
				2, refPoint, tgtPoint, perturbedDelta, dynamicConstantPerMillimeter, sideSign, 0.005);
		ChiosChainageObservationModel.Evaluation modelPerturbed =
				ChiosChainageObservationModel.evaluate(
						MAL, BHAT, E589, E612,
						perturbedDelta, dynamicConstantPerMillimeter, sideSign);
		// Observation.getObservationalError() = observed - predicted = -model.getResidual()
		checkClose("perturbed residual matches model",
				obsPerturbed.getObservationalError(), -modelPerturbed.getResidual());

		// Model predicted value matches getValueAposteriori
		ChiosChainageObservationModel.Evaluation modelExact =
				ChiosChainageObservationModel.evaluate(
						MAL, BHAT, E589, E612,
						observedDelta, dynamicConstantPerMillimeter, sideSign);
		checkClose("getValueAposteriori == model predicted",
				obsExact.getValueAposteriori(), modelExact.getPredictedChainageValue());
	}

	// ------------------------------------------------------------------
	// 4. Dynamic point remains a one-column unknown
	// ------------------------------------------------------------------
	private static void testDynamicPointRemainsOneColumn() throws Exception {
		System.out.println("\n=== Dynamic point remains one-column unknown ===");
		ChiosStraightProjectFactory.ProjectWithChainage pwc =
				ChiosStraightProjectFactory.createVPW300ProjectWithChainage();
		ChiosStraightProjectFactory.Project project = pwc.getProject();
		project.getNetworkAdjustment().estimateModel();

		for (DynamicPoint2D dp : project.getDynamicPoints()) {
			checkEquals(dp.getName() + " parameter type",
					dp.getParameterType(), ParameterType.POINT2D_DYNAMIC);
			checkTrue(dp.getName() + " has exactly one live column",
					dp.getColInJacobiMatrix() >= 0);
		}
		int totalUnknowns = project.getNetworkAdjustment().getNumberOfUnknownParameters();
		int expectedUnknowns = project.getDynamicPoints().size() + project.getIntercepts().size();
		checkInt("unknown parameter count", totalUnknowns, expectedUnknowns);
	}

	// ------------------------------------------------------------------
	// 5. Shared bHat remains a live unknown
	// ------------------------------------------------------------------
	private static void testBhatRemainsLiveUnknown() throws Exception {
		System.out.println("\n=== Shared bHat remains a live unknown ===");
		ChiosStraightProjectFactory.ProjectWithChainage pwc =
				ChiosStraightProjectFactory.createVPW300ProjectWithChainage();
		ChiosStraightProjectFactory.Project project = pwc.getProject();
		project.getNetworkAdjustment().estimateModel();

		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		checkTrue("bHat intercept has live column",
				intercept.getColInJacobiMatrix() >= 0);
		checkEquals("bHat parameter type",
				intercept.getParameterType(), ParameterType.BEST_FIT_LINE_INTERCEPT);
	}

	// ------------------------------------------------------------------
	// 6. Stable reference points are not mutated
	// ------------------------------------------------------------------
	private static void testStablePointsNotMutated() throws Exception {
		System.out.println("\n=== Stable reference points not mutated ===");
		ChiosStraightProjectFactory.ProjectWithChainage pwc =
				ChiosStraightProjectFactory.createVPW300ProjectWithChainage();
		ChiosStraightProjectFactory.Project project = pwc.getProject();

		double[] stableABefore = capturePoint(project.getStablePoints().get(0));
		double[] stableBBefore = capturePoint(project.getStablePoints().get(1));

		project.getNetworkAdjustment().estimateModel();

		checkPointUnchanged("stable-A", project.getStablePoints().get(0), stableABefore);
		checkPointUnchanged("stable-B", project.getStablePoints().get(1), stableBBefore);
		// Stable points must not have a live column
		checkTrue("stable-A no live column",
				project.getStablePoints().get(0).getColInJacobiMatrix() < 0);
		checkTrue("stable-B no live column",
				project.getStablePoints().get(1).getColInJacobiMatrix() < 0);
	}

	// ------------------------------------------------------------------
	// 7. Invalid chainage syntax is rejected before mutation
	// ------------------------------------------------------------------
	private static void testInvalidSyntaxRejectedBeforeMutation() {
		System.out.println("\n=== Invalid syntax rejected before mutation ===");
		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", MAL, BHAT);
		DynamicPoint2D refPoint = new DynamicPoint2D(
				"VPW300(4,N,589)-IV1", northing(E589), E589, intercept, 589.0, +1, 4, true);
		DynamicPoint2D tgtPoint = new DynamicPoint2D(
				"VPW300(4,N,612)-IV1", northing(E612), E612, intercept, 612.0, +1, 4, true);

		double[] refBefore = { refPoint.getX(), refPoint.getY() };
		double[] tgtBefore = { tgtPoint.getX(), tgtPoint.getY() };

		// zero dynamic constant → must throw before any mutation
		expectIllegal("zero dynamicConstant throws", () ->
			new ChiosChainageObservation(1, refPoint, tgtPoint, 23.0, 0.0, +1, 0.005));
		checkClose("refPoint X unchanged after failed ctor", refPoint.getX(), refBefore[0], ATOL);
		checkClose("refPoint Y unchanged after failed ctor", refPoint.getY(), refBefore[1], ATOL);

		// invalid sideSign → must throw before any mutation
		expectIllegal("sideSign=0 throws", () ->
			new ChiosChainageObservation(1, refPoint, tgtPoint, 23.0, 1.0, 0, 0.005));
		checkClose("tgtPoint X unchanged after failed ctor", tgtPoint.getX(), tgtBefore[0], ATOL);
		checkClose("tgtPoint Y unchanged after failed ctor", tgtPoint.getY(), tgtBefore[1], ATOL);
	}

	// ------------------------------------------------------------------
	// 8. Missing alignment (different intercepts) rejected before mutation
	// ------------------------------------------------------------------
	private static void testMissingAlignmentRejectedBeforeMutation() {
		System.out.println("\n=== Missing alignment rejected before mutation ===");
		BestFitLineIntercept interceptA = new BestFitLineIntercept("VPW300", MAL, BHAT);
		// Second intercept has no alignment at all — simulate "missing" alignment
		BestFitLineIntercept interceptB = new BestFitLineIntercept("MISSING", MAL, BHAT);

		DynamicPoint2D refPoint = new DynamicPoint2D(
				"VPW300(4,N,589)-MA", northing(E589), E589, interceptA, 589.0, +1, 4, true);
		DynamicPoint2D tgtPoint = new DynamicPoint2D(
				"VPW300(4,N,612)-MA", northing(E612), E612, interceptB, 612.0, +1, 4, true);

		double[] refBefore = { refPoint.getX(), refPoint.getY() };
		double[] tgtBefore = { tgtPoint.getX(), tgtPoint.getY() };

		double[] params = buildChainageObservation();
		expectIllegal("different intercepts → missing alignment throws", () ->
			new ChiosChainageObservation(1, refPoint, tgtPoint, params[1], params[0], +1, 0.005));

		checkClose("refPoint X unchanged", refPoint.getX(), refBefore[0], ATOL);
		checkClose("refPoint Y unchanged", refPoint.getY(), refBefore[1], ATOL);
		checkClose("tgtPoint X unchanged", tgtPoint.getX(), tgtBefore[0], ATOL);
		checkClose("tgtPoint Y unchanged", tgtPoint.getY(), tgtBefore[1], ATOL);
	}

	// ------------------------------------------------------------------
	// 9. Wrong alignment name rejected before mutation
	// ------------------------------------------------------------------
	private static void testWrongAlignmentNameRejectedBeforeMutation() {
		System.out.println("\n=== Wrong alignment name rejected before mutation ===");
		// ref belongs to VPW300; target belongs to VPW301 — different intercepts
		BestFitLineIntercept interceptVPW300 = new BestFitLineIntercept("VPW300", MAL, BHAT);
		BestFitLineIntercept interceptVPW301 = new BestFitLineIntercept("VPW301", MAL, BHAT);

		DynamicPoint2D refPoint = new DynamicPoint2D(
				"VPW300(4,N,589)-WA", northing(E589), E589, interceptVPW300, 589.0, +1, 4, true);
		DynamicPoint2D tgtPoint = new DynamicPoint2D(
				"VPW301(4,N,612)-WA", northing(E612), E612, interceptVPW301, 612.0, +1, 4, true);

		double[] refBefore = { refPoint.getX(), refPoint.getY() };
		double[] tgtBefore = { tgtPoint.getX(), tgtPoint.getY() };

		double[] params = buildChainageObservation();
		expectIllegal("wrong alignment name (different intercepts) throws", () ->
			new ChiosChainageObservation(1, refPoint, tgtPoint, params[1], params[0], +1, 0.005));

		checkClose("refPoint X unchanged", refPoint.getX(), refBefore[0], ATOL);
		checkClose("refPoint Y unchanged", refPoint.getY(), refBefore[1], ATOL);
		checkClose("tgtPoint X unchanged", tgtPoint.getX(), tgtBefore[0], ATOL);
		checkClose("tgtPoint Y unchanged", tgtPoint.getY(), tgtBefore[1], ATOL);
	}

	// ------------------------------------------------------------------
	// 10. VPW300 Easting/Northing swap remains detectable
	// ------------------------------------------------------------------
	private static void testSwapDetectable() {
		System.out.println("\n=== VPW300 E/N swap remains detectable ===");
		double[] params = buildChainageObservation();
		double dynamicConstantPerMillimeter = params[0];
		double observedDelta = params[1];
		int sideSign = +1;

		// Correct: refEasting = E589, targetEasting = E612
		ChiosChainageObservationModel.Evaluation correct =
				ChiosChainageObservationModel.evaluate(
						MAL, BHAT, E589, E612,
						observedDelta, dynamicConstantPerMillimeter, sideSign);
		checkClose("correct residual is zero", correct.getResidual(), 0.0, ATOL);

		// Swapped: accidentally pass Northings as Eastings
		double n589 = northing(E589);
		double n612 = northing(E612);
		ChiosChainageObservationModel.Evaluation swapped =
				ChiosChainageObservationModel.evaluate(
						MAL, BHAT, n589, n612,
						observedDelta, dynamicConstantPerMillimeter, sideSign);
		checkApart("swapped E/N gives detectable residual", swapped.getResidual(), 0.0, 1.0);

		// Live observation swap: pass N as Y (Easting slot) in DynamicPoint2D
		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", MAL, BHAT);
		DynamicPoint2D refSwapped = new DynamicPoint2D(
				"VPW300(4,N,589)-SW", E589, n589, intercept, 589.0, sideSign, 4, true);
		DynamicPoint2D tgtSwapped = new DynamicPoint2D(
				"VPW300(4,N,612)-SW", E612, n612, intercept, 612.0, sideSign, 4, true);

		ChiosChainageObservation obsSwapped = new ChiosChainageObservation(
				1, refSwapped, tgtSwapped, observedDelta, dynamicConstantPerMillimeter, sideSign, 0.005);
		checkApart("live swapped residual detectable",
				obsSwapped.getObservationalError(), 0.0, 1.0);
	}

	// ------------------------------------------------------------------
	// Helpers
	// ------------------------------------------------------------------

	/** Returns [dynamicConstantPerMillimeter, observedDelta]. */
	private static double[] buildChainageObservation() {
		double observedDelta = 612.0 - 589.0;
		double movement = +1.0 * Math.hypot(1.0, MAL) * (E612 - E589);
		return new double[] { movement / observedDelta, observedDelta };
	}

	private static double northing(double easting) {
		return ChiosStraightProjectFactory.northing(easting);
	}

	private static double[] capturePoint(Point2D p) {
		return new double[] { p.getX(), p.getY(), p.getX0(), p.getY0() };
	}

	private static void checkPointUnchanged(String label, Point2D p, double[] before) {
		checkClose(label + " X", p.getX(), before[0], ATOL);
		checkClose(label + " Y", p.getY(), before[1], ATOL);
		checkClose(label + " X0", p.getX0(), before[2], ATOL);
		checkClose(label + " Y0", p.getY0(), before[3], ATOL);
	}

	private static void expectIllegal(String what, Runnable r) {
		boolean threw = false;
		try {
			r.run();
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue(what, threw);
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
		System.out.printf("  [%s] %-58s got=%s  expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%d  expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL, RTOL);
	}

	private static void checkClose(String what, double got, double expected, double atol) {
		checkClose(what, got, expected, atol, 0.0);
	}

	private static void checkClose(String what, double got, double expected,
			double atol, double rtol) {
		double err = Math.abs(got - expected);
		double tol = atol + rtol * Math.max(Math.abs(got), Math.abs(expected));
		boolean ok = err <= tol;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-50s  got=% .12e  expected=% .12e  |delta|=% .2e%n",
				ok ? "PASS" : "FAIL", what, got, expected, err);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		double gap = Math.abs(a - b);
		boolean ok = gap >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-50s  |delta|=% .6f (min=%s)%n",
				ok ? "PASS" : "FAIL", what, gap, minGap);
	}
}
