/***********************************************************************
 * CHIOS Stage 10H: JAG3D GUI workflow controller.
 *
 * The controller requires an explicit ChiosProjectConfiguration before
 * preview or GUI writeback can run. The GUI path loads that configuration
 * from a project configuration file and keeps writeback behind a
 * successful preview plus user confirmation.
 * defaultVPW300Alignment() is retained as a static fixture helper for
 * test and demo code only; it is not called from any production path.
 *
 * Stage 10L additions:
 * - buildWritebackConfirmationMessage(int): operator-safe confirmation
 *   text that explicitly states the coordinate convention and scope.
 * - markPreviewStale(): invalidates the pending preview so writeback
 *   is rejected until a fresh preview runs (call when project changes).
 ***********************************************************************/
package org.applied_geodesy.jag3d.ui.chios;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.chios.ChiosAlignment;
import org.applied_geodesy.adjustment.network.chios.ChiosGuiResultTableModel;
import org.applied_geodesy.adjustment.network.chios.ChiosGuiWorkflowService;
import org.applied_geodesy.adjustment.network.chios.ChiosProjectConfiguration;
import org.applied_geodesy.adjustment.network.chios.ChiosProjectConfigurationPersistenceService;
import org.applied_geodesy.adjustment.network.chios.ChiosReadWriteAdapterWorkflowService;
import org.applied_geodesy.adjustment.network.chios.ChiosStraightProjectFactory;
import org.applied_geodesy.adjustment.network.chios.ChiosStraightProjectSpec;
import org.applied_geodesy.adjustment.network.sql.SQLAdjustmentManager;
import org.applied_geodesy.jag3d.sql.SQLManager;
import org.applied_geodesy.jag3d.ui.i18n.I18N;
import org.applied_geodesy.jag3d.ui.resultpane.UIGlobalResultPaneBuilder;
import org.applied_geodesy.ui.dialog.OptionDialog;
import org.applied_geodesy.ui.io.DefaultFileChooser;

import javafx.scene.control.ButtonType;
import javafx.stage.FileChooser.ExtensionFilter;

public final class ChiosGuiWorkflowController {
	private static final ChiosGuiWorkflowController INSTANCE = new ChiosGuiWorkflowController();
	private static final String NO_CONFIGURATION_STATUS = "No Pyrichios configuration loaded.";

	private final ChiosGuiWorkflowService workflowService = new ChiosGuiWorkflowService();
	private final I18N i18n = I18N.getInstance();
	private ChiosProjectConfiguration currentConfiguration = null;
	private String configurationStatusText = NO_CONFIGURATION_STATUS;

	public static ChiosGuiWorkflowController getInstance() {
		return INSTANCE;
	}

	public void setConfiguration(ChiosProjectConfiguration configuration) {
		this.workflowService.markStale();
		this.currentConfiguration = configuration;
		this.configurationStatusText = configuration == null ?
				NO_CONFIGURATION_STATUS :
				this.formatLoadedConfigurationStatus(configuration);
	}

	public ChiosProjectConfiguration getConfiguration() {
		return this.currentConfiguration;
	}

	public String getConfigurationStatusText() {
		return this.configurationStatusText;
	}

	public List<String> getConfigurationAlignmentNames() {
		if (this.currentConfiguration == null)
			return Collections.emptyList();
		return Collections.unmodifiableList(this.alignmentNames(this.currentConfiguration));
	}

	public ChiosProjectConfiguration loadConfiguration(Path path) throws IOException {
		if (path == null)
			throw new IllegalArgumentException("CHIOS project configuration path must not be null");

		String text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
		ChiosProjectConfiguration configuration =
				ChiosProjectConfigurationPersistenceService.deserialise(text);
		this.setConfiguration(configuration);
		return configuration;
	}

	public void loadConfigurationFromFileChooser() {
		File selectedFile = DefaultFileChooser.showOpenDialog(
				null,
				this.i18n.getString("ChiosGuiWorkflowController.filechooser.config.title", "Load Pyrichios project configuration"),
				null,
				new ExtensionFilter(
						this.i18n.getString("ChiosGuiWorkflowController.extension.config", "Pyrichios project configuration"),
						"*.chios", "*.cfg", "*.txt"),
				new ExtensionFilter(
						this.i18n.getString("ChiosGuiWorkflowController.extension.all", "All files"),
						"*.*"));
		if (selectedFile == null)
			return;

		try {
			this.loadConfiguration(selectedFile.toPath());
			UIGlobalResultPaneBuilder.getInstance().setChiosResultModel(
					ChiosGuiResultTableModel.configurationLoaded(this.getConfigurationStatusText()));
			OptionDialog.showInformationDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.config.loaded.title", "Pyrichios configuration"),
					this.i18n.getString("ChiosGuiWorkflowController.message.config.loaded.header", "Pyrichios configuration loaded"),
					this.getConfigurationStatusText());
		}
		catch (Exception e) {
			OptionDialog.showThrowableDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.error.config.title", "Pyrichios configuration failed"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.config.header", "Pyrichios configuration could not be loaded"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.config.message", "The current Pyrichios configuration was not changed."),
					e);
		}
	}

	public ChiosReadWriteAdapterWorkflowService.Result preview(
			NetworkAdjustment rawNetwork,
			Collection<? extends ChiosAlignment> alignments,
			boolean displayResult) {
		try {
			ChiosReadWriteAdapterWorkflowService.Result result =
					this.workflowService.runPreview(rawNetwork, alignments);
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
			ChiosAlignment... alignments) {
		return this.preview(rawNetwork, Arrays.asList(alignments), displayResult);
	}

	public ChiosReadWriteAdapterWorkflowService.Result previewWithConfiguration(
			NetworkAdjustment rawNetwork,
			ChiosProjectConfiguration configuration,
			boolean displayResult) {
		if (configuration == null)
			throw new IllegalArgumentException("CHIOS project configuration must not be null");
		return this.preview(rawNetwork, configuration.getAlignments(), displayResult);
	}

	public ChiosReadWriteAdapterWorkflowService.Result previewWithLoadedConfiguration(
			NetworkAdjustment rawNetwork,
			boolean displayResult) {
		if (this.currentConfiguration == null)
			throw new IllegalStateException("Load a Pyrichios configuration before running Pyrichios preview");
		return this.previewWithConfiguration(rawNetwork, this.currentConfiguration, displayResult);
	}

	public void runPreviewFromCurrentProject() {
		try {
			SQLAdjustmentManager adjustmentManager = SQLManager.getInstance().getAdjustmentManager();
			if (adjustmentManager == null) {
				OptionDialog.showWarningDialog(
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_project.title", "Pyrichios workflow"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_project.header", "No open project"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_project.message", "Open a JAG3D project before running Pyrichios preview."));
				return;
			}

			if (this.currentConfiguration == null) {
				OptionDialog.showWarningDialog(
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.title", "Pyrichios workflow"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.header", "No Pyrichios configuration"),
						this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.message", "Load a Pyrichios configuration before running Pyrichios preview."));
				return;
			}

			NetworkAdjustment rawNetwork = adjustmentManager.getNetworkAdjustment();
			this.previewWithLoadedConfiguration(rawNetwork, true);

			OptionDialog.showInformationDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.preview.title", "Pyrichios preview"),
					this.i18n.getString("ChiosGuiWorkflowController.message.preview.header", "Pyrichios preview finished"),
					this.i18n.getString("ChiosGuiWorkflowController.message.preview.message", "The Pyrichios trajectory result table has been updated. Use Write back Pyrichios coordinates to apply adjusted coordinates to the loaded raw network."));
		}
		catch (Exception e) {
			OptionDialog.showThrowableDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.error.preview.title", "Pyrichios preview failed"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.preview.header", "Pyrichios workflow could not complete"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.preview.message", "No Pyrichios coordinates were written to the raw network. No raw network mutation occurred."),
					e);
		}
	}

	/**
	 * Builds the operator-facing writeback confirmation message.
	 *
	 * The message explicitly states:
	 * - only dynamic CHIOS points will be updated
	 * - stable/reference points will not be altered
	 * - JAG3D X stores Northing
	 * - JAG3D Y stores Easting
	 * - the action writes adjusted CHIOS coordinates into the native JAG3D project
	 *
	 * Exposed as a public static method so that tests can verify the content
	 * without going through the GUI confirmation dialog.
	 */
	public static String buildWritebackConfirmationMessage(int dynamicPointCount) {
		return String.format(
				"Writes adjusted Pyrichios coordinates back to the native JAG3D project.\n" +
				"Only %d dynamic Pyrichios point(s) will be updated.\n" +
				"Stable/reference points will not be altered.\n" +
				"JAG3D X = Northing  (derived from the Pyrichios straight-line model)\n" +
				"JAG3D Y = Easting   (from the Pyrichios adjustment)\n" +
				"Ordinary non-Pyrichios observations remain unchanged.\n" +
				"Save the JAG3D project after writeback to persist these coordinates.",
				dynamicPointCount);
	}

	/**
	 * Marks the current CHIOS preview as stale.
	 *
	 * Call this when the underlying project or configuration changes after a
	 * preview has been run (e.g. a new project is opened). The pending preview
	 * result is discarded and writeback will be rejected until a fresh preview
	 * is run.
	 */
	public void markPreviewStale() {
		this.workflowService.markStale();
	}

	public void confirmAndWriteBackPendingResult() {
		if (this.currentConfiguration == null) {
			OptionDialog.showWarningDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.title", "Pyrichios workflow"),
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.header", "No Pyrichios configuration"),
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_config.writeback.message", "Load a Pyrichios configuration before running Pyrichios writeback."));
			return;
		}

		if (!this.workflowService.hasPendingWriteBack()) {
			OptionDialog.showWarningDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_preview.title", "Pyrichios writeback"),
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_preview.header", "No Pyrichios preview result"),
					this.i18n.getString("ChiosGuiWorkflowController.message.warning.no_preview.message", "Run Pyrichios preview before writing adjusted coordinates."));
			return;
		}

		ChiosGuiResultTableModel model = this.workflowService.getResultModel();
		Optional<ButtonType> confirmation = OptionDialog.showConfirmationDialog(
				this.i18n.getString("ChiosGuiWorkflowController.message.confirm.title", "Pyrichios writeback"),
				this.i18n.getString("ChiosGuiWorkflowController.message.confirm.header", "Write adjusted Pyrichios coordinates?"),
				buildWritebackConfirmationMessage(model.getRows().size()));
		if (!confirmation.isPresent() || confirmation.get() != ButtonType.OK)
			return;

		try {
			this.writeBackPendingResultWithLoadedConfiguration();
			OptionDialog.showInformationDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.writeback.title", "Pyrichios writeback"),
					this.i18n.getString("ChiosGuiWorkflowController.message.writeback.header", "Pyrichios writeback finished"),
					this.i18n.getString("ChiosGuiWorkflowController.message.writeback.message", "Adjusted Pyrichios coordinates were written to dynamic Pyrichios points only."));
		}
		catch (RuntimeException e) {
			OptionDialog.showThrowableDialog(
					this.i18n.getString("ChiosGuiWorkflowController.message.error.writeback.title", "Pyrichios writeback failed"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.writeback.header", "Adjusted Pyrichios coordinates were not applied"),
					this.i18n.getString("ChiosGuiWorkflowController.message.error.writeback.message", "The raw network was restored to its pre-writeback state. No raw network mutation occurred."),
					e);
		}
	}

	public void writeBackPendingResult() {
		this.workflowService.writeBackPendingResult();
	}

	public void writeBackPendingResultWithLoadedConfiguration() {
		if (this.currentConfiguration == null)
			throw new IllegalStateException("Load a Pyrichios configuration before running Pyrichios writeback");
		this.writeBackPendingResult();
	}

	public boolean hasPendingWriteBack() {
		return this.workflowService.hasPendingWriteBack();
	}

	public ChiosGuiResultTableModel getResultModel() {
		return this.workflowService.getResultModel();
	}

	private String formatLoadedConfigurationStatus(ChiosProjectConfiguration configuration) {
		return String.format(
				this.i18n.getString("ChiosGuiWorkflowController.message.config.status.loaded", "Loaded Pyrichios configuration with alignment(s): %s"),
				this.joinAlignmentNames(configuration));
	}

	private String joinAlignmentNames(ChiosProjectConfiguration configuration) {
		List<String> names = this.alignmentNames(configuration);
		StringBuilder sb = new StringBuilder();
		for (String name : names) {
			if (sb.length() > 0)
				sb.append(", ");
			sb.append(name);
		}
		return sb.toString();
	}

	private List<String> alignmentNames(ChiosProjectConfiguration configuration) {
		List<String> names = new ArrayList<String>();
		for (ChiosStraightProjectSpec.AlignmentParameters alignment : configuration.getAlignments())
			names.add(alignment.getAlignmentName());
		return names;
	}

	/** Fixture helper for test and demo code. Not called from any production path. */
	public static ChiosStraightProjectSpec.AlignmentParameters defaultVPW300Alignment() {
		return new ChiosStraightProjectSpec.AlignmentParameters(
				"VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL,
				ChiosStraightProjectFactory.VPW300_B_HAT);
	}
}
