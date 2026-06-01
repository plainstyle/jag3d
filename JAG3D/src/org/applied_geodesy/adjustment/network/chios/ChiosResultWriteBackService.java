/***********************************************************************
 * CHIOS Stage 7: write-back service.
 *
 * Reads post-solve values from DynamicPoint2D and BestFitLineIntercept
 * objects and packages them into immutable CHIOS result records.
 * It does NOT write to, copy over, or otherwise modify any original
 * JAG3D Point coordinate fields.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;

public final class ChiosResultWriteBackService {

	private ChiosResultWriteBackService() {
	}

	/**
	 * Collects CHIOS adjustment results from a solved network project.
	 * The original JAG3D point objects are not modified.
	 *
	 * @param project   the factory project (network + point lists)
	 * @param state     the EstimationStateType returned by estimateModel()
	 * @return          an immutable result tree
	 */
	public static ChiosAdjustmentResult collect(
			ChiosStraightProjectFactory.Project project,
			EstimationStateType state) {
		return collect(
				project.getNetworkAdjustment(),
				project.getDynamicPoints(),
				project.getIntercepts(),
				state);
	}

	/**
	 * Collects CHIOS adjustment results from the raw solve components.
	 * Use this when the network was assembled manually rather than via the factory.
	 * The original JAG3D point objects are not modified.
	 *
	 * @param network        the solved NetworkAdjustment
	 * @param dynamicPoints  dynamic points that were registered with the network
	 * @param intercepts     BestFitLineIntercept instances from the adjustment
	 * @param state          the EstimationStateType returned by estimateModel()
	 * @return               an immutable result tree
	 */
	public static ChiosAdjustmentResult collect(
			NetworkAdjustment network,
			List<DynamicPoint2D> dynamicPoints,
			List<BestFitLineIntercept> intercepts,
			EstimationStateType state) {
		boolean converged = state == EstimationStateType.ERROR_FREE_ESTIMATION;
		double maxAbsDx = network.getMaxAbsDx();

		Map<String, InterceptEntry> interceptMap = new LinkedHashMap<String, InterceptEntry>();
		for (BestFitLineIntercept intercept : intercepts) {
			InterceptEntry entry = new InterceptEntry(intercept);
			interceptMap.put(intercept.getGroupId(), entry);
		}

		for (DynamicPoint2D point : dynamicPoints) {
			String groupId = point.getIntercept().getGroupId();
			InterceptEntry entry = interceptMap.get(groupId);
			if (entry == null)
				continue;
			ChiosPointResult pointResult = new ChiosPointResult(
					point.getName(),
					groupId,
					point.getNum(),
					point.getY0(),
					point.getX0(),
					point.getEasting(),
					point.getX(),
					point.getStdY(),
					converged);
			entry.pointResults.add(pointResult);
		}

		List<ChiosGroupResult> groupResults = new ArrayList<ChiosGroupResult>();
		for (InterceptEntry entry : interceptMap.values()) {
			BestFitLineIntercept intercept = entry.intercept;
			ChiosGroupResult groupResult = new ChiosGroupResult(
					intercept.getGroupId(),
					intercept.getValue(),
					intercept.getStd(),
					intercept.numberOfObservations(),
					entry.pointResults,
					converged);
			groupResults.add(groupResult);
		}

		return new ChiosAdjustmentResult(converged, maxAbsDx, groupResults);
	}

	private static final class InterceptEntry {
		final BestFitLineIntercept intercept;
		final List<ChiosPointResult> pointResults = new ArrayList<ChiosPointResult>();

		InterceptEntry(BestFitLineIntercept intercept) {
			this.intercept = intercept;
		}
	}
}
