/***********************************************************************
 * CHIOS Stage 14E: backend-only circular arc sandbox writeback service.
 *
 * Writes a converged ChiosArcPreviewResult into a controlled synthetic
 * (sandbox) target point list.  This service is NOT a production GUI
 * writeback path and must NOT be called from GUI code.
 *
 * SAFETY GATES — writeback is rejected unless ALL of the following hold:
 *   (a) previewResult is non-null and isConverged() is true
 *   (b) expectedAlignmentId matches previewResult.getAlignmentId()
 *   (c) every dynamic point id in the result is present in targetPoints
 *   (d) targetMode is explicitly TargetMode.SANDBOX (not null)
 *
 * If any gate fails, an exception is thrown before any point is mutated.
 * Failed writeback produces no partial mutation.
 *
 * COORDINATE CONVENTION (identical to straight-line writeback):
 *   CHIOS Northing (N) → JAG3D X  (setX0 also calls setX)
 *   CHIOS Easting  (E) → JAG3D Y  (setY0 also calls setY)
 *
 * PRODUCTION WRITEBACK remains disabled:
 *   ChiosAlignmentCapability.supportsWriteback(arc) = false (unchanged)
 *   ChiosReadWriteAdapterWorkflowService rejects arc alignments (unchanged)
 *   ChiosGuiWorkflowService rejects arc alignments (unchanged)
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.point.Point;

public final class ChiosCircularArcWriteBackService {

	private ChiosCircularArcWriteBackService() {
	}

	/**
	 * Explicit sandbox declaration required on every call.
	 * Prevents this service from being invoked from production GUI paths
	 * without the caller making the sandbox intent visible in source.
	 */
	public enum TargetMode { SANDBOX }

	/**
	 * Writes converged arc dynamic point coordinates into targetPoints.
	 *
	 * For each dynamic point in previewResult:
	 *   targetPoint.setX0(derivedNorthing)   → JAG3D X = Northing
	 *   targetPoint.setY0(derivedEasting)    → JAG3D Y = Easting
	 *   (setX0/setY0 also update X/Y — see Point base class)
	 *
	 * Only arc dynamic points present in previewResult.getPointResults()
	 * are written.  Any extra points in targetPoints are not touched.
	 *
	 * @param previewResult        a converged ChiosArcPreviewResult
	 * @param expectedAlignmentId  must equal previewResult.getAlignmentId()
	 * @param targetPoints         synthetic sandbox target points to write into
	 * @param targetMode           must be TargetMode.SANDBOX
	 * @throws IllegalArgumentException   on null, missing target point, or id mismatch
	 * @throws IllegalStateException      if previewResult is not converged
	 */
	public static void write(
			ChiosArcPreviewResult previewResult,
			String expectedAlignmentId,
			List<? extends Point> targetPoints,
			TargetMode targetMode) {

		// (d) Sandbox target mode must be declared explicitly.
		if (targetMode == null)
			throw new IllegalArgumentException(
					"Target mode must not be null; pass TargetMode.SANDBOX explicitly");

		// (a) Null / convergence guards.
		if (previewResult == null)
			throw new IllegalArgumentException("Preview result must not be null");
		if (!previewResult.isConverged())
			throw new IllegalStateException(
					"Preview result is not converged; writeback is not permitted");

		// (b) Alignment id guard.
		if (expectedAlignmentId == null || expectedAlignmentId.isEmpty())
			throw new IllegalArgumentException(
					"Expected alignment id must not be null or empty");
		if (!expectedAlignmentId.equals(previewResult.getAlignmentId()))
			throw new IllegalArgumentException(
					"Alignment id mismatch: expected '" + expectedAlignmentId
					+ "' but result carries '" + previewResult.getAlignmentId() + "'");

		// (c) Build target map and verify every dynamic point id is present.
		if (targetPoints == null)
			throw new IllegalArgumentException("Target points must not be null");
		Map<String, Point> targetMap = buildTargetMap(targetPoints);

		for (ChiosArcPreviewResult.ArcPointPreviewResult pr : previewResult.getPointResults()) {
			if (!targetMap.containsKey(pr.getDynamicPointId()))
				throw new IllegalArgumentException(
						"Target point missing: '" + pr.getDynamicPointId()
						+ "' not found in target list");
		}

		// All guards passed — write arc dynamic points only.
		// Convention: JAG3D X = Northing, JAG3D Y = Easting.
		for (ChiosArcPreviewResult.ArcPointPreviewResult pr : previewResult.getPointResults()) {
			Point rawPoint = targetMap.get(pr.getDynamicPointId());
			rawPoint.setX0(pr.getDerivedNorthing());  // X = Northing
			rawPoint.setY0(pr.getDerivedEasting());   // Y = Easting
		}
	}

	private static Map<String, Point> buildTargetMap(List<? extends Point> targetPoints) {
		Map<String, Point> map = new LinkedHashMap<String, Point>();
		for (Point p : targetPoints)
			map.put(p.getName(), p);
		return map;
	}
}
