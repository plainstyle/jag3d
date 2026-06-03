/***********************************************************************
 * CHIOS Stage 13C: explicit alignment capability check.
 *
 * Declares which capabilities a given ChiosAlignment instance supports at
 * this stage of the CHIOS implementation.  The check is type-based and
 * explicit: no implicit defaults or silent fallbacks are introduced.
 *
 * Capabilities at Stage 13C:
 *
 *   STRAIGHT_LINE (ChiosStraightProjectSpec.AlignmentParameters)
 *     - configuration and persistence               ✓
 *     - registry construction                       ✓
 *     - projection and chainage geometry            ✓
 *     - live adjustment (preview, solve, writeback) ✓
 *     - GUI workflow                                ✓
 *
 *   CIRCULAR_ARC (ChiosCircularArcAlignment)
 *     - configuration and persistence               ✓
 *     - registry construction                       ✓
 *     - projection and chainage geometry            ✓
 *     - live adjustment (preview, solve, writeback) ✗  (not yet implemented)
 *     - GUI workflow                                ✗  (not yet implemented)
 *
 * The liveAdjustment check is inserted at the entry point of
 * ChiosReadWriteAdapterWorkflowService.preview() so that a circular arc
 * alignment configuration can never reach the straight-line-only solver,
 * produce a misleading result sidecar, or mutate the raw JAG3D network.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.Collection;

public final class ChiosAlignmentCapability {

	private ChiosAlignmentCapability() {
	}

	/**
	 * Returns true if the alignment supports live CHIOS adjustment, including
	 * preview, adjustment solve, result persistence, and raw-network writeback.
	 * Currently only straight-line AlignmentParameters qualifies.
	 *
	 * @throws IllegalArgumentException if alignment is null
	 */
	public static boolean supportsLiveAdjustment(ChiosAlignment alignment) {
		if (alignment == null)
			throw new IllegalArgumentException("Alignment must not be null");
		return alignment instanceof ChiosStraightProjectSpec.AlignmentParameters;
	}

	/**
	 * Throws UnsupportedOperationException if the alignment does not support
	 * live adjustment, with a message that names the alignment and its type.
	 *
	 * @throws IllegalArgumentException  if alignment is null
	 * @throws UnsupportedOperationException if live adjustment is not supported
	 */
	public static void requireAdjustmentSupport(ChiosAlignment alignment) {
		if (!supportsLiveAdjustment(alignment))
			throw new UnsupportedOperationException(
					"CHIOS alignment '" + alignment.getAlignmentName()
					+ "' (" + alignment.getClass().getSimpleName()
					+ ") does not yet support live adjustment");
	}

	/**
	 * Throws UnsupportedOperationException if any alignment in the collection
	 * does not support live adjustment.  The check visits alignments in
	 * iteration order and stops at the first unsupported one.
	 *
	 * @throws IllegalArgumentException  if alignments is null
	 * @throws UnsupportedOperationException if any alignment is unsupported
	 */
	public static void requireAdjustmentSupport(Collection<? extends ChiosAlignment> alignments) {
		if (alignments == null)
			throw new IllegalArgumentException("Alignments must not be null");
		for (ChiosAlignment alignment : alignments)
			requireAdjustmentSupport(alignment);
	}
}
