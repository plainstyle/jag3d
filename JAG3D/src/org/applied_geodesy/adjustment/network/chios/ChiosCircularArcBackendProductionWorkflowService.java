/***********************************************************************
 * CHIOS Stage 14H: guarded circular arc backend production writeback service.
 *
 * Provides an explicitly guarded backend-only path to write a converged
 * circular arc preview result back into the same raw JAG3D NetworkAdjustment
 * that was previewed.
 *
 * This service is NOT a GUI writeback path.  It MUST NOT be called from
 * ChiosGuiWorkflowService or from ChiosReadWriteAdapterWorkflowService.
 *
 * TWO ENTRY POINTS:
 *   execute()        — full workflow: read-only preview, then writeback into
 *                      rawNetwork's own dynamic points.
 *   writeToNetwork() — writeback only: writes a pre-built converged preview
 *                      result into a raw network (for staged workflows/tests).
 *
 * SAFETY GATES for execute() — all rejected before any mutation:
 *   (a) productionGuard must be PRODUCTION_BACKEND_CONFIRMED (not null)
 *   (b) rawNetwork, arc, expectedAlignmentId, dynamicPointSpecs must not be
 *       null or empty
 *   (c) expectedAlignmentId must equal arc.getAlignmentName()
 *   (d) every dynamic spec must name a point present in rawNetwork
 *   (e) arc-involving observations must be Direction or HorizontalDistance only
 *   (f) preview must converge
 *   (g) every dynamic point id in the preview result must exist in rawNetwork
 *
 * SAFETY GATES for writeToNetwork() — all rejected before any mutation:
 *   (a) productionGuard must be PRODUCTION_BACKEND_CONFIRMED (not null)
 *   (b) previewResult must not be null and must be converged
 *   (c) expectedAlignmentId must match previewResult.getAlignmentId()
 *   (d) rawNetwork must not be null
 *   (e) every dynamic point id in previewResult must exist in rawNetwork
 *
 * ATOMICITY: failed writeback produces no partial mutation (snapshot + rollback).
 *
 * DISABLED PATHS (unchanged from Stage 14G):
 *   ChiosAlignmentCapability.supportsWriteback(arc)    = false
 *   ChiosReadWriteAdapterWorkflowService rejects arc   (unchanged)
 *   ChiosGuiWorkflowService rejects arc               (unchanged)
 *
 * COORDINATE CONVENTION (identical throughout CHIOS):
 *   CHIOS Northing (N) → JAG3D X slot  (setX0 also updates X)
 *   CHIOS Easting  (E) → JAG3D Y slot  (setY0 also updates Y)
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.point.Point;

public final class ChiosCircularArcBackendProductionWorkflowService {

	private ChiosCircularArcBackendProductionWorkflowService() {
	}

	// ====================================================================
	// Production backend opt-in guard
	// ====================================================================

	/**
	 * Explicit backend production opt-in guard.
	 *
	 * This type is entirely distinct from
	 * ChiosCircularArcWriteBackService.TargetMode (the sandbox enum).
	 * The two types cannot be confused: a caller cannot accidentally pass
	 * TargetMode.SANDBOX where ProductionWriteBackGuard is required — the
	 * Java type system rejects it at compile time.
	 *
	 * Supply PRODUCTION_BACKEND_CONFIRMED to authorise production writeback.
	 * Null is rejected immediately before any mutation occurs.
	 */
	public enum ProductionWriteBackGuard {
		PRODUCTION_BACKEND_CONFIRMED
	}

	// ====================================================================
	// Result
	// ====================================================================

	public static final class Result {

		private final ChiosArcPreviewResult previewResult;
		private final boolean writebackSucceeded;

		Result(ChiosArcPreviewResult previewResult, boolean writebackSucceeded) {
			this.previewResult      = previewResult;
			this.writebackSucceeded = writebackSucceeded;
		}

		/** Converged arc preview result; never null when execute() returns normally. */
		public ChiosArcPreviewResult getPreviewResult() {
			return this.previewResult;
		}

		/** True if production writeback into rawNetwork completed without error. */
		public boolean isWritebackSucceeded() {
			return this.writebackSucceeded;
		}

		/** Convenience: true when the preview converged (delegates to previewResult). */
		public boolean isPreviewConverged() {
			return this.previewResult != null && this.previewResult.isConverged();
		}
	}

	// ====================================================================
	// Full workflow entry point (preview + writeback)
	// ====================================================================

	/**
	 * Runs the circular arc backend production workflow:
	 *
	 * (1) Rejects unless productionGuard is PRODUCTION_BACKEND_CONFIRMED.
	 * (2) Validates all other inputs.
	 * (3) Runs read-only preview via ChiosCircularArcReadOnlyPreviewAdapter.
	 *     rawNetwork is never mutated during the preview phase.
	 * (4) Rejects with no mutation if the preview did not converge.
	 * (5) Writes derived E/N back into rawNetwork's own dynamic points
	 *     via writeToNetwork().  Stable / reference points and ordinary
	 *     observations are not touched.
	 * (6) Returns a Result encapsulating the converged preview and writeback flag.
	 *
	 * @param rawNetwork           raw JAG3D network to preview and write back into
	 * @param arc                  circular arc alignment geometry
	 * @param expectedAlignmentId  must equal arc.getAlignmentName()
	 * @param dynamicPointSpecs    explicit (pointName → initialChainage) specs
	 * @param productionGuard      must be ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED
	 * @return Result with converged preview and writeback confirmation
	 * @throws IllegalArgumentException null/empty inputs, alignment-id mismatch,
	 *         missing dynamic spec, unsupported observation, or missing network point
	 * @throws IllegalStateException    if the preview does not converge
	 */
	public static Result execute(
			NetworkAdjustment rawNetwork,
			ChiosCircularArcAlignment arc,
			String expectedAlignmentId,
			List<ChiosCircularArcReadOnlyPreviewAdapter.ArcDynamicPointSpec> dynamicPointSpecs,
			ProductionWriteBackGuard productionGuard) {

		// (a) Production guard checked first — the caller must make the intent visible.
		if (productionGuard == null)
			throw new IllegalArgumentException(
					"productionGuard must not be null; "
					+ "pass ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED explicitly");

		// (b) Null / empty input guards.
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

		// (c–e) Read-only preview.  rawNetwork is never mutated on any path.
		//       May throw IllegalArgumentException for: alignment-id mismatch,
		//       missing dynamic-point spec, or unsupported observation type.
		ChiosArcPreviewResult previewResult =
				ChiosCircularArcReadOnlyPreviewAdapter.preview(
						rawNetwork, arc, expectedAlignmentId, dynamicPointSpecs);

		// (f) Convergence guard — no writeback if preview failed.
		if (!previewResult.isConverged())
			throw new IllegalStateException(
					"Circular arc preview did not converge; "
					+ "production backend writeback rejected (alignment: '"
					+ expectedAlignmentId + "')");

		// (g) Write converged result into rawNetwork's own dynamic points.
		writeToNetwork(previewResult, expectedAlignmentId, rawNetwork, productionGuard);

		return new Result(previewResult, true);
	}

	// ====================================================================
	// Writeback-only entry point (for staged workflows and testing)
	// ====================================================================

	/**
	 * Writes a converged arc preview result into a raw JAG3D NetworkAdjustment.
	 *
	 * For each dynamic point in previewResult:
	 *   rawPoint.setX0(derivedNorthing)  — JAG3D X = Northing
	 *   rawPoint.setY0(derivedEasting)   — JAG3D Y = Easting
	 *   (setX0/setY0 also update X/Y — see Point base class)
	 *
	 * Only arc dynamic points in previewResult.getPointResults() are written.
	 * Stable / reference points and ordinary observations are not touched.
	 *
	 * All safety gates are checked before any point is mutated.
	 * Failed writeback produces no partial mutation (snapshot + rollback).
	 *
	 * @param previewResult        a converged ChiosArcPreviewResult
	 * @param expectedAlignmentId  must equal previewResult.getAlignmentId()
	 * @param rawNetwork           network containing the dynamic points to write
	 * @param productionGuard      must be ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED
	 * @throws IllegalArgumentException  null, id mismatch, or missing network point
	 * @throws IllegalStateException     if previewResult is not converged
	 */
	public static void writeToNetwork(
			ChiosArcPreviewResult previewResult,
			String expectedAlignmentId,
			NetworkAdjustment rawNetwork,
			ProductionWriteBackGuard productionGuard) {

		// (a) Production guard.
		if (productionGuard == null)
			throw new IllegalArgumentException(
					"productionGuard must not be null; "
					+ "pass ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED explicitly");

		// (b) Null / convergence guards.
		if (previewResult == null)
			throw new IllegalArgumentException("previewResult must not be null");
		if (!previewResult.isConverged())
			throw new IllegalStateException(
					"Preview result is not converged; "
					+ "production backend writeback is not permitted");

		// (c) Alignment id guard.
		if (expectedAlignmentId == null || expectedAlignmentId.isEmpty())
			throw new IllegalArgumentException(
					"expectedAlignmentId must not be null or empty");
		if (!expectedAlignmentId.equals(previewResult.getAlignmentId()))
			throw new IllegalArgumentException(
					"Alignment id mismatch: expected '" + expectedAlignmentId
					+ "' but result carries '" + previewResult.getAlignmentId() + "'");

		// (d) rawNetwork null guard.
		if (rawNetwork == null)
			throw new IllegalArgumentException("rawNetwork must not be null");

		// Read all points from the network (snapshot of the map, not the network).
		Map<String, Point> rawPointMap = readAllPoints(rawNetwork);

		// (e) Verify every dynamic point id is present in rawNetwork.
		for (ChiosArcPreviewResult.ArcPointPreviewResult pr
				: previewResult.getPointResults()) {
			if (!rawPointMap.containsKey(pr.getDynamicPointId()))
				throw new IllegalArgumentException(
						"Dynamic arc point not found in rawNetwork: '"
						+ pr.getDynamicPointId() + "'");
		}

		// All guards passed.
		// Snapshot dynamic point coordinates for rollback on unexpected failure.
		Map<Point, double[]> coordSnapshot =
				new LinkedHashMap<Point, double[]>();
		for (ChiosArcPreviewResult.ArcPointPreviewResult pr
				: previewResult.getPointResults()) {
			Point p = rawPointMap.get(pr.getDynamicPointId());
			coordSnapshot.put(p, new double[]{p.getX0(), p.getY0()});
		}

		// Write arc dynamic points only.
		// Convention: JAG3D X = Northing, JAG3D Y = Easting.
		try {
			for (ChiosArcPreviewResult.ArcPointPreviewResult pr
					: previewResult.getPointResults()) {
				Point p = rawPointMap.get(pr.getDynamicPointId());
				p.setX0(pr.getDerivedNorthing());  // X = Northing
				p.setY0(pr.getDerivedEasting());   // Y = Easting
			}
		} catch (RuntimeException e) {
			rollback(coordSnapshot);
			throw e;
		}
	}

	// ====================================================================
	// Private helpers
	// ====================================================================

	private static void rollback(Map<Point, double[]> snapshot) {
		for (Map.Entry<Point, double[]> entry : snapshot.entrySet()) {
			entry.getKey().setX0(entry.getValue()[0]);
			entry.getKey().setY0(entry.getValue()[1]);
		}
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Point> readAllPoints(NetworkAdjustment network) {
		try {
			Field field = NetworkAdjustment.class.getDeclaredField("allPoints");
			field.setAccessible(true);
			Map<String, Point> allPoints = (Map<String, Point>) field.get(network);
			return new LinkedHashMap<String, Point>(allPoints);
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(
					"Cannot read allPoints from NetworkAdjustment", e);
		}
	}
}
