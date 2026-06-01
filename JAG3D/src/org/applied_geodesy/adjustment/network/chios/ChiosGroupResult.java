/***********************************************************************
 * CHIOS Stage 7: result record for one adjusted dynamic group.
 *
 * Aggregates the shared intercept (bHat) and all per-point results for
 * one BestFitLineIntercept group (e.g. VPW300).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChiosGroupResult {
	private final String groupName;
	private final double bHat;
	private final double sigmaBHat;
	private final int sourceObservationCount;
	private final List<ChiosPointResult> pointResults;
	private final boolean converged;

	ChiosGroupResult(
			String groupName,
			double bHat,
			double sigmaBHat,
			int sourceObservationCount,
			List<ChiosPointResult> pointResults,
			boolean converged) {
		this.groupName = groupName;
		this.bHat = bHat;
		this.sigmaBHat = sigmaBHat;
		this.sourceObservationCount = sourceObservationCount;
		this.pointResults = Collections.unmodifiableList(new ArrayList<ChiosPointResult>(pointResults));
		this.converged = converged;
	}

	public String getGroupName() {
		return this.groupName;
	}

	public double getBHat() {
		return this.bHat;
	}

	/** Sigma of bHat; negative means not yet estimated. */
	public double getSigmaBHat() {
		return this.sigmaBHat;
	}

	public int getSourceObservationCount() {
		return this.sourceObservationCount;
	}

	public List<ChiosPointResult> getPointResults() {
		return this.pointResults;
	}

	public boolean isConverged() {
		return this.converged;
	}

	@Override
	public String toString() {
		return String.format("ChiosGroupResult{group=%s, bHat=%.6f, sigBHat=%.6f, nObs=%d, nPts=%d, conv=%b}",
				this.groupName, this.bHat, this.sigmaBHat,
				this.sourceObservationCount, this.pointResults.size(), this.converged);
	}
}
