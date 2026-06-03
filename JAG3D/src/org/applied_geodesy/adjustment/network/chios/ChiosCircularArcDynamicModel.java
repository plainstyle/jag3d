/***********************************************************************
 * CHIOS Stage 14A: circular arc dynamic parameterisation model.
 *
 * Models one dynamic point on a circular arc using exactly TWO unknowns,
 * preserving the structural parallel with the straight-line model:
 *
 *   Straight-line model (for reference):
 *     per-epoch unknown : Easting E_k         (free coordinate)
 *     shared unknown    : line intercept b̂    (BestFitLineIntercept)
 *     derived           : Northing N = m·E + b̂
 *
 *   Circular arc model (this class):
 *     per-epoch unknown : arc chainage s_k    (ChiosCircularArcDynamicModel.chainage)
 *     shared unknown    : radial offset d     (ChiosArcRadialOffset)
 *     derived           : Easting  E = Ec + ρ·cos(θ)
 *                         Northing N = Nc + ρ·sin(θ)
 *   where:
 *     θ   = startAngle + dir·s/R         (angle at chainage s)
 *     ρ   = R − dir·d                    (radial distance from arc centre)
 *     dir = +1 (CCW) / −1 (CW)
 *
 * CHOICE OF ALONG-ARC UNKNOWN — CHAINAGE over ANGLE:
 *   Chainage is the along-arc unknown (not angle) for three reasons:
 *   1. ChiosCircularArcAlignment.pointAt(chainage, offset) takes chainage
 *      directly, so the derived-coordinate computation is one method call.
 *   2. ChiosChainageObservationModel uses chainage as the observable
 *      throughout; the partial ∂chainage/∂s = 1 (trivial) rather than
 *      ∂chainage/∂θ = R.
 *   3. Chainage is the physically measured arc-length from the start, so
 *      approximate values are obtainable from the field survey.
 *
 * ANALYTICAL PARTIAL DERIVATIVES:
 *   Let dir = direction sign (+1 CCW, −1 CW), θ = startAngle + dir·s/R.
 *   ∂E/∂s = −dir · ρ · sin(θ) / R
 *   ∂N/∂s = +dir · ρ · cos(θ) / R
 *   ∂E/∂d = −dir · cos(θ)
 *   ∂N/∂d = −dir · sin(θ)
 *   At d=0 (on the nominal arc, ρ=R) these simplify to the unit tangent
 *   and inward unit normal of the arc.
 *
 * CONVENTION:
 *   CHIOS Easting = E, CHIOS Northing = N (this file uses E/N throughout).
 *   JAG3D stores planimetric points as (X=Northing, Y=Easting).
 *
 * PRODUCTION SAFETY: this class is a mathematical foundation (Stage 14A).
 *   It is NOT wired into the JAG3D unknown-parameter machinery or the
 *   production adjustment solver. ChiosAlignmentCapability.supportsLiveAdjustment()
 *   returns false for ChiosCircularArcAlignment — that gate remains intact.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosCircularArcDynamicModel {

	private static final double TWO_PI = 2.0 * Math.PI;

	// Arc geometry — immutable, shared across all epochs of this group.
	private final ChiosCircularArcAlignment arc;

	// Per-epoch primary unknown: arc chainage s_k (metres from arc start).
	// Analogous to Easting E_k in the straight-line model.
	private double chainage;

	// Shared group unknown: signed radial offset d from the nominal arc.
	// Analogous to BestFitLineIntercept b̂ in the straight-line model.
	private final ChiosArcRadialOffset radialOffset;

	public ChiosCircularArcDynamicModel(
			ChiosCircularArcAlignment arc,
			double chainage,
			ChiosArcRadialOffset radialOffset) {
		if (arc == null)
			throw new IllegalArgumentException("arc must not be null");
		if (radialOffset == null)
			throw new IllegalArgumentException("radialOffset must not be null");
		validateFinite(chainage, "chainage");
		validateChainageInBounds(arc, chainage);
		this.arc = arc;
		this.chainage = chainage;
		this.radialOffset = radialOffset;
	}

	public ChiosCircularArcAlignment getArc() {
		return this.arc;
	}

	// Per-epoch primary unknown.
	public double getChainage() {
		return this.chainage;
	}

	public void setChainage(double chainage) {
		validateFinite(chainage, "chainage");
		validateChainageInBounds(this.arc, chainage);
		this.chainage = chainage;
	}

	// Shared group unknown (analogous to bHat in the straight-line model).
	public ChiosArcRadialOffset getRadialOffset() {
		return this.radialOffset;
	}

	// Derived coordinates — NOT free unknowns.
	// E and N are fully determined by (chainage, radialOffset.getValue()).

	/** Derived Easting: E = Ec + ρ·cos(θ). NOT a free unknown. */
	public double getDerivedEasting() {
		return this.arc.pointAt(this.chainage, this.radialOffset.getValue()).getEasting();
	}

	/** Derived Northing: N = Nc + ρ·sin(θ). NOT a free unknown. */
	public double getDerivedNorthing() {
		return this.arc.pointAt(this.chainage, this.radialOffset.getValue()).getNorthing();
	}

	/** Arc angle θ = startAngle + dir·s/R at the current chainage, normalized to [0, 2π). */
	public double getAngle() {
		return computeAngle(this.chainage);
	}

	// ---- Analytical partial derivatives ------------------------------------

	/** ∂E/∂s = −dir · ρ · sin(θ) / R */
	public double dEastingDChainage() {
		int dir = directionSign();
		double angle = computeAngle(this.chainage);
		double rho = this.arc.getRadius() - dir * this.radialOffset.getValue();
		return -dir * rho * Math.sin(angle) / this.arc.getRadius();
	}

	/** ∂N/∂s = +dir · ρ · cos(θ) / R */
	public double dNorthingDChainage() {
		int dir = directionSign();
		double angle = computeAngle(this.chainage);
		double rho = this.arc.getRadius() - dir * this.radialOffset.getValue();
		return dir * rho * Math.cos(angle) / this.arc.getRadius();
	}

	/** ∂E/∂d = −dir · cos(θ) */
	public double dEastingDOffset() {
		return -directionSign() * Math.cos(computeAngle(this.chainage));
	}

	/** ∂N/∂d = −dir · sin(θ) */
	public double dNorthingDOffset() {
		return -directionSign() * Math.sin(computeAngle(this.chainage));
	}

	// ---- Private helpers ---------------------------------------------------

	private int directionSign() {
		return this.arc.getDirection() == ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE ? +1 : -1;
	}

	private double computeAngle(double s) {
		double raw = this.arc.getStartAngle() + directionSign() * s / this.arc.getRadius();
		double normalized = raw % TWO_PI;
		if (normalized < 0.0)
			normalized += TWO_PI;
		if (normalized >= TWO_PI)
			normalized -= TWO_PI;
		return normalized;
	}

	private static void validateChainageInBounds(ChiosCircularArcAlignment arc, double chainage) {
		// Delegates to arc.pointAt which applies chainageWithinLimits internally.
		// Zero offset isolates the chainage bound check from offset concerns.
		try {
			arc.pointAt(chainage, 0.0);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException(
					"Chainage " + chainage + " is outside the arc [0, " + arc.getLength() + "]: "
					+ e.getMessage());
		}
	}

	private static void validateFinite(double value, String name) {
		if (!Double.isFinite(value))
			throw new IllegalArgumentException(name + " must be finite");
	}
}
