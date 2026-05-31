/***********************************************************************
 * Chios — step 2 (Panos): prove the shared intercept wires into the REAL
 * NetworkAdjustment as a live additional unknown linked to observations,
 * and that a dynamic point occupies ONE column in the live unknown vector.
 *
 * This exercises the real acceptance/rejection path
 * (NetworkAdjustment.addAdditionalUnknownParameter, addNewPoint,
 * addStochasticPoint, UnknownParameters) WITHOUT running estimateModel().
 * Retiring estimateModel end-to-end is the next step.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosLiveWiringTest {

	private static final double MAL = -1.53263947069191;
	private static final double BHAT = 703827.708987292;
	private static int failures = 0;

	public static void main(String[] args) {
		NetworkAdjustment net = new NetworkAdjustment();

		// stable stations (give datum via stochastic constraints)
		Point2D s1 = new Point2D("S1", 295800.0, 266200.0);   // (X=N, Y=E) JAG3D slot order
		Point2D s2 = new Point2D("S2", 295600.0, 266400.0);
		s1.setStdXApriori(0.005); s1.setStdYApriori(0.005);
		s2.setStdXApriori(0.005); s2.setStdYApriori(0.005);

		// one dynamic group: shared intercept + one epoch position on the line
		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", MAL, BHAT);
		double eD = 266198.0;                 // Easting (free, Y slot)
		double nD = MAL * eD + BHAT;          // derived Northing (X slot)
		DynamicPoint2D d = new DynamicPoint2D("VPW300(4,N,589)", nD, eD, intercept, 589, +1, 4, true);

		// field observations (auto-register on their points); give D >=2 obs
		Direction          dir1 = new Direction(1, s1, d, 0, 0, 0.0, 0.003, 0);
		HorizontalDistance dis1 = new HorizontalDistance(2, s1, d, 0, 0, 0.0, 0.003, 0);
		Direction          dir2 = new Direction(3, s2, d, 0, 0, 0.0, 0.003, 0);

		// link the shared intercept to the field observations touching the group
		intercept.setObservation(dir1);
		intercept.setObservation(dis1);
		intercept.setObservation(dir2);

		// --- live acceptance into the real NetworkAdjustment ---
		checkTrue ("addStochasticPoint(S1)",            net.addStochasticPoint(s1, null));
		checkTrue ("addStochasticPoint(S2)",            net.addStochasticPoint(s2, null));
		checkTrue ("addNewPoint(dynamic D)",            net.addNewPoint(d, null));
		checkTrue ("addAdditionalUnknownParameter(b̂) accepted (linked)",
		                                                net.addAdditionalUnknownParameter(intercept));

		// the blocker-#3 gate itself: an UNLINKED intercept must be rejected
		BestFitLineIntercept empty = new BestFitLineIntercept("EMPTY", MAL, BHAT);
		checkFalse("unlinked intercept rejected (obs==0)",
		                                                net.addAdditionalUnknownParameter(empty));

		// --- live column layout ---
		// NOTE: stochastic points are column-allocated only inside estimateModel()
		// (addStochasticPointsAndStochasticDeflectionToModel), so at wiring time
		// only the free unknowns added immediately are present: D (1) + b̂ (1).
		int cols = net.getUnknownParameters().columnsInJacobi();
		checkInt ("immediate unknown columns (D:1 + b̂:1)", cols, 2);
		checkInt ("dynamic D occupies col 0",          d.getColInJacobiMatrix(), 0);
		checkInt ("intercept b̂ at col 1 (1 col after D)", intercept.getColInJacobiMatrix(), 1);
		checkInt ("b̂ - D column gap == 1 (D is one column)",
		                                                intercept.getColInJacobiMatrix() - d.getColInJacobiMatrix(), 1);

		System.out.println("\n=================================================");
		if (failures == 0) System.out.println("LIVE WIRING OK — intercept is a live unknown; dynamic point = 1 column");
		else { System.out.println(failures + " CHECK(S) FAILED"); System.exit(1); }
	}

	private static void checkTrue(String w, boolean v)  { report(w, v, true); }
	private static void checkFalse(String w, boolean v) { report(w, !v, false); }
	private static void report(String w, boolean ok, boolean want) {
		if (!ok) failures++;
		System.out.printf("  [%s] %-48s (returned %b)%n", ok ? "PASS" : "FAIL", w, want == ok ? want : !want);
	}
	private static void checkInt(String w, int got, int exp) {
		boolean ok = got == exp; if (!ok) failures++;
		System.out.printf("  [%s] %-48s got=%d expected=%d%n", ok ? "PASS" : "FAIL", w, got, exp);
	}
}
