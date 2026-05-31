/***********************************************************************
 * Chios extension to JAG3D — dynamic point (one epoch position)
 *
 * Represents ONE observed position D_j(num) of a dynamic group at one
 * epoch (Dynamic_network_theory Part 1.4). Unknowns contributed:
 *   - E_{Dj,k} : per-epoch Easting        -> THIS point's own coord column
 *   - b̂_Dj    : shared line intercept     -> the group's BestFitLineIntercept
 *                                             column (NON-adjacent, shared)
 * The Northing is DERIVED, not free:  N = m_al * E + b̂  (Part 1.3).
 *
 * The three ID fields  A(ModNo, N|S, num)  e.g. VPW300(4, N, 589) map to:
 *   groupId  = "VPW300"  (the Point name / group)
 *   moduleNo = 4
 *   northSide= true  (N) / false (S)
 *   num      = 589   (expansion-gap value, mm) — KNOWN per epoch, not a parameter
 *
 * GPL v3 (inherits JAG3D's licence; consultancy-only use).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.point;

import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;

public class DynamicPoint2D extends Point2D {

	// Shared across every epoch position of the same dynamic group.
	private final BestFitLineIntercept intercept;

	// Known expansion-gap value (mm) for THIS epoch — the third ID field.
	// Enters chainage observations as Δnum (Part 9); never an unknown.
	private final double num;

	// Case sign σ_j: +1 North extent / -1 South extent (Part 2.3).
	// Fixed once at the start and held constant — the side of the fixed pier
	// is physically invariant, so it is stored, not re-derived from noisy x0.
	private final int caseSign;

	// Metadata carried by the ID.
	private final int moduleNo;
	private final boolean northSide;

	/**
	 * NOTE — CONFIRM BEFORE WIRING: JAG3D's planimetric convention
	 * (which of X/Y is Easting) vs the theory's (E, N). Getting this
	 * backwards silently corrupts the T-chain. Pass coordinates in JAG3D's
	 * own order; treat "Easting" below as the free coordinate and the other
	 * as the derived one consistently with that convention.
	 */
	public DynamicPoint2D(String id, double x, double y,
	                      BestFitLineIntercept intercept,
	                      double num, int caseSign,
	                      int moduleNo, boolean northSide) {
		super(id, x, y);
		this.intercept = intercept;
		this.num       = num;
		this.caseSign  = caseSign;
		this.moduleNo  = moduleNo;
		this.northSide = northSide;
	}

	public BestFitLineIntercept getIntercept() {
		return this.intercept;
	}

	/** Alignment slope m_al of this point's group (read from the shared intercept). */
	public double getMalSlope() {
		return this.intercept.getMalSlope();
	}

	public double getNum() {
		return this.num;
	}

	public int getCaseSign() {
		return this.caseSign;
	}

	public int getModuleNo() {
		return this.moduleNo;
	}

	public boolean isNorthSide() {
		return this.northSide;
	}

	/**
	 * Column of the SHARED intercept b̂_Dj. This is NOT adjacent to this
	 * point's own coordinate column — the col++ adjacency that the assembly
	 * loop assumes for ordinary points does not hold here.
	 */
	public int getInterceptColInJacobiMatrix() {
		return this.intercept.getColInJacobiMatrix();
	}

	/**
	 * CONVENTION (encoded once): Easting is the FREE coordinate, stored in Y;
	 * Northing is DERIVED, stored in X, via X = m_al*Y + b̂ (theory N = m_al*E + b̂).
	 * Confirm this matches JAG3D's planimetric convention against VPW300 before trusting numbers.
	 */
	public double getEasting() {
		return this.getY();
	}

	/** Recompute and store the derived Northing from the current Easting and shared intercept. */
	public void updateDerivedNorthing() {
		this.setX(this.getMalSlope() * this.getY() + this.intercept.getValue());
	}

	@Override
	public ParameterType getParameterType() {
		// ONE per-epoch coordinate column (Easting). The shared intercept is a
		// separate additional unknown; the Northing is derived, not a column.
		return ParameterType.POINT2D_DYNAMIC;
	}
}
