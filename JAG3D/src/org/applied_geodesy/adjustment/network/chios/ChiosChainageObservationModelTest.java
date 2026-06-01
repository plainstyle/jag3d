/***********************************************************************
 * CHIOS Stage 10A: chainage observation maths and Jacobian gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.function.DoubleUnaryOperator;

public class ChiosChainageObservationModelTest {
	private static final double H = 1.0e-5;
	private static final double ATOL = 1.0e-8;
	private static final double RTOL = 1.0e-8;
	private static int failures = 0;

	public static void main(String[] args) {
		testAnalyticalJacobians();
		testVPW300Numerics();
		testSwapGuard();
		testComputedNotConfigured();
		testValidation();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CHAINAGE OBSERVATION MODEL GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testAnalyticalJacobians() {
		System.out.println("=== Analytical partials vs finite differences ===");
		double m = -0.72;
		double bHat = 1234.5;
		double eRef = 100.25;
		double eK = 118.75;
		double observedChainage = -8.4;
		double deltaPerMillimeter = 2.35;
		int sigma = -1;

		ChiosChainageObservationModel.Evaluation evaluation = evaluate(m, bHat, eRef, eK, observedChainage, deltaPerMillimeter, sigma);
		ChiosChainageObservationModel.Partials partials = evaluation.getPartials();

		checkClose("residual dE_ref",
				partials.getResidualWrtReferenceEasting(),
				central(v -> evaluate(m, bHat, v, eK, observedChainage, deltaPerMillimeter, sigma).getResidual(), eRef));
		checkClose("residual dE_k",
				partials.getResidualWrtTargetEasting(),
				central(v -> evaluate(m, bHat, eRef, v, observedChainage, deltaPerMillimeter, sigma).getResidual(), eK));
		checkClose("residual dbHat",
				partials.getResidualWrtBHat(),
				central(v -> evaluate(m, v, eRef, eK, observedChainage, deltaPerMillimeter, sigma).getResidual(), bHat));

		checkClose("movement dE_ref",
				partials.getMovementResidualWrtReferenceEasting(),
				central(v -> evaluate(m, bHat, v, eK, observedChainage, deltaPerMillimeter, sigma).getMovementResidual(), eRef));
		checkClose("movement dE_k",
				partials.getMovementResidualWrtTargetEasting(),
				central(v -> evaluate(m, bHat, eRef, v, observedChainage, deltaPerMillimeter, sigma).getMovementResidual(), eK));
		checkClose("movement dbHat",
				partials.getMovementResidualWrtBHat(),
				central(v -> evaluate(m, v, eRef, eK, observedChainage, deltaPerMillimeter, sigma).getMovementResidual(), bHat));
	}

	private static void testVPW300Numerics() {
		System.out.println("\n=== VPW300 straight-line chainage numerics ===");
		double e589 = 266198.000;
		double e612 = 266030.000;
		double observedDeltaNum = 612.0 - 589.0;
		double movement589To612 = signedMovement(
				ChiosStraightProjectFactory.VPW300_M_AL,
				e589,
				e612,
				+1);
		double deltaPerMillimeter = movement589To612 / observedDeltaNum;

		ChiosChainageObservationModel.Evaluation evaluation = evaluate(
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT,
				e589,
				e612,
				observedDeltaNum,
				deltaPerMillimeter,
				+1);

		checkClose("VPW300 N589 from model",
				evaluation.getReferenceNorthing(),
				ChiosStraightProjectFactory.northing(e589),
				1.0e-6,
				0.0);
		checkClose("VPW300 N612 from model",
				evaluation.getTargetNorthing(),
				ChiosStraightProjectFactory.northing(e612),
				1.0e-6,
				0.0);
		checkClose("VPW300 predicted movement",
				evaluation.getPredictedMovement(),
				movement589To612,
				1.0e-9,
				1.0e-12);
		checkClose("VPW300 predicted chainage delta",
				evaluation.getPredictedChainageValue(),
				observedDeltaNum,
				1.0e-10,
				1.0e-12);
		checkClose("VPW300 chainage residual",
				evaluation.getResidual(),
				0.0,
				1.0e-10,
				0.0);
	}

	private static void testSwapGuard() {
		System.out.println("\n=== VPW300 Easting/Northing swap guard ===");
		double e589 = 266198.000;
		double e612 = 266030.000;
		double n589 = ChiosStraightProjectFactory.northing(e589);
		double n612 = ChiosStraightProjectFactory.northing(e612);
		double observedDeltaNum = 612.0 - 589.0;
		double deltaPerMillimeter = signedMovement(
				ChiosStraightProjectFactory.VPW300_M_AL,
				e589,
				e612,
				+1) / observedDeltaNum;

		ChiosChainageObservationModel.Evaluation swapped = evaluate(
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT,
				n589,
				n612,
				observedDeltaNum,
				deltaPerMillimeter,
				+1);
		checkApart("swapped E/N residual is detectable", swapped.getResidual(), 0.0, 1.0);
		checkApart("swapped E/N predicted chainage differs", swapped.getPredictedChainageValue(), observedDeltaNum, 1.0);
	}

	private static void testComputedNotConfigured() {
		System.out.println("\n=== Computed observation, not configured value ===");
		double e589 = 266198.000;
		double e612 = 266030.000;
		double observedDeltaNum = 612.0 - 589.0;
		double deltaPerMillimeter = signedMovement(
				ChiosStraightProjectFactory.VPW300_M_AL,
				e589,
				e612,
				+1) / observedDeltaNum;

		ChiosChainageObservationModel.Evaluation baseline = evaluate(
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT,
				e589,
				e612,
				observedDeltaNum,
				deltaPerMillimeter,
				+1);
		ChiosChainageObservationModel.Evaluation changedObservation = evaluate(
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT,
				e589,
				e612,
				observedDeltaNum + 5.0,
				deltaPerMillimeter,
				+1);
		ChiosChainageObservationModel.Evaluation changedEasting = evaluate(
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT,
				e589,
				e612 + 5.0,
				observedDeltaNum,
				deltaPerMillimeter,
				+1);
		ChiosChainageObservationModel.Evaluation southSide = evaluate(
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT,
				e589,
				e612,
				observedDeltaNum,
				deltaPerMillimeter,
				-1);

		checkClose("baseline residual zero", baseline.getResidual(), 0.0, 1.0e-10, 0.0);
		checkClose("changed observation leaves prediction computed",
				changedObservation.getPredictedChainageValue(),
				baseline.getPredictedChainageValue(),
				1.0e-12,
				0.0);
		checkClose("changed observation residual",
				changedObservation.getResidual(),
				-5.0,
				1.0e-10,
				0.0);
		checkApart("changed easting changes computed prediction",
				changedEasting.getPredictedChainageValue(),
				baseline.getPredictedChainageValue(),
				0.1);
		checkClose("side sign flips prediction",
				southSide.getPredictedChainageValue(),
				-baseline.getPredictedChainageValue(),
				1.0e-12,
				0.0);
	}

	private static void testValidation() {
		System.out.println("\n=== Input validation ===");
		expectInvalid("zero dynamic constant", () -> evaluate(-0.5, 10.0, 1.0, 2.0, 1.0, 0.0, +1));
		expectInvalid("invalid side sign", () -> evaluate(-0.5, 10.0, 1.0, 2.0, 1.0, 3.0, 0));
		expectInvalid("non-finite slope", () -> evaluate(Double.NaN, 10.0, 1.0, 2.0, 1.0, 3.0, +1));
	}

	private static ChiosChainageObservationModel.Evaluation evaluate(
			double m,
			double bHat,
			double eRef,
			double eK,
			double observedChainage,
			double deltaPerMillimeter,
			int sigma) {
		return ChiosChainageObservationModel.evaluate(m, bHat, eRef, eK, observedChainage, deltaPerMillimeter, sigma);
	}

	private static double signedMovement(double m, double eRef, double eK, int sigma) {
		return sigma * Math.hypot(1.0, m) * (eK - eRef);
	}

	private static double central(DoubleUnaryOperator evaluator, double x0) {
		double fp = evaluator.applyAsDouble(x0 + H);
		double fm = evaluator.applyAsDouble(x0 - H);
		return (fp - fm) / (2.0 * H);
	}

	private static void expectInvalid(String what, ThrowingRunnable runnable) {
		boolean threw = false;
		try {
			runnable.run();
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue(what, threw);
	}

	private static void checkClose(String what, double analytical, double numerical) {
		checkClose(what, analytical, numerical, ATOL, RTOL);
	}

	private static void checkClose(String what, double analytical, double numerical, double atol, double rtol) {
		double err = Math.abs(analytical - numerical);
		double tol = atol + rtol * Math.max(Math.abs(analytical), Math.abs(numerical));
		boolean ok = err <= tol;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-42s analytical=% .12e  numerical=% .12e  |delta|=% .2e%n",
				ok ? "PASS" : "FAIL", what, analytical, numerical, err);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		double gap = Math.abs(a - b);
		boolean ok = gap >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-42s |delta|=% .3f%n", ok ? "PASS" : "FAIL", what, gap);
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private interface ThrowingRunnable {
		void run();
	}
}
