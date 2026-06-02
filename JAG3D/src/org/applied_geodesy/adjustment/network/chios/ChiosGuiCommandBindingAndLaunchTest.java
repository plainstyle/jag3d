/***********************************************************************
 * CHIOS Stage 10H: production GUI command binding and launch gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosGuiCommandBindingAndLaunchTest {
	private static final double SOLVE_TOL = 1.0e-4;
	private static final double ATOL = 1.0e-12;
	private static final double E589 = 266198.000;
	private static final double E600 = 266100.000;
	private static final double E612 = 266030.000;
	private static final double EC = 266200.000;
	private static final double NC = 295500.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testMenuCommandsExistAndAreBound();
		testLoadConfigurationStateTransitions();
		testPreviewGuardsAndLoadedConfigurationUse();
		testWriteBackGuardsAndNetworkSafety();
		testProductionGuiSourceHasNoDefaultFallback();
		testLaunchAndManualScripts();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS GUI COMMAND BINDING AND LAUNCH GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testMenuCommandsExistAndAreBound() throws Exception {
		System.out.println("=== 1. CHIOS menu commands exist and dispatch to controller actions ===");

		Class<?> menuItemTypeClass =
				Class.forName("org.applied_geodesy.jag3d.ui.menu.MenuItemType");
		checkEnumConstant(menuItemTypeClass, "CHIOS_LOAD_CONFIGURATION");
		checkEnumConstant(menuItemTypeClass, "CHIOS_PREVIEW");
		checkEnumConstant(menuItemTypeClass, "CHIOS_WRITE_BACK");

		String menuBuilder = readSource(
				"JAG3D/src/org/applied_geodesy/jag3d/ui/menu/UIMenuBuilder.java",
				"src/org/applied_geodesy/jag3d/ui/menu/UIMenuBuilder.java");
		checkContains("Load Configuration menu item created",
				menuBuilder,
				"MenuItemType.CHIOS_LOAD_CONFIGURATION");
		checkContains("Preview menu item created",
				menuBuilder,
				"MenuItemType.CHIOS_PREVIEW");
		checkContains("Write Back menu item created",
				menuBuilder,
				"MenuItemType.CHIOS_WRITE_BACK");
		checkContains("CHIOS menu items use the real menu event handler",
				menuBuilder,
				"this.menuEventHandler, true");

		String handler = readSource(
				"JAG3D/src/org/applied_geodesy/jag3d/ui/menu/MenuEventHandler.java",
				"src/org/applied_geodesy/jag3d/ui/menu/MenuEventHandler.java");
		checkContains("Load command dispatches to controller file chooser",
				handler,
				"ChiosGuiWorkflowController.getInstance().loadConfigurationFromFileChooser()");
		checkContains("Preview command dispatches to current-project preview",
				handler,
				"ChiosGuiWorkflowController.getInstance().runPreviewFromCurrentProject()");
		checkContains("Write Back command dispatches to confirmation/writeback",
				handler,
				"ChiosGuiWorkflowController.getInstance().confirmAndWriteBackPendingResult()");
	}

	private static void testLoadConfigurationStateTransitions() throws Exception {
		System.out.println("\n=== 2. Load Configuration updates state only after valid config load ===");

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		Path validConfig = writeConfigFile(vpw300Config());
		ChiosProjectConfiguration loaded = controller.loadConfiguration(validConfig);

		checkTrue("valid load stores returned config", controller.getConfiguration() == loaded);
		checkEquals("loaded alignment name available",
				controller.getConfigurationAlignmentNames().get(0), "VPW300");
		checkContains("status text reports loaded alignment",
				controller.getConfigurationStatusText(), "VPW300");

		ChiosProjectConfiguration previous = controller.getConfiguration();
		String previousStatus = controller.getConfigurationStatusText();
		boolean invalidThrew = false;
		try {
			controller.loadConfiguration(writeTextFile("INVALID_CHIOS_CONFIG\n"));
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			invalidThrew = true;
			System.out.println("  invalid load error: " + e.getMessage());
		}

		checkTrue("invalid config parse fails", invalidThrew);
		checkTrue("invalid config does not replace previous valid config",
				controller.getConfiguration() == previous);
		checkEquals("invalid config leaves status unchanged",
				controller.getConfigurationStatusText(), previousStatus);

		String controllerSource = controllerSource();
		String loadChooserBody = methodBody(controllerSource, "loadConfigurationFromFileChooser");
		checkContains("load action opens a real file chooser",
				loadChooserBody, "DefaultFileChooser.showOpenDialog");
		checkContains("load action loads selected file through controller",
				loadChooserBody, "this.loadConfiguration(selectedFile.toPath())");
		checkContains("load action reports success",
				loadChooserBody, "OptionDialog.showInformationDialog");
		checkContains("load action reports failure",
				loadChooserBody, "OptionDialog.showThrowableDialog");
	}

	private static void testPreviewGuardsAndLoadedConfigurationUse() throws Exception {
		System.out.println("\n=== 3. Preview refuses missing config and uses the loaded config only ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();

		boolean missingConfigThrew = false;
		try {
			controller.previewWithLoadedConfiguration(fixture.getNetwork(), false);
		}
		catch (IllegalStateException e) {
			missingConfigThrew = true;
			System.out.println("  missing-config preview guard: " + e.getMessage());
		}
		checkTrue("preview refuses to run without loaded config", missingConfigThrew);

		controller.loadConfiguration(writeConfigFile(wrongAlignmentConfig()));
		boolean wrongConfigThrew = false;
		try {
			controller.previewWithLoadedConfiguration(fixture.getNetwork(), false);
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			wrongConfigThrew = true;
			System.out.println("  loaded wrong-config preview error: " + e.getMessage());
		}
		checkTrue("preview uses loaded config instead of any VPW300 fallback",
				wrongConfigThrew);

		controller.loadConfiguration(writeConfigFile(vpw300Config()));
		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.previewWithLoadedConfiguration(fixture.getNetwork(), false);
		checkEquals("loaded VPW300 preview state",
				preview.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("loaded VPW300 preview creates pending writeback",
				controller.hasPendingWriteBack());
		checkEquals("loaded VPW300 preview model ready",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.READY);

		String controllerSource = controllerSource();
		String runPreviewBody = methodBody(controllerSource, "runPreviewFromCurrentProject");
		checkContains("preview action reads current JAG3D adjustment manager",
				runPreviewBody, "SQLManager.getInstance().getAdjustmentManager()");
		checkContains("preview action runs against current NetworkAdjustment",
				runPreviewBody, "adjustmentManager.getNetworkAdjustment()");
		checkContains("preview action calls loaded-configuration preview",
				runPreviewBody, "this.previewWithLoadedConfiguration(rawNetwork, true)");
		checkFalse("preview action does not call defaultVPW300Alignment()",
				runPreviewBody.contains("defaultVPW300Alignment("));
	}

	private static void testWriteBackGuardsAndNetworkSafety() throws Exception {
		System.out.println("\n=== 4. Write Back guard, pending-result management, and network safety ===");

		ChiosGuiWorkflowController emptyController = new ChiosGuiWorkflowController();
		emptyController.setConfiguration(vpw300Config());
		boolean noPreviewThrew = false;
		try {
			emptyController.writeBackPendingResultWithLoadedConfiguration();
		}
		catch (IllegalStateException e) {
			noPreviewThrew = true;
			System.out.println("  no-preview writeback guard: " + e.getMessage());
		}
		checkTrue("writeback refuses without pending successful preview", noPreviewThrew);
		checkFalse("no-preview controller has no pending writeback",
				emptyController.hasPendingWriteBack());

		RawNetwork raw = buildRawNetwork(
				"VPW300(4,N,589)",
				"VPW300(4,N,600)",
				"VPW300(4,N,612)");
		Snapshot before = Snapshot.capture(raw);
		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		controller.loadConfiguration(writeConfigFile(vpw300Config()));
		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.previewWithLoadedConfiguration(raw.network, false);

		checkTrue("successful preview creates pending result",
				controller.hasPendingWriteBack());
		checkTrue("preview converged before writeback",
				preview.getAdjustmentResult().isConverged());
		checkSnapshot("preview-only", raw, before);

		controller.writeBackPendingResultWithLoadedConfiguration();
		checkFalse("pending preview is consumed after writeback",
				controller.hasPendingWriteBack());
		checkEquals("writeback result model committed",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.COMMITTED);
		checkStableUnchanged(raw, before);
		checkOrdinaryObservationsUnchanged(raw, before);
		checkDynamicWriteBack(raw.dyn589, before,
				findPointResult(preview.getAdjustmentResult(), raw.dyn589.getName()));
		checkDynamicWriteBack(raw.dyn600, before,
				findPointResult(preview.getAdjustmentResult(), raw.dyn600.getName()));
		checkDynamicWriteBack(raw.dyn612, before,
				findPointResult(preview.getAdjustmentResult(), raw.dyn612.getName()));
		checkConvention(raw.dyn589);
		checkConvention(raw.dyn600);
		checkConvention(raw.dyn612);

		Snapshot afterFirstWriteBack = Snapshot.capture(raw);
		boolean repeatWritebackThrew = false;
		try {
			controller.writeBackPendingResultWithLoadedConfiguration();
		}
		catch (IllegalStateException e) {
			repeatWritebackThrew = true;
			System.out.println("  repeat-writeback guard: " + e.getMessage());
		}
		checkTrue("repeat writeback is refused after pending preview is consumed",
				repeatWritebackThrew);
		checkSnapshot("repeat-writeback-refused", raw, afterFirstWriteBack);

		String controllerSource = controllerSource();
		String confirmBody = methodBody(controllerSource, "confirmAndWriteBackPendingResult");
		checkContains("writeback action asks for confirmation",
				confirmBody, "OptionDialog.showConfirmationDialog");
		checkContains("writeback action requires OK confirmation",
				confirmBody, "ButtonType.OK");
		checkContains("writeback action writes only after loaded-config guard",
				confirmBody, "this.writeBackPendingResultWithLoadedConfiguration()");
		checkFalse("writeback action does not call defaultVPW300Alignment()",
				confirmBody.contains("defaultVPW300Alignment("));
	}

	private static void testProductionGuiSourceHasNoDefaultFallback() throws Exception {
		System.out.println("\n=== 5. GUI production source has no default VPW300 fallback ===");

		String controllerSource = controllerSource();
		for (String methodName : Arrays.asList(
				"loadConfigurationFromFileChooser",
				"runPreviewFromCurrentProject",
				"confirmAndWriteBackPendingResult",
				"previewWithLoadedConfiguration",
				"writeBackPendingResultWithLoadedConfiguration")) {
			String body = methodBody(controllerSource, methodName);
			checkFalse(methodName + " does not call defaultVPW300Alignment()",
					body.contains("defaultVPW300Alignment("));
		}
	}

	private static void testLaunchAndManualScripts() throws Exception {
		System.out.println("\n=== 6. Runnable launcher and manual GUI validation script exist ===");

		Path launcher = firstExisting(
				"JAG3D/scripts/run_chios_stage10h_jag3d_gui.sh",
				"scripts/run_chios_stage10h_jag3d_gui.sh");
		checkTrue("Stage 10H launcher exists", Files.exists(launcher));
		checkTrue("Stage 10H launcher is executable", Files.isExecutable(launcher));
		String launcherCommandOutput = runAndCapture(launcher, "--print-command");
		checkContains("launcher prints compile command",
				launcherCommandOutput, "COMPILE: javac");
		checkContains("launcher prints JAG3D launch command",
				launcherCommandOutput, "org.applied_geodesy.jag3d.JAG3DApp");
		checkContains("launcher uses JavaFX controls module",
				launcherCommandOutput, "javafx.controls");

		Path manual = firstExisting(
				"JAG3D/scripts/chios_stage10h_manual_gui_validation.sh",
				"scripts/chios_stage10h_manual_gui_validation.sh");
		checkTrue("manual GUI validation script exists", Files.exists(manual));
		checkTrue("manual GUI validation script is executable", Files.isExecutable(manual));
		String manualOutput = runAndCapture(manual);
		checkContains("manual steps include load configuration",
				manualOutput, "Analysis > Load CHIOS configuration");
		checkContains("manual steps include preview",
				manualOutput, "Analysis > CHIOS preview");
		checkContains("manual steps include result table inspection",
				manualOutput, "Inspect the CHIOS result table");
		checkContains("manual steps include confirmed writeback",
				manualOutput, "Confirm the writeback");
		checkContains("manual steps include dynamic coordinate convention",
				manualOutput, "JAG3D X equals the displayed derived Northing");
		checkContains("manual steps include stable-point verification",
				manualOutput, "stable/reference points retain their pre-writeback coordinates");
	}

	private static ChiosProjectConfiguration vpw300Config() {
		return ChiosProjectConfiguration.of(
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT));
	}

	private static ChiosProjectConfiguration wrongAlignmentConfig() {
		return ChiosProjectConfiguration.of(
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW301",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT));
	}

	private static Path writeConfigFile(ChiosProjectConfiguration config) throws Exception {
		return writeTextFile(ChiosProjectConfigurationPersistenceService.serialise(config));
	}

	private static Path writeTextFile(String text) throws Exception {
		Path path = Files.createTempFile("chios-stage10h-config-", ".chios");
		Files.write(path, text.getBytes(StandardCharsets.UTF_8));
		path.toFile().deleteOnExit();
		return path;
	}

	private static RawNetwork buildRawNetwork(
			String dynamic589Name,
			String dynamic600Name,
			String dynamic612Name) {
		RawNetwork raw = new RawNetwork();
		raw.network = new NetworkAdjustment();

		raw.stableA = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA,
				ChiosStraightProjectFactory.VPW300_EA);
		raw.stableB = new Point2D("VPW300-B",
				ChiosStraightProjectFactory.VPW300_NB,
				ChiosStraightProjectFactory.VPW300_EB);
		raw.stableC = new Point2D("VPW300-C", NC, EC);

		raw.dyn589 = new Point2D(dynamic589Name,
				ChiosStraightProjectFactory.northing(E589) + 0.25, E589);
		raw.dyn600 = new Point2D(dynamic600Name,
				ChiosStraightProjectFactory.northing(E600) - 0.40, E600);
		raw.dyn612 = new Point2D(dynamic612Name,
				ChiosStraightProjectFactory.northing(E612) + 0.15, E612);

		raw.stableToStableDirection =
				new Direction(1, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		raw.stableToStableDistance =
				new HorizontalDistance(2, raw.stableA, raw.stableB, 0, 0, 0, 0.003, 0);
		raw.ordinaryDirection =
				new Direction(3, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
		raw.ordinaryDistance =
				new HorizontalDistance(4, raw.stableA, raw.stableC, 0, 0, 0, 0.003, 0);
		new Direction(5, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(6, raw.stableA, raw.dyn589, 0, 0, 0, 0.003, 0);
		new Direction(7, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(8, raw.stableB, raw.dyn612, 0, 0, 0, 0.003, 0);
		new Direction(9, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(10, raw.stableC, raw.dyn600, 0, 0, 0, 0.003, 0);
		new Direction(11, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(12, raw.dyn589, raw.stableB, 0, 0, 0, 0.003, 0);
		new Direction(13, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(14, raw.dyn589, raw.dyn612, 0, 0, 0, 0.003, 0);

		addNewPoint(raw.network, raw.stableA);
		addNewPoint(raw.network, raw.stableB);
		addNewPoint(raw.network, raw.stableC);
		addNewPoint(raw.network, raw.dyn589);
		addNewPoint(raw.network, raw.dyn600);
		addNewPoint(raw.network, raw.dyn612);
		return raw;
	}

	private static void addNewPoint(NetworkAdjustment network, Point2D point) {
		if (!network.addNewPoint(point, null))
			throw new IllegalStateException("Failed to add raw point: " + point.getName());
	}

	private static void checkSnapshot(String label, RawNetwork raw, Snapshot before) {
		checkInt(label + " observation count",
				raw.network.getNumberOfObservations(), before.observationCount);
		checkInt(label + " unknown count",
				raw.network.getNumberOfUnknownParameters(), before.unknownCount);
		for (Point point : before.pointCoordinates.keySet()) {
			double[] values = before.pointCoordinates.get(point);
			checkClose(label + " " + point.getName() + " X", point.getX(), values[0], ATOL);
			checkClose(label + " " + point.getName() + " Y", point.getY(), values[1], ATOL);
			checkClose(label + " " + point.getName() + " X0", point.getX0(), values[2], ATOL);
			checkClose(label + " " + point.getName() + " Y0", point.getY0(), values[3], ATOL);
		}
		checkOrdinaryObservationsUnchanged(raw, before);
	}

	private static void checkStableUnchanged(RawNetwork raw, Snapshot before) {
		checkPointUnchanged("stable A", raw.stableA, before);
		checkPointUnchanged("stable B", raw.stableB, before);
		checkPointUnchanged("stable C", raw.stableC, before);
	}

	private static void checkPointUnchanged(String label, Point point, Snapshot before) {
		double[] values = before.pointCoordinates.get(point);
		checkClose(label + " X", point.getX(), values[0], ATOL);
		checkClose(label + " Y", point.getY(), values[1], ATOL);
		checkClose(label + " X0", point.getX0(), values[2], ATOL);
		checkClose(label + " Y0", point.getY0(), values[3], ATOL);
	}

	private static void checkOrdinaryObservationsUnchanged(RawNetwork raw, Snapshot before) {
		checkObservationUnchanged("stable-stable direction", raw.stableToStableDirection, before);
		checkObservationUnchanged("stable-stable distance", raw.stableToStableDistance, before);
		checkObservationUnchanged("ordinary direction", raw.ordinaryDirection, before);
		checkObservationUnchanged("ordinary distance", raw.ordinaryDistance, before);
	}

	private static void checkObservationUnchanged(String label, Observation observation,
			Snapshot before) {
		double[] values = before.observationValues.get(observation);
		checkClose(label + " value", observation.getValueApriori(), values[0], ATOL);
		checkClose(label + " std", observation.getStd(), values[1], ATOL);
		checkClose(label + " uncertainty distance",
				observation.getDistanceForUncertaintyModel(), values[2], ATOL);
	}

	private static void checkDynamicWriteBack(Point2D rawPoint, Snapshot before,
			ChiosPointResult pointResult) {
		double[] values = before.pointCoordinates.get(rawPoint);
		checkTrue(rawPoint.getName() + " X changed by writeback",
				Math.abs(rawPoint.getX() - values[0]) > ATOL);
		checkClose(rawPoint.getName() + " adjusted Easting in JAG3D Y",
				rawPoint.getY(), pointResult.getAdjustedEasting(), ATOL);
		checkClose(rawPoint.getName() + " derived Northing in JAG3D X",
				rawPoint.getX(), pointResult.getDerivedNorthing(), ATOL);
		checkClose(rawPoint.getName() + " persisted Easting in Y0",
				rawPoint.getY0(), pointResult.getAdjustedEasting(), ATOL);
		checkClose(rawPoint.getName() + " persisted Northing in X0",
				rawPoint.getX0(), pointResult.getDerivedNorthing(), ATOL);
	}

	private static void checkConvention(Point2D rawPoint) {
		checkClose(rawPoint.getName() + " X stores Northing",
				rawPoint.getX(), ChiosStraightProjectFactory.northing(rawPoint.getY()), SOLVE_TOL);
		checkApart(rawPoint.getName() + " swapped E/N detectable",
				ChiosStraightProjectFactory.northing(rawPoint.getX()), rawPoint.getY(), 1.0);
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result,
			String pointName) {
		for (ChiosPointResult pointResult : result.getAllPointResults())
			if (pointResult.getPointName().equals(pointName))
				return pointResult;
		throw new IllegalStateException("Missing point result: " + pointName);
	}

	private static String controllerSource() throws Exception {
		return readSource(
				"JAG3D/src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java",
				"src/org/applied_geodesy/jag3d/ui/chios/ChiosGuiWorkflowController.java");
	}

	private static String readSource(String rootRelative, String jag3dRelative) throws Exception {
		Path path = firstExisting(rootRelative, jag3dRelative);
		return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
	}

	private static Path firstExisting(String rootRelative, String jag3dRelative) {
		Path rootPath = Paths.get(rootRelative);
		if (Files.exists(rootPath))
			return rootPath;
		return Paths.get(jag3dRelative);
	}

	private static String methodBody(String source, String methodName) {
		int method = source.indexOf(" " + methodName + "(");
		if (method < 0)
			throw new IllegalStateException("Method not found: " + methodName);
		int open = source.indexOf('{', method);
		if (open < 0)
			throw new IllegalStateException("Method body not found: " + methodName);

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
		throw new IllegalStateException("Unclosed method body: " + methodName);
	}

	private static String runAndCapture(Path script, String... args) throws Exception {
		String[] command = new String[args.length + 1];
		command[0] = script.toString();
		System.arraycopy(args, 0, command, 1, args.length);
		Process process = new ProcessBuilder(command)
				.redirectErrorStream(true)
				.start();
		StringBuilder output = new StringBuilder();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(
				process.getInputStream(), StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null)
				output.append(line).append('\n');
		}
		int exit = process.waitFor();
		if (exit != 0)
			throw new IllegalStateException("Script failed: " + script + "\n" + output);
		return output.toString();
	}

	private static void checkEnumConstant(Class<?> enumClass, String expected) {
		boolean found = false;
		for (Object constant : enumClass.getEnumConstants()) {
			if (expected.equals(((Enum<?>)constant).name()))
				found = true;
		}
		checkTrue("MenuItemType." + expected + " exists", found);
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
		System.out.printf("  [%s] %-62s contains=%s%n",
				ok ? "PASS" : "FAIL", what, expectedPart);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-62s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-62s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-62s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-62s |delta|=%.3f%n",
				ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	private static final class RawNetwork {
		NetworkAdjustment network;
		Point2D stableA, stableB, stableC;
		Point2D dyn589, dyn600, dyn612;
		Direction stableToStableDirection;
		HorizontalDistance stableToStableDistance;
		Direction ordinaryDirection;
		HorizontalDistance ordinaryDistance;
	}

	private static final class Snapshot {
		final int observationCount;
		final int unknownCount;
		final Map<Point, double[]> pointCoordinates =
				new LinkedHashMap<Point, double[]>();
		final Map<Observation, double[]> observationValues =
				new LinkedHashMap<Observation, double[]>();

		private Snapshot(RawNetwork raw) {
			this.observationCount = raw.network.getNumberOfObservations();
			this.unknownCount = raw.network.getNumberOfUnknownParameters();
			addPoint(raw.stableA);
			addPoint(raw.stableB);
			addPoint(raw.stableC);
			addPoint(raw.dyn589);
			addPoint(raw.dyn600);
			addPoint(raw.dyn612);
			addObservation(raw.stableToStableDirection);
			addObservation(raw.stableToStableDistance);
			addObservation(raw.ordinaryDirection);
			addObservation(raw.ordinaryDistance);
		}

		static Snapshot capture(RawNetwork raw) {
			return new Snapshot(raw);
		}

		private void addPoint(Point point) {
			this.pointCoordinates.put(point, new double[] {
					point.getX(),
					point.getY(),
					point.getX0(),
					point.getY0()
			});
		}

		private void addObservation(Observation observation) {
			this.observationValues.put(observation, new double[] {
					observation.getValueApriori(),
					observation.getStd(),
					observation.getDistanceForUncertaintyModel()
			});
		}
	}
}
