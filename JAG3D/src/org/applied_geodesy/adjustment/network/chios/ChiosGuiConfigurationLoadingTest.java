/***********************************************************************
 * CHIOS Stage 10G: GUI configuration loading gate.
 *
 * Verifies the minimum GUI workflow for loading an explicit CHIOS
 * project configuration into ChiosGuiWorkflowController.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosGuiConfigurationLoadingTest {
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testMenuActionPresent();
		testValidConfigurationLoadsAndReportsAlignmentNames();
		testInvalidConfigurationDoesNotReplacePreviousValidConfiguration();
		testMissingConfigurationBlocksPreviewAndWriteBack();
		testLoadedValidVPW300ConfigurationRunsConfiguredWorkflow();
		testProductionGuiPathsDoNotCallDefaultVPW300Alignment();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS GUI CONFIGURATION LOADING GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testMenuActionPresent() throws Exception {
		System.out.println("=== 1. GUI menu action for loading CHIOS configuration exists ===");

		Class<?> menuItemTypeClass =
				Class.forName("org.applied_geodesy.jag3d.ui.menu.MenuItemType");
		boolean hasLoadConfiguration = false;
		for (Object constant : menuItemTypeClass.getEnumConstants()) {
			String name = ((Enum<?>)constant).name();
			if ("CHIOS_LOAD_CONFIGURATION".equals(name))
				hasLoadConfiguration = true;
		}
		checkTrue("MenuItemType.CHIOS_LOAD_CONFIGURATION present", hasLoadConfiguration);
	}

	private static void testValidConfigurationLoadsAndReportsAlignmentNames() throws Exception {
		System.out.println("\n=== 2. Valid configuration file loads into GUI controller ===");

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		Path configFile = writeConfigFile(twoAlignmentConfig());

		ChiosProjectConfiguration loaded = controller.loadConfiguration(configFile);

		checkNotNull("loadConfiguration returns config", loaded);
		checkTrue("loaded config stored in controller via setConfiguration",
				controller.getConfiguration() == loaded);
		checkInt("loaded alignment count", loaded.getAlignmentCount(), 2);

		List<String> names = controller.getConfigurationAlignmentNames();
		checkInt("alignment names available for display", names.size(), 2);
		checkEquals("first loaded alignment name", names.get(0), "VPW300");
		checkEquals("second loaded alignment name", names.get(1), "AUX");

		String status = controller.getConfigurationStatusText();
		checkContains("status confirms VPW300", status, "VPW300");
		checkContains("status confirms AUX", status, "AUX");
		System.out.println("  status: " + status);
	}

	private static void testInvalidConfigurationDoesNotReplacePreviousValidConfiguration()
			throws Exception {
		System.out.println("\n=== 3. Invalid configuration does not replace previous valid config ===");

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		controller.loadConfiguration(writeConfigFile(twoAlignmentConfig()));
		ChiosProjectConfiguration previous = controller.getConfiguration();
		String previousStatus = controller.getConfigurationStatusText();

		Path invalidFile = writeTextFile("not a CHIOS config\n");
		boolean threw = false;
		try {
			controller.loadConfiguration(invalidFile);
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
			System.out.println("  parser error: " + e.getMessage());
		}

		checkTrue("invalid config parsing fails", threw);
		checkTrue("previous config object remains installed",
				controller.getConfiguration() == previous);
		checkEquals("status text remains the previous valid status",
				controller.getConfigurationStatusText(), previousStatus);
		checkInt("previous alignment names still available",
				controller.getConfigurationAlignmentNames().size(), 2);
		checkEquals("previous first alignment still VPW300",
				controller.getConfigurationAlignmentNames().get(0), "VPW300");
	}

	private static void testMissingConfigurationBlocksPreviewAndWriteBack() throws Exception {
		System.out.println("\n=== 4. Missing GUI configuration blocks preview and writeback ===");

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();

		boolean previewThrew = false;
		try {
			controller.previewWithLoadedConfiguration(fixture.getNetwork(), false);
		}
		catch (IllegalStateException e) {
			previewThrew = true;
			System.out.println("  preview guard: " + e.getMessage());
		}
		checkTrue("previewWithLoadedConfiguration refuses missing config", previewThrew);

		boolean writeBackThrew = false;
		try {
			controller.writeBackPendingResultWithLoadedConfiguration();
		}
		catch (IllegalStateException e) {
			writeBackThrew = true;
			System.out.println("  writeback guard: " + e.getMessage());
		}
		checkTrue("writeBackPendingResultWithLoadedConfiguration refuses missing config",
				writeBackThrew);
	}

	private static void testLoadedValidVPW300ConfigurationRunsConfiguredWorkflow()
			throws Exception {
		System.out.println("\n=== 5. Loaded valid VPW300 configuration runs configured workflow ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosProjectConfiguration config =
				ChiosProjectConfiguration.of(fixture.getAlignment());
		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		controller.loadConfiguration(writeConfigFile(config));

		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.previewWithLoadedConfiguration(fixture.getNetwork(), false);
		checkEquals("configured preview state",
				preview.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("configured preview converges",
				preview.getAdjustmentResult().isConverged());
		checkEquals("configured GUI result model ready",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.READY);

		controller.writeBackPendingResultWithLoadedConfiguration();
		checkFalse("configured writeback consumes pending preview",
				controller.hasPendingWriteBack());
		checkEquals("configured writeback model committed",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.COMMITTED);
		checkTrue("configured writeback leaves result rows available",
				controller.getResultModel().getRows().size() >= 1);
	}

	private static void testProductionGuiPathsDoNotCallDefaultVPW300Alignment()
			throws Exception {
		System.out.println("\n=== 6. Production GUI preview/writeback do not call defaultVPW300Alignment() ===");

		String source = new String(
				Files.readAllBytes(controllerSourcePath()),
				StandardCharsets.UTF_8);
		for (String methodName : Arrays.asList(
				"runPreviewFromCurrentProject",
				"confirmAndWriteBackPendingResult",
				"previewWithLoadedConfiguration",
				"writeBackPendingResultWithLoadedConfiguration")) {
			String body = methodBody(source, methodName);
			checkFalse(methodName + " does not call defaultVPW300Alignment()",
					body.contains("defaultVPW300Alignment("));
		}
	}

	private static ChiosProjectConfiguration twoAlignmentConfig() {
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		ChiosStraightProjectSpec.AlignmentParameters aux =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"AUX",
						-2.0,
						500000.0,
						10.0,
						2.0);
		return ChiosProjectConfiguration.of(vpw300, aux);
	}

	private static Path writeConfigFile(ChiosProjectConfiguration config) throws Exception {
		return writeTextFile(ChiosProjectConfigurationPersistenceService.serialise(config));
	}

	private static Path writeTextFile(String text) throws Exception {
		Path path = Files.createTempFile("chios-stage10g-config-", ".chios");
		Files.write(path, text.getBytes(StandardCharsets.UTF_8));
		path.toFile().deleteOnExit();
		return path;
	}

	private static Path controllerSourcePath() {
		Path sourcePath = Paths.get(
				"JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java");
		if (Files.exists(sourcePath))
			return sourcePath;
		return Paths.get("src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java");
	}

	private static String methodBody(String source, String methodName) {
		int method = source.indexOf(" " + methodName + "(");
		if (method < 0)
			throw new IllegalStateException("Method not found in controller source: " + methodName);

		int open = source.indexOf('{', method);
		if (open < 0)
			throw new IllegalStateException("Method body not found in controller source: " + methodName);

		int depth = 0;
		for (int i = open; i < source.length(); i++) {
			char ch = source.charAt(i);
			if (ch == '{')
				depth++;
			else if (ch == '}') {
				depth--;
				if (depth == 0)
					return source.substring(open, i + 1);
			}
		}
		throw new IllegalStateException("Unclosed method body in controller source: " + methodName);
	}

	private static void checkNotNull(String what, Object value) {
		boolean ok = value != null;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkFalse(String what, boolean value) {
		checkTrue(what, !value);
	}

	private static void checkContains(String what, String text, String expectedPart) {
		boolean ok = text != null && text.contains(expectedPart);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s text=%s contains=%s%n",
				ok ? "PASS" : "FAIL", what, text, expectedPart);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}
}
