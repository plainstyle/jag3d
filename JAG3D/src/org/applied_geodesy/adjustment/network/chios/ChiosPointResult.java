/***********************************************************************
 * CHIOS Stage 7: result record for one adjusted dynamic point.
 *
 * Stores post-solve values extracted from DynamicPoint2D without touching
 * or overwriting any original JAG3D point coordinates.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosPointResult {
	private final String pointName;
	private final String groupName;
	private final double chainage;
	private final double originalEasting;
	private final double originalNorthing;
	private final double adjustedEasting;
	private final double derivedNorthing;
	private final double sigmaEasting;
	private final boolean converged;

	ChiosPointResult(
			String pointName,
			String groupName,
			double chainage,
			double adjustedEasting,
			double derivedNorthing,
			double sigmaEasting,
			boolean converged) {
		this(pointName, groupName, chainage,
				Double.NaN, Double.NaN,
				adjustedEasting, derivedNorthing,
				sigmaEasting, converged);
	}

	ChiosPointResult(
			String pointName,
			String groupName,
			double chainage,
			double originalEasting,
			double originalNorthing,
			double adjustedEasting,
			double derivedNorthing,
			double sigmaEasting,
			boolean converged) {
		this.pointName = pointName;
		this.groupName = groupName;
		this.chainage = chainage;
		this.originalEasting = originalEasting;
		this.originalNorthing = originalNorthing;
		this.adjustedEasting = adjustedEasting;
		this.derivedNorthing = derivedNorthing;
		this.sigmaEasting = sigmaEasting;
		this.converged = converged;
	}

	public String getPointName() {
		return this.pointName;
	}

	public String getGroupName() {
		return this.groupName;
	}

	public double getChainage() {
		return this.chainage;
	}

	public double getOriginalEasting() {
		return this.originalEasting;
	}

	public double getOriginalNorthing() {
		return this.originalNorthing;
	}

	public double getAdjustedEasting() {
		return this.adjustedEasting;
	}

	public double getDerivedNorthing() {
		return this.derivedNorthing;
	}

	/** Sigma of the adjusted Easting; negative means not yet estimated. */
	public double getSigmaEasting() {
		return this.sigmaEasting;
	}

	public boolean isConverged() {
		return this.converged;
	}

	@Override
	public String toString() {
		return String.format("ChiosPointResult{point=%s, group=%s, ch=%.1f, E0=%.6f, N0=%.6f, E=%.6f, N=%.6f, sigE=%.6f, conv=%b}",
				this.pointName, this.groupName, this.chainage,
				this.originalEasting, this.originalNorthing,
				this.adjustedEasting, this.derivedNorthing, this.sigmaEasting, this.converged);
	}
}
