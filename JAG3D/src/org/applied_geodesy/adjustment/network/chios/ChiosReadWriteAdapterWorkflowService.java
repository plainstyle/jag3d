/***********************************************************************
 * CHIOS Stage 9B: read-write adapter workflow service.
 *
 * Runs the production backend sequence from a raw JAG3D NetworkAdjustment
 * to a live CHIOS adjustment and writes converged CHIOS coordinates back
 * into the original raw dynamic points only after every preceding step has
 * succeeded.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.point.Point;

public final class ChiosReadWriteAdapterWorkflowService {

	private ChiosReadWriteAdapterWorkflowService() {
	}

	public static Result execute(
			NetworkAdjustment rawNetwork,
			ChiosStraightProjectSpec.AlignmentParameters... alignmentParameters) {
		List<ChiosStraightProjectSpec.AlignmentParameters> alignments =
				new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>();
		for (ChiosStraightProjectSpec.AlignmentParameters alignment : alignmentParameters)
			alignments.add(alignment);
		return execute(rawNetwork, alignments);
	}

	public static Result execute(
			NetworkAdjustment rawNetwork,
			Collection<ChiosStraightProjectSpec.AlignmentParameters> alignmentParameters) {
		Result result = preview(rawNetwork, alignmentParameters);
		writeBack(result);
		return result;
	}

	public static Result preview(
			NetworkAdjustment rawNetwork,
			ChiosStraightProjectSpec.AlignmentParameters... alignmentParameters) {
		List<ChiosStraightProjectSpec.AlignmentParameters> alignments =
				new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>();
		for (ChiosStraightProjectSpec.AlignmentParameters alignment : alignmentParameters)
			alignments.add(alignment);
		return preview(rawNetwork, alignments);
	}

	public static Result preview(
			NetworkAdjustment rawNetwork,
			Collection<ChiosStraightProjectSpec.AlignmentParameters> alignmentParameters) {
		if (rawNetwork == null)
			throw new IllegalArgumentException("Raw NetworkAdjustment must not be null");
		if (alignmentParameters == null)
			throw new IllegalArgumentException("CHIOS alignment parameters must not be null");

		ChiosStraightProjectSpec spec =
				new ChiosReadOnlyNetworkAdapter(alignmentParameters).inspect(rawNetwork);
		if (spec.getDynamicPoints().isEmpty())
			throw new IllegalArgumentException("Raw NetworkAdjustment contains no CHIOS dynamic points");

		ChiosStraightProjectFactory.Project project =
				ChiosStraightProjectFactory.createProject(spec);
		EstimationStateType state = project.getNetworkAdjustment().estimateModel();
		ChiosAdjustmentResult result = ChiosResultWriteBackService.collect(project, state);

		if (!result.isConverged())
			throw new IllegalStateException("CHIOS adjustment did not converge: " + state);

		String persistedSidecar = ChiosResultPersistenceService.serialise(result);

		return new Result(spec, project, state, result, persistedSidecar);
	}

	public static void writeBack(Result result) {
		if (result == null)
			throw new IllegalArgumentException("CHIOS workflow result must not be null");
		if (result.getSpec() == null || result.getAdjustmentResult() == null)
			throw new IllegalArgumentException("CHIOS workflow result is incomplete");
		if (!result.getAdjustmentResult().isConverged())
			throw new IllegalStateException("CHIOS adjustment result is not converged");

		// Snapshot dynamic point coordinates before mutation so that any unexpected
		// RuntimeException in the writeback loop can roll the raw network back to its
		// pre-call state.  setX0/setY0 are trivially infallible (simple array writes),
		// so the catch path is defensive rather than routinely triggered.
		Map<Point, double[]> coordSnapshot = snapshotDynamicCoords(result.getSpec());
		List<WriteBack> writeBacks = createWriteBacks(result.getSpec(), result.getAdjustmentResult());
		try {
			for (WriteBack writeBack : writeBacks)
				writeBack.apply();
		} catch (RuntimeException e) {
			rollback(coordSnapshot);
			throw e;
		}
	}

	private static Map<Point, double[]> snapshotDynamicCoords(ChiosStraightProjectSpec spec) {
		Map<Point, double[]> snapshot = new LinkedHashMap<Point, double[]>();
		for (ChiosStraightProjectSpec.DynamicPointSpec dps : spec.getDynamicPoints()) {
			Point p = dps.getPoint();
			snapshot.put(p, new double[] { p.getX0(), p.getY0() });
		}
		return snapshot;
	}

	private static void rollback(Map<Point, double[]> snapshot) {
		for (Map.Entry<Point, double[]> entry : snapshot.entrySet()) {
			entry.getKey().setX0(entry.getValue()[0]);
			entry.getKey().setY0(entry.getValue()[1]);
		}
	}

	private static List<WriteBack> createWriteBacks(
			ChiosStraightProjectSpec spec,
			ChiosAdjustmentResult result) {
		Map<String, ChiosPointResult> resultsByPointName =
				new LinkedHashMap<String, ChiosPointResult>();
		for (ChiosPointResult pointResult : result.getAllPointResults()) {
			if (resultsByPointName.put(pointResult.getPointName(), pointResult) != null)
				throw new IllegalStateException("Duplicate CHIOS point result: " + pointResult.getPointName());
		}

		List<WriteBack> writeBacks = new ArrayList<WriteBack>();
		for (ChiosStraightProjectSpec.DynamicPointSpec dynamicPoint : spec.getDynamicPoints()) {
			Point rawPoint = dynamicPoint.getPoint();
			ChiosPointResult pointResult = resultsByPointName.remove(rawPoint.getName());
			if (pointResult == null)
				throw new IllegalStateException("Missing CHIOS point result for raw point: " + rawPoint.getName());
			writeBacks.add(new WriteBack(
					rawPoint,
					pointResult.getAdjustedEasting(),
					pointResult.getDerivedNorthing()));
		}

		if (!resultsByPointName.isEmpty())
			throw new IllegalStateException("CHIOS point result has no matching raw point: " +
					resultsByPointName.keySet().iterator().next());

		return writeBacks;
	}

	private static final class WriteBack {
		private final Point rawPoint;
		private final double adjustedEasting;
		private final double derivedNorthing;

		WriteBack(Point rawPoint, double adjustedEasting, double derivedNorthing) {
			this.rawPoint = rawPoint;
			this.adjustedEasting = adjustedEasting;
			this.derivedNorthing = derivedNorthing;
		}

		void apply() {
			this.rawPoint.setY0(this.adjustedEasting);
			this.rawPoint.setX0(this.derivedNorthing);
		}
	}

	public static final class Result {
		private final ChiosStraightProjectSpec spec;
		private final ChiosStraightProjectFactory.Project project;
		private final EstimationStateType state;
		private final ChiosAdjustmentResult adjustmentResult;
		private final String persistedSidecar;

		private Result(
				ChiosStraightProjectSpec spec,
				ChiosStraightProjectFactory.Project project,
				EstimationStateType state,
				ChiosAdjustmentResult adjustmentResult,
				String persistedSidecar) {
			this.spec = spec;
			this.project = project;
			this.state = state;
			this.adjustmentResult = adjustmentResult;
			this.persistedSidecar = persistedSidecar;
		}

		public ChiosStraightProjectSpec getSpec() {
			return this.spec;
		}

		public ChiosStraightProjectFactory.Project getProject() {
			return this.project;
		}

		public EstimationStateType getState() {
			return this.state;
		}

		public ChiosAdjustmentResult getAdjustmentResult() {
			return this.adjustmentResult;
		}

		public String getPersistedSidecar() {
			return this.persistedSidecar;
		}
	}
}
