/***********************************************************************
 * CHIOS Stage 10D: GUI workflow state service.
 *
 * Runs CHIOS in preview mode, exposes the display table model, and keeps
 * raw-network mutation behind an explicit writeback call.
 *
 * Stage 10L additions:
 * - markStale(): invalidates the pending result and transitions the model
 *   to State.STALE so writeback is rejected until a fresh preview runs.
 * - writeBackPendingResult(): after a successful writeback the pending
 *   result is consumed and the model transitions to State.COMMITTED.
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

	/**
	 * Applies the pending CHIOS preview result to the raw network.
	 *
	 * On success: the pending result is consumed (set to null) and the
	 * result model transitions to State.COMMITTED, preserving the rows
	 * so the operator can still inspect what was written.
	 *
	 * On failure: the pending result is unchanged (State.READY) so the
	 * operator can retry writeback without re-running preview.
	 *
	 * @throws IllegalStateException if no valid pending preview result is available
	 */
	public void writeBackPendingResult() {
		if (this.pendingResult == null)
			throw new IllegalStateException("No previewed CHIOS result is available for writeback");
		List<ChiosGuiResultTableModel.Row> rows = this.resultModel.getRows();
		ChiosReadWriteAdapterWorkflowService.writeBack(this.pendingResult); // may throw; leaves state intact
		this.pendingResult = null;
		this.resultModel = ChiosGuiResultTableModel.committed(rows);
	}

	/**
	 * Marks the current preview result as stale.
	 *
	 * Call this whenever the underlying project or configuration changes after
	 * a preview has been run (e.g. a new project is opened). The pending result
	 * is discarded and writeback will be rejected until a fresh preview runs.
	 */
	public void markStale() {
		boolean hasDisplayResult = this.pendingResult != null ||
				this.resultModel.isReady() ||
				this.resultModel.isCommitted();
		this.pendingResult = null;
		if (hasDisplayResult)
			this.resultModel = ChiosGuiResultTableModel.stale();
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
