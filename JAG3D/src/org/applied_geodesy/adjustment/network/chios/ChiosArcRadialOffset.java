/***********************************************************************
 * CHIOS Stage 14A: shared radial offset for a circular arc dynamic group.
 *
 * Analogous in role to BestFitLineIntercept for the straight-line model.
 * One instance is shared across every dynamic point in the same arc group.
 * It represents the signed lateral displacement d from the nominal arc
 * centre-line, using the same sign convention as ChiosCircularArcAlignment:
 *   CCW arc: positive d → inward (ρ = R − d < R)
 *   CW  arc: positive d → outward (ρ = R + d > R)
 *
 * This is a mathematical foundation class (Stage 14A). It is NOT yet wired
 * into the JAG3D unknown-parameter machinery or the production adjustment
 * solver. That wiring is deferred to a later stage.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosArcRadialOffset {

	private final String groupId;
	private double value;

	public ChiosArcRadialOffset(String groupId, double initialValue) {
		if (groupId == null || groupId.trim().isEmpty())
			throw new IllegalArgumentException("groupId must not be empty");
		if (!Double.isFinite(initialValue))
			throw new IllegalArgumentException("initialValue must be finite");
		this.groupId = groupId.trim();
		this.value = initialValue;
	}

	public String getGroupId() {
		return this.groupId;
	}

	public double getValue() {
		return this.value;
	}

	public void setValue(double value) {
		if (!Double.isFinite(value))
			throw new IllegalArgumentException("value must be finite");
		this.value = value;
	}
}
