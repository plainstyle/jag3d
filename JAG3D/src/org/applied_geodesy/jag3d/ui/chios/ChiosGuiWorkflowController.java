/***********************************************************************
 * CHIOS Stage 10F: JAG3D GUI workflow controller.
 *
 * Stage 10F removes the implicit VPW300 production fallback from
 * runPreviewFromCurrentProject(). The controller now requires an
 * explicit ChiosProjectConfiguration before preview can run.
 * defaultVPW300Alignment() is retained as a static fixture helper
 * for test and demo code only; it is not called from any production path.
 ***********************************************************************/
package org.applied_geodesy.jag3d.ui.chios;

import java.util.Arrays;
import java.util.Collection;
import java.util.Optional;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.chios.ChiosGuiResultTableModel;
import org.applied_geodesy.adjustment.network.chios.ChiosGuiWorkflowService;
import org.applied_geodesy.adjustment.network.chios.ChiosProjectConfiguration;
import org.applied_geodesy.adjustment.network.chios.ChiosReadWriteAdapterWorkflowService;
import org.applied_geodesy.adjustment.network.chios.ChiosStraightProjectFactory;
import org.applied_geodesy.adjustment.network.chios.ChiosStraightProjectSpec;
import org.applied_geodesy.adjustment.network.sql.SQLAdjustmentManager;
import org.applied_geodesy.jag3d.sql.SQLManager;
import org.applied_geodesy.jag3d.ui.i18n.I18N;
import org.applied_geodesy.jag3d.ui.resultpane.UIGlobalResultPaneBuilder;
import org.applied_geodesy.ui.dialog.OptionDialog;

import javafx.scene.control.ButtonType;

public final class ChiosGuiWorkflowController {
	private static final ChiosGuiWorkflowController INSTANCE = new ChiosGuiWorkflowController();

	private final ChiosGuiWorkflowService workflowService = new ChiosGuiWorkflowService();
	private final I18N i18n = I18N.getInstance();
	private ChiosProjectConfiguration currentConfiguration = null;

	public static ChiosGuiWorkflowController getInstance() {
		return INSTANCE;
	}

	public void setConfiguration(ChiosProjectConfiguration configuration) {
		this.currentConfiguration = configuration;
	}

	public ChiosProjectConfiguration getConfiguration() {
		return this.currentConfiguration;
	}

	public ChiosReadWriteAdapterWorkflowService.Result preview(
			NetworkAdjustment rawNetwork,
			Collection<ChiosStraightProjectSpec.AlignmentParameters> alignmentParameters,
			boolean displayResult) {
		try {
			ChiosReadWriteAdapterWorkflowService.Result result =
					this.workflowService.runPreview(rawNetwork, alignmentParameters);
			if (displayResult)
				UIGlobalResultPaneBuilder.getInstance().setChiosResultModel(this.workflowService.getResultModel());
			return result;
		}
		catch (RuntimeException e) {
			if (displayResult)
				UIGlobalResultPaneBuilder.getInstance().setChiosResultModel(this.workflowService.getResultModel());
			throw e;
		}
	}

	public ChiosReadWriteAdapterWorkflowService.Result preview(
			NetworkAdjustment rawNetwork,
			boolean displayResult,
			ChiosStraightProjectSpec.AlignmentParameters... alignmentParameters) {
		return this.preview(rawNetwork, Arrays.asList(alignmentParameters), displayResult);
	}

	public ChiosReadWriteAdapterWorkflowService.Result previewWithConfiguration(
			NetworkAdjustment rawNetwork,
			ChiosProjectConfiguration configuration,
			boolean displayResult) {
		if (configuration == null)
			throw new IllegalArgumentException("CHIOS project configuration must not be null");
		return this.preview(rawNetwork, configuration.getAlignments(), displayResult);
	}

	public void runPreviewFromCurrentProject() {
		try {
			SQLAdjustmentManager adjustmentManager = SQLManager.getInstance().getAdjustmentManager();
			if (adjustmentManager == null) {
				OptionDialog.showWarningDialog(
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_project.title", "CHIOS workflow"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_project.header", "No open project"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_project.message", "Open a JAG3D project before running CHIOS."));
				return;
			}

			if (this.currentConfiguration == null) {
				OptionDialog.showWarningDialog(
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.title", "CHIOS workflow"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.header", "No CHIOS configuration"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.message", "Load a CHIOS project configuration before running CHIOS preview."));
				return;
			}

			NetworkAdjustment rawNetwork = adjustmentManager.getNetworkAdjustment();
			this.preview(rawNetwork, this.currentConfiguration.getAlignments(), true);

			OptionDialog.showInformationDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.preview.title", "CHIOS preview"),
					this.i18n.getString("ChiosGuiWorkflowController.message.preview.header", "CHIOS preview finished"),
					this.i18n.getString("ChiosGuiWorkflowController.message.preview.message", "The CHIOS result table has been updated. Use CHIOS writeback to apply adjusted coordinates to the loaded raw network."));
		}
		catch (Exception e) {
			OptionDialog.showThrowableDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.error.preview.title", "CHIOS preview failed"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.preview.header", "CHIOS workflow could not complete"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.preview.message", "No CHIOS coordinates were written to the raw network."),
					e);
		}
	}

	public void confirmAndWriteBackPendingResult() {
		if (!this.workflowService.hasPendingWriteBack()) {
			OptionDialog.showWarningDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_preview.title", "CHIOS writeback"),
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_preview.header", "No CHIOS preview result"),
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_preview.message", "Run CHIOS preview before writing adjusted coordinates."));
			return;
		}

		ChiosGuiResultTableModel model = this.workflowService.getResultModel();
		Optional<ButtonType> confirmation = OptionDialog.showConfirmationDialog(
				this.i18n.getString("ChiosGuiWorkflowController.message.confirm.title", "CHIOS writeback"),
				this.i18n.getString("ChiosGuiWorkflowController.message.confirm.header", "Write adjusted CHIOS coordinates?"),
				String.format(this.i18n.getString("ChiosGuiWorkflowController.message.confirm.message", "This updates %d dynamic raw point(s). Stable points and ordinary observations are not changed."), model.getRows().size()));
		if (!confirmation.isPresent() || confirmation.get() != ButtonType.OK)
			return;

		try {
			this.writeBackPendingResult();
			OptionDialog.showInformationDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.writeback.title", "CHIOS writeback"),
					this.i18n.getString("ChiosGuiWorkflowController.message.writeback.header", "CHIOS writeback finished"),
					this.i18n.getString("ChiosGuiWorkflowController.message.writeback.message", "Adjusted CHIOS coordinates were written to dynamic raw points only."));
		}
		catch (RuntimeException e) {
			OptionDialog.showThrowableDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.error.writeback.title", "CHIOS writeback failed"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.writeback.header", "Adjusted CHIOS coordinates were not applied"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.writeback.message", "The raw network was restored to its pre-writeback state."),
					e);
		}
	}

	public void writeBackPendingResult() {
		this.workflowService.writeBackPendingResult();
	}

	public ChiosGuiResultTableModel getResultModel() {
		return this.workflowService.getResultModel();
	}

	/** Fixture helper for test and demo code. Not called from any production path. */
	public static ChiosStraightProjectSpec.AlignmentParameters defaultVPW300Alignment() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
	}
}
