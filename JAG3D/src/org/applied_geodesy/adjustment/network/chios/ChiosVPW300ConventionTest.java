/***********************************************************************
 * Chios — VPW300 CONVENTION acceptance fixture (Panos acceptance step 1).
 *
 * Scope: straight-line CHIOS only. No GUI, no arcs/clothoids, no general
 * alignment framework. Uses REAL, hard-coded VPW300 reference values.
 *
 * Ground truth (from VPW300.xlsx):
 *   alignment defined by A(E=266248.079, N=295773.496),
 *                        B(E=265940.364, N=296245.112)
 *   slope  m_al = (N_A - N_B)/(E_A - E_B)  ≈ -1.5326389678761156
 *          (sheet's best-fit precise value: -1.53263947069191; the ~5e-7
 *           difference is A,B text-rounding to 3 dp)
 *   relation:  N = m_al * E + b      (E independent, N derived)  <- THE convention
 *
 * The Stage-1 model stores Easting in the FREE coordinate (Point Y slot) and
 * the derived Northing in X, via X = m_al*Y + b̂  (DynamicPoint2D).
 *
 * This fixture PASSES only if:
 *   (1) feeding real Eastings reproduces real Northings to < 1e-6 m, AND
 *   (2) the SWAPPED assignment (E and N exchanged) is detectably WRONG
 *       (off by metres) — i.e. the test would FAIL if someone wired E/N
 *       backwards. This is the gate Panos asked for.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;

public class ChiosVPW300ConventionTest {

	// Real VPW300 alignment-defining points, ordered (E, N) exactly as the sheet.
	private static final double EA = 266248.079, NA = 295773.496;
	private static final double EB = 265940.364, NB = 296245.112;

	private static final double M_AL = (NA - NB) / (EA - EB);  // -1.53263897...
	private static final double B_HAT = NA - M_AL * EA;         // line through A (== through B)

	private static int failures = 0;

	public static void main(String[] args) {
		System.out.printf("VPW300 alignment: m_al=% .12f   b̂=% .6f%n", M_AL, B_HAT);
		System.out.printf("sheet m_al = -1.53263947069191 (Δ=%.2e, A/B 3-dp rounding)%n%n",
				Math.abs(M_AL - (-1.53263947069191)));

		// ---- (1) correct convention: E free (Y), N derived (X) = m_al*E + b̂ ----
		System.out.println("-- correct assignment: Easting -> free coord, Northing derived --");
		checkReproducesNorthing("A", EA, NA);
		checkReproducesNorthing("B", EB, NB);

		// ---- (2) swap guard: feed Northing as the Easting; must NOT reproduce ----
		System.out.println("\n-- swapped assignment (E<->N): MUST be detectably wrong --");
		checkSwapDetected("A", NA, EA);   // feed N as Easting, expect derived != real Easting
		checkSwapDetected("B", NB, EB);

		// ---- line-consistency cross-check (intercept from A == from B; swap differs) ----
		System.out.println("\n-- intercept consistency --");
		double bA = NA - M_AL * EA, bB = NB - M_AL * EB;
		checkClose("b from A == b from B (on-line)", bA, bB, 1e-6);
		double bSwA = EA - M_AL * NA, bSwB = EB - M_AL * NB;
		checkApart("swapped b from A != from B (>100 m)", bSwA, bSwB, 100.0);

		System.out.println("\n=================================================");
		if (failures == 0) System.out.println("VPW300 CONVENTION GATE PASSED");
		else { System.out.println(failures + " CHECK(S) FAILED — convention/ wiring is wrong"); System.exit(1); }
	}

	/** Build a dynamic point with Easting in the free slot; derived Northing must match real N. */
	private static void checkReproducesNorthing(String id, double easting, double realNorthing) {
		BestFitLineIntercept b = new BestFitLineIntercept("VPW300", M_AL, B_HAT);
		// Y slot = free Easting; X slot derived by updateDerivedNorthing()
		DynamicPoint2D p = new DynamicPoint2D("VPW300(" + id + ")", 0.0, easting, b, 0, +1, 1, true);
		p.updateDerivedNorthing();
		double derivedN = p.getX();
		boolean ok = Math.abs(derivedN - realNorthing) < 1e-6;
		if (!ok) failures++;
		System.out.printf("  [%s] %s: derivedN=% .6f real N=% .6f |Δ|=%.2e%n",
				ok ? "PASS" : "FAIL", id, derivedN, realNorthing, Math.abs(derivedN - realNorthing));
	}

	/** Feed the Northing into the Easting slot; the derived value must NOT equal the real Easting. */
	private static void checkSwapDetected(String id, double northingAsEasting, double realEasting) {
		BestFitLineIntercept b = new BestFitLineIntercept("VPW300", M_AL, B_HAT);
		DynamicPoint2D p = new DynamicPoint2D("VPW300(" + id + ")sw", 0.0, northingAsEasting, b, 0, +1, 1, true);
		p.updateDerivedNorthing();
		double derived = p.getX();
		double err = Math.abs(derived - realEasting);
		boolean swapIsDetectable = err > 1.0;   // metres apart -> a swap would be caught
		if (!swapIsDetectable) failures++;
		System.out.printf("  [%s] %s: swap gives % .3f vs real E % .3f -> |Δ|=%.1f m (detectable=%b)%n",
				swapIsDetectable ? "PASS" : "FAIL", id, derived, realEasting, err, swapIsDetectable);
	}

	private static void checkClose(String what, double a, double b, double tol) {
		boolean ok = Math.abs(a - b) <= tol;
		if (!ok) failures++;
		System.out.printf("  [%s] %-34s |Δ|=%.2e%n", ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok) failures++;
		System.out.printf("  [%s] %-34s |Δ|=%.1f m%n", ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}
}
