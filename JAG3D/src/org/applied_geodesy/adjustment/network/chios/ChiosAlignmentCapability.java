/***********************************************************************
 * CHIOS Stage 14D: explicit alignment capability check.
 *
 * Declares which capabilities a given ChiosAlignment instance supports.
 * The check is type-based and explicit: no implicit defaults or silent
 * fallbacks are introduced.
 *
 * Capabilities at Stage 14D:
 *
 *   STRAIGHT_LINE (ChiosStraightProjectSpec.AlignmentParameters)
 *     - configuration and persistence               ✓  supportsConfiguration
 *     - registry construction / geometry            ✓  supportsGeometry
 *     - preview / solve                             ✓  supportsPreview
 *     - raw-network writeback                       ✓  supportsWriteback
 *     - GUI workflow                                ✓  (ChiosGuiWorkflowService)
 *
 *   CIRCULAR_ARC (ChiosCircularArcAlignment)
 *     - configuration and persistence               ✓  supportsConfiguration
 *     - registry construction / geometry            ✓  supportsGeometry
 *     - preview / solve                             ✓  supportsPreview
 *     - raw-network writeback                       ✗  supportsWriteback = false
 *     - GUI confirm/writeback                       ✗  (not yet implemented)
 *
 * The liveAdjustment check (= writeback gate) remains inserted at the
 * entry point of ChiosReadWriteAdapterWorkflowService.preview() so that
 * a circular arc configuration can never reach the straight-line-only
 * solver, produce a misleading result sidecar, or mutate the raw network.
 *
 * The guarded circular arc preview path is ChiosCircularArcPreviewService,
 * which uses an isolated ChiosArcProjectFactory.ArcProject and never
 * touches any raw JAG3D network.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.Collection;

public final class ChiosAlignmentCapability {

	private ChiosAlignmentCapability() {
	}

	// ---- Configuration support ---------------------------------------------

	/**
	 * Returns true if the alignment supports CHIOS configuration, persistence,
	 * and registry construction.  All non-null alignments qualify.
	 *
	 * @throws IllegalArgumentException if alignment is null
	 */
	public static boolean supportsConfiguration(ChiosAlignment alignment) {
		if (alignment == null)
			throw new IllegalArgumentException("Alignment must not be null");
		return true;
	}

	// ---- Geometry support --------------------------------------------------

	/**
	 * Returns true if the alignment supports projection and chainage geometry.
	 * All non-null alignments qualify.
	 *
	 * @throws IllegalArgumentException if alignment is null
	 */
	public static boolean supportsGeometry(ChiosAlignment alignment) {
		if (alignment == null)
			throw new IllegalArgumentException("Alignment must not be null");
		return true;
	}

	// ---- Preview / solve support -------------------------------------------

	/**
	 * Returns true if the alignment supports a guarded CHIOS preview/solve.
	 *
	 * Straight-line alignments use ChiosReadWriteAdapterWorkflowService.preview().
	 * Circular arc alignments use ChiosCircularArcPreviewService.preview() with
	 * an isolated ChiosArcProjectFactory.ArcProject; they never reach the
	 * straight-line-only solver and never mutate any raw JAG3D network.
	 *
	 * All non-null alignments currently qualify.
	 *
	 * @throws IllegalArgumentException if alignment is null
	 */
	public static boolean supportsPreview(ChiosAlignment alignment) {
		if (alignment == null)
			throw new IllegalArgumentException("Alignment must not be null");
		return true;
	}

	// ---- Writeback support -------------------------------------------------

	/**
	 * Returns true if the alignment supports raw-network writeback after a
	 * successful CHIOS adjustment.  Only straight-line AlignmentParameters
	 * qualifies; circular arc writeback remains disabled.
	 *
	 * @throws IllegalArgumentException if alignment is null
	 */
	public static boolean supportsWriteback(ChiosAlignment alignment) {
		if (alignment == null)
			throw new IllegalArgumentException("Alignment must not be null");
		return alignment instanceof ChiosStraightProjectSpec.AlignmentParameters;
	}

	// ---- Legacy live-adjustment gate (= writeback gate) --------------------

	/**
	 * Returns true if the alignment supports live CHIOS adjustment, including
	 * preview, adjustment solve, result persistence, and raw-network writeback.
	 * Currently only straight-line AlignmentParameters qualifies.
	 *
	 * This method is unchanged from Stage 13C and controls the production
	 * writeback gate in ChiosReadWriteAdapterWorkflowService.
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
