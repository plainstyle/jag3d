/***********************************************************************
 * CHIOS Stage 10H-fix: persisted VPW300 configuration resource gate.
 *
 * Proves the repository ships a loadable explicit VPW300 CHIOS project
 * configuration and that the existing GUI/backend workflow can use that
 * file without mutating stable/reference points. The persisted file uses
 * ChiosProjectConfigurationPersistenceService format; no parallel config
 * format is introduced here.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosVPW300ConfigurationResourceTest {
	public static final String CONFIG_RESOURCE_PATH =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios";

	private static final double ATOL = 1.0e-12;
	private static final double SOLVE_TOL = 1.0e-4;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		Path configFile = resolveConfigFile();
		ChiosProjectConfiguration config = testResourceExistsAndLoads(configFile);
		testGuiLoadingPathUsesPersistedResource(configFile);
		testResourceDrivesBackendWithoutStableMutation(configFile, config);

		System.out.println("\n=================================================");
		if (failures == 0) {
			System.out.println("CHIOS VPW300 CONFIGURATION RESOURCE GATE PASSED");
			System.out.println("Load this CHIOS configuration in the GUI:");
			System.out.println("  " + configFile.toAbsolutePath().normalize());
		}
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static ChiosProjectConfiguration testResourceExistsAndLoads(Path configFile) throws Exception {
		System.out.println("=== 1. Persisted VPW300 CHIOS configuration resource exists and loads ===");

		checkTrue("resource file exists", Files.isRegularFile(configFile));
		System.out.println("  resource: " + configFile.toAbsolutePath().normalize());

		String text = new String(Files.readAllBytes(configFile), StandardCharsets.UTF_8);
		checkTrue("resource uses native persistence header",
				text.startsWith(ChiosProjectConfigurationPersistenceService.HEADER));

		ChiosProjectConfiguration config =
				ChiosProjectConfigurationPersistenceService.deserialise(text);
		checkInt("alignment count", config.getAlignmentCount(), 1);
		checkTrue("configuration has VPW300 alignment", config.hasAlignment("VPW300"));

		ChiosStraightProjectSpec.AlignmentParameters alignment =
				config.findAlignment("VPW300");
		checkNotNull("VPW300 alignment loaded", alignment);
		checkEquals("alignment name", alignment.getAlignmentName(), "VPW300");
		checkExact("straight-line malSlope", alignment.getMalSlope(),
				ChiosStraightProjectFactory.VPW300_M_AL);
		checkExact("shared bHat/intercept", alignment.getIntercept(),
				ChiosStraightProjectFactory.VPW300_B_HAT);
		checkExact("fixedPierNum", alignment.getFixedPierNum(), 0.0);
		checkExact("expansionGap", alignment.getExpansionGap(), 1.0);
		checkClose("alignment northing at VPW300-A easting",
				alignment.getNorthing(ChiosStraightProjectFactory.VPW300_EA),
				ChiosStraightProjectFactory.VPW300_NA,
				1.0e-9);
		checkClose("alignment northing at VPW300-B easting",
				alignment.getNorthing(ChiosStraightProjectFactory.VPW300_EB),
				ChiosStraightProjectFactory.VPW300_NB,
				1.0e-9);

		return config;
	}

	private static void testGuiLoadingPathUsesPersistedResource(Path configFile) throws Exception {
		System.out.println("\n=== 2. Existing GUI configuration loading path uses the persisted resource ===");

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		ChiosProjectConfiguration loaded = controller.loadConfiguration(configFile);

		checkNotNull("controller.loadConfiguration returns config", loaded);
		checkTrue("loaded config stored in controller", controller.getConfiguration() == loaded);
		checkInt("controller alignment count", loaded.getAlignmentCount(), 1);
		checkEquals("controller first alignment name",
				controller.getConfigurationAlignmentNames().get(0), "VPW300");
		checkContains("controller status lists VPW300",
				controller.getConfigurationStatusText(), "VPW300");
	}

	private static void testResourceDrivesBackendWithoutStableMutation(
			Path configFile,
			ChiosProjectConfiguration config) throws Exception {
		System.out.println("\n=== 3. Persisted VPW300 config drives preview/writeback safely ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosStraightProjectSpec preSpec =
				new ChiosReadOnlyNetworkAdapter(config.getAlignments()).inspect(fixture.getNetwork());
		checkInt("fixture stable/reference point count", preSpec.getStablePoints().size(), 2);
		checkInt("fixture dynamic point count", preSpec.getDynamicPoints().size(), 2);
		checkInt("fixture dynamic group count", preSpec.getDynamicGroups().size(), 1);

		ChiosStraightProjectSpec.DynamicGroupSpec group = preSpec.getDynamicGroups().get(0);
		checkEquals("dynamic group alignment", group.getKey().getAlignmentName(), "VPW300");
		checkInt("dynamic group module", group.getKey().getModuleNumber(), 4);
		checkEquals("dynamic group side", Character.valueOf(group.getKey().getSide()), Character.valueOf('N'));
		checkInt("dynamic group point count", group.getPoints().size(), 2);
		for (ChiosStraightProjectSpec.DynamicPointSpec dynamicPoint : preSpec.getDynamicPoints()) {
			ChiosDynamicPointId id = dynamicPoint.getId();
			checkEquals(dynamicPoint.getPoint().getName() + " parsed alignment",
					id.getAlignmentName(), "VPW300");
			checkInt(dynamicPoint.getPoint().getName() + " parsed module",
					id.getModuleNumber(), 4);
			checkEquals(dynamicPoint.getPoint().getName() + " parsed side",
					Character.valueOf(id.getSide()), Character.valueOf('N'));
			checkClose(dynamicPoint.getPoint().getName() + " movement factor from config",
					dynamicPoint.getMovementFactor(), id.getNum(), ATOL);
		}

		Map<Point, double[]> stableBefore = snapshot(preSpec.getStablePoints());
		Map<Point, double[]> dynamicBefore = snapshotDynamic(preSpec);

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		controller.loadConfiguration(configFile);
		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.previewWithLoadedConfiguration(fixture.getNetwork(), false);

		checkEquals("preview state", preview.getState(), EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("preview converges", preview.getAdjustmentResult().isConverged());
		checkInt("preview dynamic group count", preview.getSpec().getDynamicGroups().size(), 1);
		checkStableUnchanged("after preview", stableBefore);
		checkDynamicUnchanged("after preview", dynamicBefore);

		ChiosStraightProjectFactory.Project project = preview.getProject();
		checkInt("one shared bHat/intercept", project.getIntercepts().size(), 1);
		BestFitLineIntercept intercept = project.getIntercepts().get(0);
		checkEquals("shared intercept group id", intercept.getGroupId(), "VPW300");
		checkExact("shared intercept slope", intercept.getMalSlope(),
				ChiosStraightProjectFactory.VPW300_M_AL);
		for (DynamicPoint2D point : project.getDynamicPoints())
			checkTrue(point.getName() + " uses the shared intercept",
					point.getIntercept() == intercept);

		controller.writeBackPendingResultWithLoadedConfiguration();
		checkStableUnchanged("after writeback", stableBefore);
		checkDynamicConvention(preview);
	}

	private static Path resolveConfigFile() {
		Path path = Paths.get(CONFIG_RESOURCE_PATH);
		if (Files.exists(path))
			return path;

		Path fromJag3dDir = Paths.get(
				"resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios");
		if (Files.exists(fromJag3dDir))
			return fromJag3dDir;

		return path;
	}

	private static Map<Point, double[]> snapshot(Iterable<? extends Point> points) {
		Map<Point, double[]> result = new LinkedHashMap<Point, double[]>();
		for (Point point : points)
			result.put(point, new double[] { point.getX(), point.getY(), point.getX0(), point.getY0() });
		return result;
	}

	private static Map<Point, double[]> snapshotDynamic(ChiosStraightProjectSpec spec) {
		Map<Point, double[]> result = new LinkedHashMap<Point, double[]>();
		for (ChiosStraightProjectSpec.DynamicPointSpec dynamicPoint : spec.getDynamicPoints()) {
			Point point = dynamicPoint.getPoint();
			result.put(point, new double[] { point.getX(), point.getY(), point.getX0(), point.getY0() });
		}
		return result;
	}

	private static void checkStableUnchanged(String label, Map<Point, double[]> before) {
		for (Map.Entry<Point, double[]> entry : before.entrySet())
			checkPointUnchanged(label + " stable/reference " + entry.getKey().getName(),
					entry.getKey(), entry.getValue());
	}

	private static void checkDynamicUnchanged(String label, Map<Point, double[]> before) {
		for (Map.Entry<Point, double[]> entry : before.entrySet())
			checkPointUnchanged(label + " dynamic " + entry.getKey().getName(),
					entry.getKey(), entry.getValue());
	}

	private static void checkPointUnchanged(String label, Point point, double[] before) {
		checkClose(label + " X",  point.getX(),  before[0], ATOL);
		checkClose(label + " Y",  point.getY(),  before[1], ATOL);
		checkClose(label + " X0", point.getX0(), before[2], ATOL);
		checkClose(label + " Y0", point.getY0(), before[3], ATOL);
	}

	private static void checkDynamicConvention(ChiosReadWriteAdapterWorkflowService.Result preview) {
		Map<String, ChiosPointResult> resultsByPoint = new LinkedHashMap<String, ChiosPointResult>();
		for (ChiosPointResult pointResult : preview.getAdjustmentResult().getAllPointResults())
			resultsByPoint.put(pointResult.getPointName(), pointResult);

		for (ChiosStraightProjectSpec.DynamicPointSpec dynamicPoint : preview.getSpec().getDynamicPoints()) {
			Point rawPoint = dynamicPoint.getPoint();
			ChiosPointResult pointResult = resultsByPoint.get(rawPoint.getName());
			checkNotNull(rawPoint.getName() + " point result exists", pointResult);
			if (pointResult == null)
				continue;
			checkClose(rawPoint.getName() + " JAG3D X = derived Northing",
					rawPoint.getX(), pointResult.getDerivedNorthing(), SOLVE_TOL);
			checkClose(rawPoint.getName() + " JAG3D Y = adjusted Easting",
					rawPoint.getY(), pointResult.getAdjustedEasting(), SOLVE_TOL);
			checkClose(rawPoint.getName() + " line equation N = m*E + bHat",
					rawPoint.getX(),
					ChiosStraightProjectFactory.VPW300_M_AL * rawPoint.getY() +
							preview.getAdjustmentResult().getGroupResults().get(0).getBHat(),
					SOLVE_TOL);
			checkApart(rawPoint.getName() + " swapped convention remains detectable",
					ChiosStraightProjectFactory.VPW300_M_AL * rawPoint.getX() +
							preview.getAdjustmentResult().getGroupResults().get(0).getBHat(),
					rawPoint.getY(),
					1.0);
		}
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

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s |delta|=%.3f%n",
				ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}
}
