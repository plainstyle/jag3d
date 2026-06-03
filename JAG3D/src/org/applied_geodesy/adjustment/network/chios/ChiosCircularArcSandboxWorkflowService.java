/***********************************************************************
 * CHIOS Stage 14G: circular arc sandbox workflow service.
 *
 * Chains ChiosCircularArcReadOnlyPreviewAdapter (read-only preview) with
 * ChiosCircularArcWriteBackService (sandbox writeback) into a single
 * end-to-end operation.
 *
 * THE RAW NETWORK IS NEVER MUTATED.  Only the explicitly supplied
 * sandboxTargetPoints list receives written coordinates.
 *
 * SAFETY GATES — all rejected before any mutation:
 *   (a) targetMode is null or not TargetMode.SANDBOX
 *   (b) rawNetwork, arc, expectedAlignmentId, dynamicPointSpecs, or
 *       sandboxTargetPoints is null / empty
 *   (c) expectedAlignmentId does not equal arc.getAlignmentName()
 *   (d) any dynamic spec names a point absent from rawNetwork
 *   (e) any arc-involving raw observation has an unsupported type
 *   (f) the arc preview does not converge
 *   (g) any expected dynamic point id is absent from sandboxTargetPoints
 *
 * PRODUCTION WRITEBACK remains disabled:
 *   ChiosAlignmentCapability.supportsWriteback(arc) = false (unchanged)
 *   ChiosReadWriteAdapterWorkflowService rejects arc alignments (unchanged)
 *   ChiosGuiWorkflowService rejects arc alignments (unchanged)
 *
 * COORDINATE CONVENTION (identical throughout CHIOS):
 *   CHIOS Northing (N) → JAG3D X slot
 *   CHIOS Easting  (E) → JAG3D Y slot
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.List;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.point.Point;

public final class ChiosCircularArcSandboxWorkflowService {

	private ChiosCircularArcSandboxWorkflowService() {
	}

	// ====================================================================
	// Result
	// ====================================================================

	public static final class Result {

		private final ChiosArcPreviewResult previewResult;
		private final boolean writebackSucceeded;

		Result(ChiosArcPreviewResult previewResult, boolean writebackSucceeded) {
			this.previewResult = previewResult;
			this.writebackSucceeded = writebackSucceeded;
		}

		/** The converged arc preview result; never null when execute() returns. */
		public ChiosArcPreviewResult getPreviewResult() {
			return this.previewResult;
		}

		/** True if the sandbox writeback completed without error. */
		public boolean isWritebackSucceeded() {
			return this.writebackSucceeded;
		}

		/** Convenience: true when the preview converged (delegates to previewResult). */
		public boolean isPreviewConverged() {
			return this.previewResult != null && this.previewResult.isConverged();
		}
	}

	// ====================================================================
	// Entry point
	// ====================================================================

	/**
	 * Runs the full circular arc sandbox workflow:
	 *
	 * (1) Validates all inputs; rejects immediately if targetMode is not SANDBOX.
	 * (2) Runs read-only preview via ChiosCircularArcReadOnlyPreviewAdapter —
	 *     rawNetwork is never mutated regardless of outcome.
	 * (3) Rejects with no mutation if the preview did not converge.
	 * (4) Writes derived E/N into sandboxTargetPoints via
	 *     ChiosCircularArcWriteBackService — only those points are written.
	 * (5) Returns a Result encapsulating the converged preview and writeback flag.
	 *
	 * @param rawNetwork           raw JAG3D network to inspect (never mutated)
	 * @param arc                  circular arc alignment geometry
	 * @param expectedAlignmentId  must equal arc.getAlignmentName()
	 * @param dynamicPointSpecs    explicit (pointName → initialChainage) specs
	 * @param sandboxTargetPoints  explicit sandbox point list to receive E/N
	 * @param targetMode           must be TargetMode.SANDBOX
	 * @return Result with converged preview and writeback confirmation
	 * @throws IllegalArgumentException null/empty inputs, alignment-id mismatch,
	 *         missing dynamic spec, unsupported observation, or missing target point
	 * @throws IllegalStateException    if the preview does not converge
	 */
	public static Result execute(
			NetworkAdjustment rawNetwork,
			ChiosCircularArcAlignment arc,
			String expectedAlignmentId,
			List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> dynamicPointSpecs,
			List<? extends Point> sandboxTargetPoints,
			ChiosCircularArcWriteBackService.TargetMode targetMode) {

		// (a) Sandbox target mode must be declared explicitly — checked first so
		//     the caller cannot bypass it by providing other invalid arguments.
		if (targetMode == null)
			throw new IllegalArgumentException(
					"targetMode must not be null; "
					+ "pass ChiosCircularArcWriteBackService.TargetMode.SANDBOX explicitly");

		// (b) Null / empty input guards
		if (rawNetwork == null)
			throw new IllegalArgumentException("rawNetwork must not be null");
		if (arc == null)
			throw new IllegalArgumentException("arc must not be null");
		if (expectedAlignmentId == null || expectedAlignmentId.isEmpty())
			throw new IllegalArgumentException(
					"expectedAlignmentId must not be null or empty");
		if (dynamicPointSpecs == null || dynamicPointSpecs.isEmpty())
			throw new IllegalArgumentException(
					"dynamicPointSpecs must not be null or empty");
		if (sandboxTargetPoints == null)
			throw new IllegalArgumentException("sandboxTargetPoints must not be null");

		// (c–e) Run read-only preview.  May throw IllegalArgumentException for:
		//   alignment-id mismatch, missing dynamic-point spec, or unsupported
		//   observation type.  rawNetwork is never mutated on any path.
		ChiosArcPreviewResult previewResult =
				ChiosCircularArcReadOnlyPreviewAdapter.preview(
						rawNetwork, arc, expectedAlignmentId, dynamicPointSpecs);

		// (f) Convergence guard — no sandbox target is written if preview failed.
		if (!previewResult.isConverged())
			throw new IllegalStateException(
					"Circular arc preview did not converge; "
					+ "sandbox writeback rejected (alignment: '"
					+ expectedAlignmentId + "')");

		// (g) Write into sandbox target only.  ChiosCircularArcWriteBackService
		//     verifies every dynamic point id is present before any mutation.
		ChiosCircularArcWriteBackService.write(
				previewResult, expectedAlignmentId,
				sandboxTargetPoints, targetMode);

		return new Result(previewResult, true);
	}
}
