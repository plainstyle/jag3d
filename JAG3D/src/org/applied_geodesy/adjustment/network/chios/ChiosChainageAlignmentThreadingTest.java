/***********************************************************************
 * CHIOS Stage 12: chainage model alignment threading gate.
 *
 * Proves that:
 * - ChiosChainageObservationModel.evaluate(ChiosAlignment, ...) operates
 *   through the ChiosAlignment interface without requiring AlignmentParameters.
 * - VPW300 straight-line chainage results are numerically unchanged.
 * - Movement factor and Jacobian partials remain numerically unchanged.
 * - No implicit VPW300 fallback is introduced.
 * - Dynamic points remain one-column CHIOS unknowns.
 * - JAG3D convention: X = Northing, Y = Easting, preserved after writeback.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.LinkedHashMap;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosChainageAlignmentThreadingTest {
	private static final double ATOL = 1.0e-9;
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC = 266200.000;
	private static final double NC = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testModelAcceptsChiosAlignmentInterface();
		testVPW300NorthingsMatchViaInterface();
		testVPW300PredictedMovementMatchesViaInterface();
		testVPW300ResidualsMatchViaInterface();
		testVPW300JacobianPartialsMatchViaInterface();
		testSouthSideViaInterface();
		testAlignmentInterfaceValidation();
		testNoImplicitFallback();
		testDynamicPointsOneColumnAfterThreadedModel();
		testWritebackPreservesXNorthingYEasting();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CHAINAGE ALIGNMENT THREADING GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testModelAcceptsChiosAlignmentInterface() {
		System.out.println("=== Model accepts ChiosAlignment interface ===");
		// Assign AlignmentParameters to the interface type — the model must
		// accept the interface without requiring the concrete class.
		ChiosAlignment alignment = straightAlignment();
		double observedDelta = E612 - E589;
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, +1);

		ChiosChainageObservationModel.Evaluation eval =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						observedDelta, deltaPerMm, +1);

		checkTrue("evaluation non-null via interface", eval != null);
		checkTrue("predicted chainage finite", Double.isFinite(eval.getPredictedChainageValue()));
		checkTrue("reference northing finite", Double.isFinite(eval.getReferenceNorthing()));
		checkTrue("residual finite", Double.isFinite(eval.getResidual()));
	}

	private static void testVPW300NorthingsMatchViaInterface() {
		System.out.println("\n=== VPW300 northings match via interface ===");
		ChiosAlignment alignment = straightAlignment();
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, +1);

		ChiosChainageObservationModel.Evaluation viaInterface =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						E612 - E589, deltaPerMm, +1);
		ChiosChainageObservationModel.Evaluation viaRaw =
				ChiosChainageObservationModel.evaluate(
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT,
						E589, E612, E612 - E589, deltaPerMm, +1);

		checkClose("reference northing via interface",
				viaInterface.getReferenceNorthing(), viaRaw.getReferenceNorthing());
		checkClose("target northing via interface",
				viaInterface.getTargetNorthing(), viaRaw.getTargetNorthing());
		checkClose("reference northing matches factory",
				viaInterface.getReferenceNorthing(),
				ChiosStraightProjectFactory.northing(E589));
		checkClose("target northing matches factory",
				viaInterface.getTargetNorthing(),
				ChiosStraightProjectFactory.northing(E612));
	}

	private static void testVPW300PredictedMovementMatchesViaInterface() {
		System.out.println("\n=== VPW300 predicted movement matches via interface ===");
		ChiosAlignment alignment = straightAlignment();
		double observedDelta = E612 - E589;
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, +1);

		ChiosChainageObservationModel.Evaluation viaInterface =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						observedDelta, deltaPerMm, +1);
		ChiosChainageObservationModel.Evaluation viaRaw =
				ChiosChainageObservationModel.evaluate(
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT,
						E589, E612, observedDelta, deltaPerMm, +1);

		checkClose("predicted movement via interface",
				viaInterface.getPredictedMovement(), viaRaw.getPredictedMovement());
		checkClose("observed movement via interface",
				viaInterface.getObservedMovement(), viaRaw.getObservedMovement());
		checkClose("predicted chainage via interface",
				viaInterface.getPredictedChainageValue(), viaRaw.getPredictedChainageValue());
	}

	private static void testVPW300ResidualsMatchViaInterface() {
		System.out.println("\n=== VPW300 residuals match via interface ===");
		ChiosAlignment alignment = straightAlignment();
		double observedDelta = E612 - E589;
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, +1);

		// Exact observation → residual must be zero via interface
		ChiosChainageObservationModel.Evaluation exact =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						observedDelta, deltaPerMm, +1);
		checkClose("exact residual zero via interface", exact.getResidual(), 0.0);
		checkClose("exact movement residual zero via interface",
				exact.getMovementResidual(), 0.0);

		// Perturbed observation → residual matches raw formula
		double perturbedDelta = observedDelta + 7.3;
		ChiosChainageObservationModel.Evaluation viaInterface =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						perturbedDelta, deltaPerMm, +1);
		ChiosChainageObservationModel.Evaluation viaRaw =
				ChiosChainageObservationModel.evaluate(
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT,
						E589, E612, perturbedDelta, deltaPerMm, +1);
		checkClose("perturbed residual via interface",
				viaInterface.getResidual(), viaRaw.getResidual());
		checkClose("perturbed movement residual via interface",
				viaInterface.getMovementResidual(), viaRaw.getMovementResidual());
	}

	private static void testVPW300JacobianPartialsMatchViaInterface() {
		System.out.println("\n=== VPW300 Jacobian partials match via interface ===");
		ChiosAlignment alignment = straightAlignment();
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, +1);

		ChiosChainageObservationModel.Evaluation viaInterface =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						E612 - E589, deltaPerMm, +1);
		ChiosChainageObservationModel.Evaluation viaRaw =
				ChiosChainageObservationModel.evaluate(
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT,
						E589, E612, E612 - E589, deltaPerMm, +1);

		ChiosChainageObservationModel.Partials pi = viaInterface.getPartials();
		ChiosChainageObservationModel.Partials pr = viaRaw.getPartials();

		checkClose("dChainageDEref via interface",
				pi.getResidualWrtReferenceEasting(), pr.getResidualWrtReferenceEasting());
		checkClose("dChainageDEk via interface",
				pi.getResidualWrtTargetEasting(), pr.getResidualWrtTargetEasting());
		checkClose("dChainageDbHat via interface (=0)",
				pi.getResidualWrtBHat(), 0.0);
		checkClose("dMovementDEref via interface",
				pi.getMovementResidualWrtReferenceEasting(),
				pr.getMovementResidualWrtReferenceEasting());
		checkClose("dMovementDEk via interface",
				pi.getMovementResidualWrtTargetEasting(),
				pr.getMovementResidualWrtTargetEasting());
		checkClose("dMovementDbHat via interface (=0)",
				pi.getMovementResidualWrtBHat(), 0.0);

		// Anti-symmetry: dEref == -dEk
		checkClose("dChainageDEref == -dChainageDEk via interface",
				pi.getResidualWrtReferenceEasting(), -pi.getResidualWrtTargetEasting());
		checkClose("dMovementDEref == -dMovementDEk via interface",
				pi.getMovementResidualWrtReferenceEasting(),
				-pi.getMovementResidualWrtTargetEasting());
	}

	private static void testSouthSideViaInterface() {
		System.out.println("\n=== South side (sideSign=-1) via interface ===");
		ChiosAlignment alignment = straightAlignment();
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, -1);
		double observedDelta = E612 - E589;

		ChiosChainageObservationModel.Evaluation south =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						observedDelta, deltaPerMm, -1);
		ChiosChainageObservationModel.Evaluation north =
				ChiosChainageObservationModel.evaluate(alignment, E589, E612,
						observedDelta, -deltaPerMm, +1);

		// South side flips the movement sign relative to north
		checkClose("south predicted movement = -north via interface",
				south.getPredictedMovement(), -north.getPredictedMovement());

		ChiosChainageObservationModel.Evaluation viaRaw =
				ChiosChainageObservationModel.evaluate(
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT,
						E589, E612, observedDelta, deltaPerMm, -1);
		checkClose("south predicted movement matches raw",
				south.getPredictedMovement(), viaRaw.getPredictedMovement());
		checkClose("south residual matches raw",
				south.getResidual(), viaRaw.getResidual());
	}

	private static void testAlignmentInterfaceValidation() {
		System.out.println("\n=== Validation through ChiosAlignment interface ===");
		ChiosAlignment alignment = straightAlignment();
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, +1);

		expectInvalid("null alignment", () ->
				ChiosChainageObservationModel.evaluate(
						(ChiosAlignment) null, E589, E612, 23.0, deltaPerMm, +1));
		expectInvalid("zero dynamicConstant via interface", () ->
				ChiosChainageObservationModel.evaluate(alignment, E589, E612, 23.0, 0.0, +1));
		expectInvalid("invalid sideSign=0 via interface", () ->
				ChiosChainageObservationModel.evaluate(alignment, E589, E612, 23.0, deltaPerMm, 0));
		expectInvalid("non-finite easting via interface", () ->
				ChiosChainageObservationModel.evaluate(
						alignment, Double.NaN, E612, 23.0, deltaPerMm, +1));
	}

	private static void testNoImplicitFallback() {
		System.out.println("\n=== No implicit VPW300 fallback ===");
		// An alignment with a different name and different slope must give
		// different northing values and different movement — no VPW300 defaults.
		ChiosAlignment different = new ChiosStraightProjectSpec.AlignmentParameters(
				"OTHER",
				-0.50,
				500000.0);
		ChiosAlignment vpw300 = straightAlignment();
		double deltaPerMm = vpw300DeltaPerMillimeter(E589, E612, +1);

		ChiosChainageObservationModel.Evaluation diffEval =
				ChiosChainageObservationModel.evaluate(different, E589, E612,
						E612 - E589, deltaPerMm, +1);
		ChiosChainageObservationModel.Evaluation vpwEval =
				ChiosChainageObservationModel.evaluate(vpw300, E589, E612,
						E612 - E589, deltaPerMm, +1);

		checkApart("different alignment northing differs from VPW300",
				diffEval.getReferenceNorthing(), vpwEval.getReferenceNorthing(), 1.0);
		checkApart("different alignment movement differs from VPW300",
				diffEval.getPredictedMovement(), vpwEval.getPredictedMovement(), 0.1);
		checkEquals("alignment name preserved in projection",
				different.getAlignmentName(), "OTHER");
	}

	private static void testDynamicPointsOneColumnAfterThreadedModel() throws Exception {
		System.out.println("\n=== Dynamic points remain one-column unknowns (via workflow) ===");
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(raw.network, alignment);

		checkTrue("workflow converged", result.getAdjustmentResult().isConverged());
		int prevCol = -1;
		for (DynamicPoint2D dp : result.getProject().getDynamicPoints()) {
			checkEquals(dp.getName() + " parameter type",
					dp.getParameterType(), ParameterType.POINT2D_DYNAMIC);
			checkTrue(dp.getName() + " has live column", dp.getColInJacobiMatrix() >= 0);
			if (prevCol >= 0)
				checkInt(dp.getName() + " follows previous column",
						dp.getColInJacobiMatrix() - prevCol, 1);
			prevCol = dp.getColInJacobiMatrix();
		}
		BestFitLineIntercept intercept = result.getProject().getIntercepts().get(0);
		checkInt("intercept follows dynamic columns", intercept.getColInJacobiMatrix() - prevCol, 1);
		for (Point2D stable : result.getProject().getStablePoints())
			checkTrue("stable " + stable.getName() + " reference col < 0",
					stable.getColInJacobiMatrix() < 0);
	}

	private static void testWritebackPreservesXNorthingYEasting() {
		System.out.println("\n=== Writeback preserves JAG3D X=Northing Y=Easting ===");
		ChiosAlignment alignment = straightAlignment();
		RawNetwork raw = buildRawNetwork("VPW300(4,N,589)", "VPW300(4,N,600)", "VPW300(4,N,612)");

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.execute(raw.network, alignment);

		checkDynamicWriteBack(raw.dyn589,
				findPointResult(result.getAdjustmentResult(), raw.dyn589.getName()));
		checkDynamicWriteBack(raw.dyn600,
				findPointResult(result.getAdjustmentResult(), raw.dyn600.getName()));
		checkDynamicWriteBack(raw.dyn612,
				findPointResult(result.getAdjustmentResult(), raw.dyn612.getName()));
	}

	// -------------------------------------------------------------------------
	// Helpers
	// -------------------------------------------------------------------------

	private static ChiosAlignment straightAlignment() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
	}

	private static double vpw300DeltaPerMillimeter(double eRef, double eTarget, int sideSign) {
		double observedDelta = eTarget - eRef;
		double movement = sideSign * Math.hypot(1.0, ChiosStraightProjectFactory.VPW300_M_AL)
				* (eTarget - eRef);
		return movement / observedDelta;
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
				ChiosStraightProjectFactory.northing(E589), E589);
		raw.dyn600 = new Point2D(name600,
				ChiosStraightProjectFactory.northing(E600), E600);
		raw.dyn612 = new Point2D(name612,
				ChiosStraightProjectFactory.northing(E612), E612);

		new Direction(1, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(2, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		new Direction(3, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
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

	private static void checkDynamicWriteBack(Point2D rawPoint, ChiosPointResult pointResult) {
		checkClose(rawPoint.getName() + " adjusted Easting in JAG3D Y",
				rawPoint.getY(), pointResult.getAdjustedEasting());
		checkClose(rawPoint.getName() + " derived Northing in JAG3D X",
				rawPoint.getX(), pointResult.getDerivedNorthing());
		checkClose(rawPoint.getName() + " persisted Easting in Y0",
				rawPoint.getY0(), pointResult.getAdjustedEasting());
		checkClose(rawPoint.getName() + " persisted Northing in X0",
				rawPoint.getX0(), pointResult.getDerivedNorthing());
		checkClose(rawPoint.getName() + " X=N from straight alignment",
				rawPoint.getX(), ChiosStraightProjectFactory.northing(rawPoint.getY()), SOLVE_TOL);
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String name) {
		for (ChiosPointResult pr : result.getAllPointResults())
			if (pr.getPointName().equals(name))
				return pr;
		throw new IllegalStateException("Missing CHIOS point result: " + name);
	}

	private static void expectInvalid(String what, Runnable runnable) {
		boolean threw = false;
		try {
			runnable.run();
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
		System.out.printf("  [%s] %-62s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-62s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL);
	}

	private static void checkClose(String what, double got, double expected, double tol) {
		boolean ok = Math.abs(got - expected) <= tol;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-62s got=% .12e expected=% .12e |delta|=% .2e%n",
				ok ? "PASS" : "FAIL", what, got, expected, Math.abs(got - expected));
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-62s |delta|=%.6f%n", ok ? "PASS" : "FAIL", what,
				Math.abs(a - b));
	}

	private static final class RawNetwork {
		NetworkAdjustment network;
		Point2D stableA;
		Point2D stableB;
		Point2D stableC;
		Point2D dyn589;
		Point2D dyn600;
		Point2D dyn612;
	}
}
