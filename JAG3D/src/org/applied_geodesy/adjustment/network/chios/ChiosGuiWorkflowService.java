/***********************************************************************
 * CHIOS Stage 10D: GUI workflow state service.
 *
 * Runs CHIOS in preview mode, exposes the display table model, and keeps
 * raw-network mutation behind an explicit writeback call.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;

public final class ChiosGuiWorkflowService {
	private ChiosReadWriteAdapterWorkflowService.Result pendingResult = null;
	private ChiosGuiResultTableModel resultModel = ChiosGuiResultTableModel.empty();

	public ChiosReadWriteAdapterWorkflowService.Result runPreview(
			NetworkAdjustment rawNetwork,
			ChiosStraightProjectSpec.AlignmentParameters... alignmentParameters) {
		List<ChiosStraightProjectSpec.AlignmentParameters> alignments =
				new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>();
		for (ChiosStraightProjectSpec.AlignmentParameters alignment : alignmentParameters)
			alignments.add(alignment);
		return runPreview(rawNetwork, alignments);
	}

	public ChiosReadWriteAdapterWorkflowService.Result runPreview(
			NetworkAdjustment rawNetwork,
			Collection<ChiosStraightProjectSpec.AlignmentParameters> alignmentParameters) {
		try {
			ChiosReadWriteAdapterWorkflowService.Result result =
					ChiosReadWriteAdapterWorkflowService.preview(rawNetwork, alignmentParameters);
			this.resultModel = ChiosGuiResultTableModel.fromResult(result.getAdjustmentResult());
			this.pendingResult = result;
			return result;
		}
		catch (RuntimeException e) {
			this.pendingResult = null;
			this.resultModel = ChiosGuiResultTableModel.error(e.getMessage());
			throw e;
		}
	}

	public void writeBackPendingResult() {
		if (this.pendingResult == null)
			throw new IllegalStateException("No previewed CHIOS result is available for writeback");
		ChiosReadWriteAdapterWorkflowService.writeBack(this.pendingResult);
	}

	public boolean hasPendingWriteBack() {
		return this.pendingResult != null;
	}

	public ChiosReadWriteAdapterWorkflowService.Result getPendingResult() {
		return this.pendingResult;
	}

	public ChiosAdjustmentResult getAdjustmentResult() {
		return this.pendingResult == null ? null : this.pendingResult.getAdjustmentResult();
	}

	public ChiosGuiResultTableModel getResultModel() {
		return this.resultModel;
	}
}
