/***********************************************************************
 * CHIOS Stage 10B: lightweight observation group for chainage rows.
 *
 * Extends ObservationGroup without any additional-unknown-parameter
 * machinery (no Scale, ZeroPointOffset, Orientation, etc.).
 * Required so that NetworkAdjustment.getCorrectionVector() can call
 * observationGroup.numberOfAdditionalUnknownParameter() without NPE.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.network.Epoch;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.observation.group.ObservationGroup;

public final class ChiosChainageObservationGroup extends ObservationGroup {

	public ChiosChainageObservationGroup(int id) {
		super(id, 1.0, 0.0, 0.0, Epoch.REFERENCE);
	}

	@Override
	public void add(Observation observation) {
		if (!(observation instanceof ChiosChainageObservation))
			throw new IllegalArgumentException(
				"ChiosChainageObservationGroup accepts only ChiosChainageObservation, got: "
				+ observation.getClass().getName());
		super.add(observation);
	}

	/** No additional unknown parameters for chainage rows. */
	@Override
	public int numberOfAdditionalUnknownParameter() {
		return 0;
	}
}
