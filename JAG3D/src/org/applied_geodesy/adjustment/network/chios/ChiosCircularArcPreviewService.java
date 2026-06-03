/***********************************************************************
 * CHIOS Stage 14D: guarded circular arc preview service.
 *
 * Runs a circular arc preview/solve using an isolated ChiosArcProjectFactory
 * project.  The raw JAG3D network is NEVER accessed or mutated: the solve
 * operates entirely on the arc-specific NetworkAdjustment assembled by
 * ChiosArcProjectFactory, which has no connection to any external network.
 *
 * This service implements ChiosAlignmentCapability.supportsPreview() for
 * circular arc alignments.  It does NOT implement writeback; there is no
 * path from this service to any raw JAG3D point's setX0/setY0.
 *
 * A failed solve (non-convergence) throws IllegalStateException before any
 * ChiosArcPreviewResult is constructed, ensuring no misleading writeback-ready
 * object is ever returned to the caller.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.List;

import org.applied_geodesy.adjustment.EstimationStateType;

public final class ChiosCircularArcPreviewService {

	private ChiosCircularArcPreviewService() {
	}

	/**
	 * Runs a guarded preview on the supplied isolated arc project.
	 *
	 * Steps:
	 *  1. Snapshot the initial (approximate) chainages before the solve.
	 *  2. Solve the isolated arc network (no raw network involved).
	 *  3. If the solve does not converge, throw — no result is produced.
	 *  4. Collect adjusted chainages, derived E/N, and the shared radial
	 *     offset from the arc model, then package them into an immutable
	 *     ChiosArcPreviewResult.
	 *
	 * @param project  isolated arc project from ChiosArcProjectFactory
	 * @return         immutable preview result
	 * @throws IllegalArgumentException if project is null
	 * @throws IllegalStateException    if the arc adjustment does not converge
	 */
	public static ChiosArcPreviewResult preview(ChiosArcProjectFactory.ArcProject project) {
		if (project == null)
			throw new IllegalArgumentException("Arc project must not be null");

		List<ChiosArcProjectFactory.ArcDynamicPoint2D> dynPoints = project.getDynamicPoints();

		// Snapshot initial chainages before the solve so the "original" values
		// are available in the result even after the arc model is updated.
		double[] originalChainages = new double[dynPoints.size()];
		for (int i = 0; i < dynPoints.size(); i++)
			originalChainages[i] = dynPoints.get(i).getArcModel().getChainage();

		// Solve the isolated arc project.  This NetworkAdjustment has no
		// reference to any external raw JAG3D network and cannot mutate it.
		EstimationStateType state = project.getNetworkAdjustment().estimateModel();
		boolean converged = state == EstimationStateType.ERROR_FREE_ESTIMATION;

		// A failed solve must not produce a result — throw before constructing.
		if (!converged)
			throw new IllegalStateException(
					"Circular arc preview did not converge: " + state);

		// Collect results from the arc model.  No raw network is touched here.
		String alignmentId = project.getArc().getAlignmentName();
		double sharedOffset = project.getOffsetParam().getValue();
		List<ChiosArcPreviewResult.ArcPointPreviewResult> pointResults =
				new ArrayList<ChiosArcPreviewResult.ArcPointPreviewResult>();

		for (int i = 0; i < dynPoints.size(); i++) {
			ChiosArcProjectFactory.ArcDynamicPoint2D dp = dynPoints.get(i);
			ChiosCircularArcDynamicModel model = dp.getArcModel();
			pointResults.add(new ChiosArcPreviewResult.ArcPointPreviewResult(
					dp.getName(),
					originalChainages[i],
					model.getChainage(),
					model.getDerivedEasting(),
					model.getDerivedNorthing()));
		}

		return new ChiosArcPreviewResult(converged, alignmentId, sharedOffset, pointResults);
	}
}
