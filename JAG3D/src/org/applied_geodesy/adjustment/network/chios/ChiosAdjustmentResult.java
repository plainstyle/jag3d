/***********************************************************************
 * CHIOS Stage 7: top-level result container for one CHIOS adjustment run.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChiosAdjustmentResult {
	private final boolean converged;
	private final double maxAbsDx;
	private final List<ChiosGroupResult> groupResults;

	ChiosAdjustmentResult(boolean converged, double maxAbsDx, List<ChiosGroupResult> groupResults) {
		this.converged = converged;
		this.maxAbsDx = maxAbsDx;
		this.groupResults = Collections.unmodifiableList(new ArrayList<ChiosGroupResult>(groupResults));
	}

	public boolean isConverged() {
		return this.converged;
	}

	public double getMaxAbsDx() {
		return this.maxAbsDx;
	}

	public List<ChiosGroupResult> getGroupResults() {
		return this.groupResults;
	}

	/** Convenience: all point results across all groups, in group order. */
	public List<ChiosPointResult> getAllPointResults() {
		List<ChiosPointResult> all = new ArrayList<ChiosPointResult>();
		for (ChiosGroupResult group : this.groupResults)
			all.addAll(group.getPointResults());
		return Collections.unmodifiableList(all);
	}

	@Override
	public String toString() {
		return String.format("ChiosAdjustmentResult{converged=%b, maxDx=%.3e, groups=%d}",
				this.converged, this.maxAbsDx, this.groupResults.size());
	}
}
