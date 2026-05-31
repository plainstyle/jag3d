/***********************************************************************
 * Chios — compile-first / matrix-first verification against LIVE JAG3D code.
 *
 * Test A (architecture): the patched UnknownParameters must allocate
 *   - 2 columns for an ordinary Point2D,
 *   - 1 column for each DynamicPoint2D (per-epoch Easting),
 *   - 1 trailing column for the shared BestFitLineIntercept.
 *
 * Test B (Jacobian): the analytical design-row entries produced by
 *   DynamicScatter (using the REAL Direction/HorizontalDistance partials)
 *   must equal central finite differences of the REAL observation value
 *   getValueAposteriori(), for Case 2 (S->D), Case 3 (D->S), Case 4 (D->D
 *   same group, additive intercept column).
 *
 * Convention under test: Easting = Y (free), Northing = X (derived),
 *   X = m_al*Y + b̂.  DynamicScatter caller therefore passes diffE = diffY*,
 *   diffN = diffX*.  If this convention is backwards vs JAG3D, Test B still
 *   passes (it is self-consistent) — the VPW300.xlsx check is what catches
 *   a backwards convention.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.HashMap;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameters;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosJacobianTest {

	private static int failures = 0;
	private static final double MAL = -0.5;     // alignment slope m_al
	private static final double BHAT = 2350.0;  // shared intercept b̂
	private static final double H = 1e-3;        // central-difference step (m)
	private static final double RTOL = 1e-5, ATOL = 1e-9;

	public static void main(String[] args) {
		System.out.println("=== Test A: parameter-vector column allocation ===");
		testColumnAllocation();

		System.out.println("\n=== Test B: finite-difference Jacobian (Direction) ===");
		testCase2(true);
		testCase3(true);
		testCase4(true);

		System.out.println("\n=== Test B: finite-difference Jacobian (HorizontalDistance) ===");
		testCase2(false);
		testCase3(false);
		testCase4(false);

		System.out.println("\n=================================================");
		if (failures == 0) System.out.println("ALL CHECKS PASSED");
		else { System.out.println(failures + " CHECK(S) FAILED"); System.exit(1); }
	}

	// ---- helpers -----------------------------------------------------------

	private static void check(String what, double analytical, double numerical) {
		double err = Math.abs(analytical - numerical);
		double tol = ATOL + RTOL * Math.max(Math.abs(analytical), Math.abs(numerical));
		boolean ok = err <= tol;
		if (!ok) failures++;
		System.out.printf("  [%s] %-26s analytical=% .10e  numerical=% .10e  |Δ|=% .2e%n",
				ok ? "PASS" : "FAIL", what, analytical, numerical, err);
	}

	private static double central(DoubleUnaryOperator setAndEval, double x0) {
		double fp = setAndEval.applyAsDouble(x0 + H);
		double fm = setAndEval.applyAsDouble(x0 - H);
		setAndEval.applyAsDouble(x0); // restore
		return (fp - fm) / (2.0 * H);
	}

	private static Observation makeObs(boolean direction, org.applied_geodesy.adjustment.network.point.Point s,
	                                   org.applied_geodesy.adjustment.network.point.Point e) {
		return direction
				? new Direction(1, s, e, 0, 0, 0, 1, 0)
				: new HorizontalDistance(1, s, e, 0, 0, 0, 1, 0);
	}

	/** Map sink: additive accumulation into design-row columns. */
	private static DynamicScatter.Sink sink(Map<Integer, Double> row) {
		return (col, val) -> row.merge(col, val, Double::sum);
	}

	// ---- Test A ------------------------------------------------------------

	private static void testColumnAllocation() {
		UnknownParameters up = new UnknownParameters();
		BestFitLineIntercept b = new BestFitLineIntercept("VPW300", MAL, BHAT);

		Point2D stable = new Point2D("S1", 1000, 2000);
		DynamicPoint2D d1 = new DynamicPoint2D("VPW300(4,N,589)", 1200, 2300, b, 589, +1, 4, true);
		DynamicPoint2D d2 = new DynamicPoint2D("VPW300(4,N,612)", 1050, 2600, b, 612, +1, 4, true);

		up.add(stable);   // POINT2D        -> 2 cols
		up.add(d1);       // POINT2D_DYNAMIC -> 1 col
		up.add(d2);       // POINT2D_DYNAMIC -> 1 col
		up.add(b);        // additional      -> 1 col (trailing)

		checkInt("stable col index",     stable.getColInJacobiMatrix(), 0);
		checkInt("dynamic d1 col index", d1.getColInJacobiMatrix(),     2);
		checkInt("dynamic d2 col index", d2.getColInJacobiMatrix(),     3);
		checkInt("intercept col index",  b.getColInJacobiMatrix(),      4);
		checkInt("total columns",        up.columnsInJacobi(),          5);
		// the decisive architectural check: a dynamic point did NOT consume two columns
		checkInt("d2 - d1 column gap (=1, not 2)", d2.getColInJacobiMatrix() - d1.getColInJacobiMatrix(), 1);
		// intercept is a separate trailing unknown, NOT adjacent inside a point block
		checkInt("intercept beyond point block", b.getColInJacobiMatrix() - d2.getColInJacobiMatrix(), 1);
	}

	private static void checkInt(String what, int got, int expect) {
		boolean ok = got == expect;
		if (!ok) failures++;
		System.out.printf("  [%s] %-32s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expect);
	}

	// ---- Test B: Case 2  stable -> dynamic (end is dynamic) ----------------

	private static void testCase2(boolean direction) {
		BestFitLineIntercept b = new BestFitLineIntercept("VPW300", MAL, BHAT);
		Point2D s = new Point2D("S1", 1000, 2000);
		DynamicPoint2D d = new DynamicPoint2D("VPW300(4,N,589)", northing(2300), 2300, b, 589, +1, 4, true);
		d.setColInJacobiMatrix(2); b.setColInJacobiMatrix(3);
		Observation obs = makeObs(direction, s, d);

		Map<Integer, Double> rowA = new HashMap<>();
		// end dynamic: pass diffE = diffYe, diffN = diffXe
		DynamicScatter.scatter(d, d.getColInJacobiMatrix(), obs.diffYe(), obs.diffXe(), sink(rowA));

		double numE = central(v -> { d.setY(v); d.updateDerivedNorthing(); return obs.getValueAposteriori(); }, d.getY());
		double numB = central(v -> { b.setValue(v); d.updateDerivedNorthing(); return obs.getValueAposteriori(); }, b.getValue());

		String tag = direction ? "DIR" : "DIST";
		check(tag + " C2 dE",   rowA.get(2), numE);
		check(tag + " C2 dbHat", rowA.get(3), numB);
	}

	// ---- Test B: Case 3  dynamic -> stable (start is dynamic) --------------

	private static void testCase3(boolean direction) {
		BestFitLineIntercept b = new BestFitLineIntercept("VPW300", MAL, BHAT);
		DynamicPoint2D d = new DynamicPoint2D("VPW300(4,N,589)", northing(2300), 2300, b, 589, +1, 4, true);
		Point2D s = new Point2D("S1", 1000, 2000);
		d.setColInJacobiMatrix(0); b.setColInJacobiMatrix(1);
		Observation obs = makeObs(direction, d, s);

		Map<Integer, Double> rowA = new HashMap<>();
		// start dynamic: pass diffE = diffYs, diffN = diffXs
		DynamicScatter.scatter(d, d.getColInJacobiMatrix(), obs.diffYs(), obs.diffXs(), sink(rowA));

		double numE = central(v -> { d.setY(v); d.updateDerivedNorthing(); return obs.getValueAposteriori(); }, d.getY());
		double numB = central(v -> { b.setValue(v); d.updateDerivedNorthing(); return obs.getValueAposteriori(); }, b.getValue());

		String tag = direction ? "DIR" : "DIST";
		check(tag + " C3 dE",   rowA.get(0), numE);
		check(tag + " C3 dbHat", rowA.get(1), numB);
	}

	// ---- Test B: Case 4  dynamic -> dynamic, SAME group (additive bHat) ----

	private static void testCase4(boolean direction) {
		BestFitLineIntercept b = new BestFitLineIntercept("VPW300", MAL, BHAT);
		DynamicPoint2D d1 = new DynamicPoint2D("VPW300(4,N,589)", northing(2300), 2300, b, 589, +1, 4, true);
		DynamicPoint2D d2 = new DynamicPoint2D("VPW300(4,N,612)", northing(2600), 2600, b, 612, +1, 4, true);
		d1.setColInJacobiMatrix(0); d2.setColInJacobiMatrix(1); b.setColInJacobiMatrix(2);
		Observation obs = makeObs(direction, d1, d2);

		Map<Integer, Double> rowA = new HashMap<>();
		// both endpoints dynamic, same group -> intercept column (2) accumulates from BOTH
		DynamicScatter.scatter(d1, d1.getColInJacobiMatrix(), obs.diffYs(), obs.diffXs(), sink(rowA));
		DynamicScatter.scatter(d2, d2.getColInJacobiMatrix(), obs.diffYe(), obs.diffXe(), sink(rowA));

		double numE1 = central(v -> { d1.setY(v); d1.updateDerivedNorthing(); return obs.getValueAposteriori(); }, d1.getY());
		double numE2 = central(v -> { d2.setY(v); d2.updateDerivedNorthing(); return obs.getValueAposteriori(); }, d2.getY());
		// perturbing the SHARED intercept moves BOTH points' Northings
		double numB  = central(v -> { b.setValue(v); d1.updateDerivedNorthing(); d2.updateDerivedNorthing(); return obs.getValueAposteriori(); }, b.getValue());

		String tag = direction ? "DIR" : "DIST";
		check(tag + " C4 dE1",         rowA.get(0), numE1);
		check(tag + " C4 dE2",         rowA.get(1), numE2);
		check(tag + " C4 dbHat (sum)", rowA.get(2), numB);
	}

	private static double northing(double easting) {
		return MAL * easting + BHAT;
	}
}
