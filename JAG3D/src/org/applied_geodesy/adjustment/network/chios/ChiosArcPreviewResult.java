/***********************************************************************
 * CHIOS Stage 14D/14E: immutable result container for a circular arc preview.
 *
 * Holds all information needed to inspect a converged circular arc
 * preview without touching or referencing any raw JAG3D network object.
 * No writeback path is attached to this result; it is preview-only.
 *
 * Stage 14E adds alignmentId so the backend sandbox writeback service can
 * verify the result was produced for the expected alignment before writing.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChiosArcPreviewResult {

	private final boolean converged;
	private final String alignmentId;
	private final double sharedRadialOffset;
	private final List<ArcPointPreviewResult> pointResults;

	ChiosArcPreviewResult(
			boolean converged,
			String alignmentId,
			double sharedRadialOffset,
			List<ArcPointPreviewResult> pointResults) {
		this.converged = converged;
		this.alignmentId = alignmentId;
		this.sharedRadialOffset = sharedRadialOffset;
		this.pointResults = Collections.unmodifiableList(
				new ArrayList<ArcPointPreviewResult>(pointResults));
	}

	/** True if the arc adjustment converged (ERROR_FREE_ESTIMATION). */
	public boolean isConverged() {
		return this.converged;
	}

	/**
	 * Alignment name that produced this result (from ChiosCircularArcAlignment).
	 * Used by ChiosCircularArcWriteBackService to verify the correct result
	 * is applied to the correct target before any mutation occurs.
	 */
	public String getAlignmentId() {
		return this.alignmentId;
	}

	/** Adjusted shared radial offset d (metres from nominal arc). */
	public double getSharedRadialOffset() {
		return this.sharedRadialOffset;
	}

	/** Per-dynamic-point results in the order they were added to the project. */
	public List<ArcPointPreviewResult> getPointResults() {
		return this.pointResults;
	}

	// ---- Per-point result --------------------------------------------------

	public static final class ArcPointPreviewResult {

		private final String dynamicPointId;
		private final double originalChainage;
		private final double adjustedChainage;
		private final double derivedEasting;
		private final double derivedNorthing;

		ArcPointPreviewResult(
				String dynamicPointId,
				double originalChainage,
				double adjustedChainage,
				double derivedEasting,
				double derivedNorthing) {
			this.dynamicPointId   = dynamicPointId;
			this.originalChainage = originalChainage;
			this.adjustedChainage = adjustedChainage;
			this.derivedEasting   = derivedEasting;
			this.derivedNorthing  = derivedNorthing;
		}

		/** JAG3D point name used as the dynamic point identifier. */
		public String getDynamicPointId() {
			return this.dynamicPointId;
		}

		/** Arc chainage at the start of the solve (approximate value). */
		public double getOriginalChainage() {
			return this.originalChainage;
		}

		/** Arc chainage after convergence (adjusted value). */
		public double getAdjustedChainage() {
			return this.adjustedChainage;
		}

		/**
		 * Derived Easting: E = Ec + ρ·cos(θ).
		 * CHIOS convention: Easting = E (JAG3D Y slot).
		 */
		public double getDerivedEasting() {
			return this.derivedEasting;
		}

		/**
		 * Derived Northing: N = Nc + ρ·sin(θ).
		 * CHIOS convention: Northing = N (JAG3D X slot).
		 */
		public double getDerivedNorthing() {
			return this.derivedNorthing;
		}

		@Override
		public String toString() {
			return String.format(
					"ArcPointPreviewResult{id=%s, s0=%.4f, s=%.4f, E=%.6f, N=%.6f}",
					this.dynamicPointId, this.originalChainage, this.adjustedChainage,
					this.derivedEasting, this.derivedNorthing);
		}
	}

	@Override
	public String toString() {
		return String.format(
				"ChiosArcPreviewResult{converged=%b, alignmentId=%s, radialOffset=%.6f, points=%d}",
				this.converged, this.alignmentId, this.sharedRadialOffset, this.pointResults.size());
	}
}
