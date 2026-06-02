/***********************************************************************
 * Immutable CHIOS alignment projection result.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosAlignmentProjection {
	private final String alignmentName;
	private final double inputNorthing;
	private final double inputEasting;
	private final double projectedNorthing;
	private final double projectedEasting;
	private final double freeCoordinate;
	private final double chainage;
	private final double signedOffset;

	ChiosAlignmentProjection(
			String alignmentName,
			double inputNorthing,
			double inputEasting,
			double projectedNorthing,
			double projectedEasting,
			double freeCoordinate,
			double chainage,
			double signedOffset) {
		this.alignmentName = alignmentName;
		this.inputNorthing = inputNorthing;
		this.inputEasting = inputEasting;
		this.projectedNorthing = projectedNorthing;
		this.projectedEasting = projectedEasting;
		this.freeCoordinate = freeCoordinate;
		this.chainage = chainage;
		this.signedOffset = signedOffset;
	}

	public String getAlignmentName() {
		return this.alignmentName;
	}

	public double getInputNorthing() {
		return this.inputNorthing;
	}

	public double getInputEasting() {
		return this.inputEasting;
	}

	public double getProjectedNorthing() {
		return this.projectedNorthing;
	}

	public double getProjectedEasting() {
		return this.projectedEasting;
	}

	public double getFreeCoordinate() {
		return this.freeCoordinate;
	}

	public double getChainage() {
		return this.chainage;
	}

	public double getSignedOffset() {
		return this.signedOffset;
	}
}
