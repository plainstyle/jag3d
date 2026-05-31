/***********************************************************************
 * Chios extension to JAG3D — coordinate-partial scatter helper
 *
 * Centralises the ONE transform that distinguishes the four theoretical
 * "cases" (Dynamic_network_theory Part 8.2–8.5). Instead of cloning the
 * observation classes four times, every site in NetworkAdjustment that
 * currently inlines the  col++, col++  scatter calls scatterStart/scatterEnd.
 *
 * For an ORDINARY point: identity scatter (∂f/∂E at col, ∂f/∂N at col+1).
 * For a DynamicPoint2D: the T-chain (Part 8.3)
 *      ∂f/∂E_{Dj,k} = ∂f/∂E_raw + m_al * ∂f/∂N_raw   -> per-epoch E column
 *      ∂f/∂b̂_Dj     =            ∂f/∂N_raw           -> SHARED intercept column
 *
 * CONVENTION: diffE / diffN below are JAG3D's diffX_,diffY_ AFTER mapping
 * to the theory's (E, N). Confirm the X/Y<->E/N mapping ONCE, here, so the
 * whole codebase stays consistent.
 *
 * CORRECTNESS NOTE (Case 4, same group on both ends): the intercept column
 * may receive a contribution from BOTH endpoints within the SAME row. The
 * write into the intercept column MUST therefore be ADDITIVE, never a plain
 * set/overwrite (theory Part 8.5: "Sum them"). Callers using Matrix.set for
 * ordinary points must use add for the intercept column.
 *
 * GPL v3 (inherits JAG3D's licence; consultancy-only use).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;

public final class DynamicScatter {

	private DynamicScatter() {}

	/** Functional sink for one (column, value) contribution; impl must ADD. */
	public interface Sink {
		void add(int col, double value);
	}

	/**
	 * Scatter the planimetric partials of one endpoint into the design row.
	 *
	 * @param p     the endpoint (ordinary Point2D/3D or DynamicPoint2D)
	 * @param baseCol p.getColInJacobiMatrix()  (>=0 already checked by caller)
	 * @param diffE partial w.r.t. Easting   (JAG3D diffX_,diffY_ mapped to E)
	 * @param diffN partial w.r.t. Northing  (JAG3D diffX_,diffY_ mapped to N)
	 * @param sink  additive writer into the matrix row
	 */
	public static void scatter(Point p, int baseCol, double diffE, double diffN, Sink sink) {
		if (p instanceof DynamicPoint2D) {
			DynamicPoint2D dp = (DynamicPoint2D) p;
			double mal  = dp.getMalSlope();
			int    colB = dp.getInterceptColInJacobiMatrix();   // shared, non-adjacent

			sink.add(baseCol, diffE + mal * diffN);             // per-epoch Easting
			if (colB >= 0)
				sink.add(colB, diffN);                          // shared intercept (ADD!)
		}
		else {
			// ordinary point: identity scatter, columns are adjacent
			sink.add(baseCol,     diffE);
			sink.add(baseCol + 1, diffN);
		}
	}
}
