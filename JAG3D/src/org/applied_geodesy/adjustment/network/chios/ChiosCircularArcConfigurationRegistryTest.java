/***********************************************************************
 * CHIOS Stage 13B: circular arc configuration registry gate.
 *
 * Proves that circular arc alignment is selectable through the existing
 * CHIOS configuration and alignment registry path, without changing the
 * adjustment mathematics, the straight-line VPW300 behaviour, or the GUI:
 *
 *   1. The existing straight-line VPW300 .chios configuration still loads
 *      unchanged through both the legacy ChiosProjectConfiguration path and
 *      the typed ChiosAlignmentConfig/registry path.
 *   2. Straight-line VPW300 numerical results remain unchanged when the
 *      alignment is built through the registry.
 *   3. A circular arc alignment can be constructed from CHIOS configuration.
 *   4. Circular arc configuration serialises and deserialises without loss.
 *   5. Circular arc projection and chainage built through the registry match
 *      the Stage 13A direct geometry gate exactly.
 *   6. Invalid circular arc configuration is rejected.
 *   7. Missing alignment type is rejected.
 *   8. Unknown alignment type is rejected.
 *   9. No implicit VPW300 fallback is introduced.
 *  10. A failed circular arc configuration produces no raw network mutation.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.point.Point;

public class ChiosCircularArcConfigurationRegistryTest {
	private static final String CONFIG_RESOURCE_PATH =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios";

	private static final double ATOL = 1.0e-9;
	private static final double SOLVE_TOL = 1.0e-4;

	// Stage 13A circular arc geometry fixture (must match ChiosCircularArcAlignmentTest).
	private static final double CENTER_E = 1000.0;
	private static final double CENTER_N = 2000.0;
	private static final double RADIUS = 100.0;

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testStraightLineVpw300ChiosLoadsUnchanged();
		testStraightLineVpw300ResultsRemainUnchanged();
		testCircularArcConstructedFromConfiguration();
		testCircularArcConfigurationRoundTripsWithoutLoss();
		testCircularArcRegistryMatchesStage13ADirectGeometry();
		testInvalidCircularArcConfigurationRejected();
		testMissingAlignmentTypeRejected();
		testUnknownAlignmentTypeRejected();
		testNoImplicitVpw300Fallback();
		testFailedCircularArcConfigurationProducesNoRawNetworkMutation();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CIRCULAR ARC CONFIGURATION REGISTRY GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// --- 1. Existing straight-line VPW300 .chios still loads unchanged ----------

	private static void testStraightLineVpw300ChiosLoadsUnchanged() throws Exception {
		System.out.println("=== 1. Straight-line VPW300 .chios configuration still loads unchanged ===");
		Path configFile = resolveConfigFile();
		checkTrue("VPW300 .chios resource exists", Files.isRegularFile(configFile));

		String text = new String(Files.readAllBytes(configFile), StandardCharsets.UTF_8);

		// Legacy ChiosProjectConfiguration path is byte-for-byte unchanged.
		ChiosProjectConfiguration legacy =
				ChiosProjectConfigurationPersistenceService.deserialise(text);
		checkInt("legacy alignment count", legacy.getAlignmentCount(), 1);
		checkTrue("legacy has VPW300 alignment", legacy.hasAlignment("VPW300"));
		ChiosStraightProjectSpec.AlignmentParameters legacyAp = legacy.findAlignment("VPW300");
		checkExact("legacy malSlope", legacyAp.getMalSlope(), ChiosStraightProjectFactory.VPW300_M_AL);
		checkExact("legacy intercept", legacyAp.getIntercept(), ChiosStraightProjectFactory.VPW300_B_HAT);

		// Typed registry path loads the same VPW300 straight-line alignment.
		List<ChiosAlignmentConfig> configs =
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(text);
		checkInt("registry config count", configs.size(), 1);
		ChiosAlignmentConfig config = configs.get(0);
		checkEquals("registry config kind", config.getKind(), ChiosAlignmentConfig.Kind.STRAIGHT_LINE);
		checkEquals("registry config name", config.getAlignmentName(), "VPW300");

		ChiosAlignment alignment = ChiosAlignmentRegistry.create(config);
		checkTrue("registry built a straight-line alignment",
				alignment instanceof ChiosStraightProjectSpec.AlignmentParameters);
		ChiosStraightProjectSpec.AlignmentParameters registryAp =
				(ChiosStraightProjectSpec.AlignmentParameters) alignment;
		checkEquals("registry alignment name", registryAp.getAlignmentName(), "VPW300");
		checkExact("registry malSlope", registryAp.getMalSlope(), ChiosStraightProjectFactory.VPW300_M_AL);
		checkExact("registry intercept", registryAp.getIntercept(), ChiosStraightProjectFactory.VPW300_B_HAT);
		checkExact("registry fixedPierNum", registryAp.getFixedPierNum(), legacyAp.getFixedPierNum());
		checkExact("registry expansionGap", registryAp.getExpansionGap(), legacyAp.getExpansionGap());
	}

	// --- 2. Straight-line VPW300 results remain unchanged -----------------------

	private static void testStraightLineVpw300ResultsRemainUnchanged() throws Exception {
		System.out.println("\n=== 2. Straight-line VPW300 results remain unchanged through the registry ===");

		ChiosStraightProjectSpec.AlignmentParameters direct =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		ChiosAlignment registryAlignment = ChiosAlignmentRegistry.create(
				ChiosAlignmentConfig.fromStraightAlignment(direct));

		// Pure geometry: registry-built straight alignment is numerically identical.
		double[] eastings = { ChiosStraightProjectFactory.VPW300_EA, ChiosStraightProjectFactory.VPW300_EB, 266100.0 };
		for (double easting : eastings) {
			double northing = ChiosStraightProjectFactory.northing(easting);
			ChiosAlignmentProjection d = direct.project(northing, easting);
			ChiosAlignmentProjection r = registryAlignment.project(northing, easting);
			checkExact("E=" + easting + " projected Easting matches", r.getProjectedEasting(), d.getProjectedEasting());
			checkExact("E=" + easting + " projected Northing matches", r.getProjectedNorthing(), d.getProjectedNorthing());
			checkExact("E=" + easting + " chainage matches", r.getChainage(), d.getChainage());
			checkExact("E=" + easting + " signed offset matches", r.getSignedOffset(), d.getSignedOffset());
		}

		// Full backend: registry-built alignment drives the existing VPW300 workflow
		// to a converged result identical to the directly-built alignment.
		ChiosVPW300FixtureReader.FixtureNetwork fixtureDirect = ChiosVPW300FixtureReader.load();
		ChiosVPW300FixtureReader.FixtureNetwork fixtureRegistry = ChiosVPW300FixtureReader.load();

		ChiosReadWriteAdapterWorkflowService.Result directResult =
				ChiosReadWriteAdapterWorkflowService.preview(fixtureDirect.getNetwork(), direct);
		ChiosReadWriteAdapterWorkflowService.Result registryResult =
				ChiosReadWriteAdapterWorkflowService.preview(fixtureRegistry.getNetwork(), registryAlignment);

		checkTrue("direct workflow converges", directResult.getAdjustmentResult().isConverged());
		checkTrue("registry workflow converges", registryResult.getAdjustmentResult().isConverged());
		checkExact("registry bHat identical to direct bHat",
				registryResult.getAdjustmentResult().getGroupResults().get(0).getBHat(),
				directResult.getAdjustmentResult().getGroupResults().get(0).getBHat());
		checkClose("registry bHat near VPW300 truth",
				registryResult.getAdjustmentResult().getGroupResults().get(0).getBHat(),
				ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
	}

	// --- 3. Circular arc alignment constructed from configuration ---------------

	private static void testCircularArcConstructedFromConfiguration() {
		System.out.println("\n=== 3. Circular arc alignment can be constructed from CHIOS configuration ===");

		ChiosAlignmentConfig config = ccwQuarterArcConfig();
		checkEquals("config kind is circular arc", config.getKind(), ChiosAlignmentConfig.Kind.CIRCULAR_ARC);

		ChiosAlignment alignment = ChiosAlignmentRegistry.create(config);
		checkTrue("registry built a circular arc alignment",
				alignment instanceof ChiosCircularArcAlignment);
		ChiosCircularArcAlignment arc = (ChiosCircularArcAlignment) alignment;
		checkEquals("arc alignment name", arc.getAlignmentName(), "ARC_CCW");
		checkClose("arc centre Easting", arc.getCenterEasting(), CENTER_E);
		checkClose("arc centre Northing", arc.getCenterNorthing(), CENTER_N);
		checkClose("arc radius", arc.getRadius(), RADIUS);
		checkClose("arc sweep angle", arc.getSweepAngle(), Math.PI / 2.0);
		checkClose("arc length", arc.getLength(), RADIUS * Math.PI / 2.0);
		checkEquals("arc direction", arc.getDirection(),
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);
	}

	// --- 4. Circular arc configuration round-trips without loss -----------------

	private static void testCircularArcConfigurationRoundTripsWithoutLoss() {
		System.out.println("\n=== 4. Circular arc configuration serialises and deserialises without loss ===");

		ChiosAlignmentConfig original = ccwQuarterArcConfig();
		String serialised = ChiosProjectConfigurationPersistenceService.serialiseAlignmentConfigs(
				singletonConfig(original));
		checkTrue("serialised text uses V2 header",
				serialised.startsWith(ChiosProjectConfigurationPersistenceService.HEADER_V2));
		checkTrue("serialised text records circular arc type",
				serialised.contains("type=CIRCULAR_ARC"));

		List<ChiosAlignmentConfig> restored =
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(serialised);
		checkInt("restored config count", restored.size(), 1);
		ChiosAlignmentConfig rp = restored.get(0);
		checkEquals("restored kind", rp.getKind(), ChiosAlignmentConfig.Kind.CIRCULAR_ARC);
		checkEquals("restored name", rp.getAlignmentName(), original.getAlignmentName());
		checkExact("restored centre Easting", rp.getCenterEasting(), original.getCenterEasting());
		checkExact("restored centre Northing", rp.getCenterNorthing(), original.getCenterNorthing());
		checkExact("restored radius", rp.getRadius(), original.getRadius());
		checkExact("restored start angle", rp.getStartAngle(), original.getStartAngle());
		checkExact("restored sweep angle", rp.getSweepAngle(), original.getSweepAngle());
		checkEquals("restored direction", rp.getDirection(), original.getDirection());

		// Re-serialising the restored configuration is byte-for-byte identical.
		String reserialised = ChiosProjectConfigurationPersistenceService.serialiseAlignmentConfigs(restored);
		checkEquals("re-serialised text identical", reserialised, serialised);

		// A mixed straight + circular arc configuration also round-trips.
		List<ChiosAlignmentConfig> mixed = new ArrayList<ChiosAlignmentConfig>();
		mixed.add(ChiosAlignmentConfig.straightLine("VPW300",
				ChiosStraightProjectFactory.VPW300_M_AL, ChiosStraightProjectFactory.VPW300_B_HAT, 0.0, 1.0));
		mixed.add(original);
		List<ChiosAlignmentConfig> mixedRestored =
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(
						ChiosProjectConfigurationPersistenceService.serialiseAlignmentConfigs(mixed));
		checkInt("mixed config count round-trips", mixedRestored.size(), 2);
		checkEquals("mixed first kind", mixedRestored.get(0).getKind(),
				ChiosAlignmentConfig.Kind.STRAIGHT_LINE);
		checkEquals("mixed second kind", mixedRestored.get(1).getKind(),
				ChiosAlignmentConfig.Kind.CIRCULAR_ARC);
	}

	// --- 5. Registry geometry matches the Stage 13A direct geometry gate --------

	private static void testCircularArcRegistryMatchesStage13ADirectGeometry() {
		System.out.println("\n=== 5. Circular arc projection/chainage through the registry match Stage 13A ===");

		// Stage 13A direct geometry fixture.
		ChiosCircularArcAlignment direct = ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CCW", CENTER_E, CENTER_N, RADIUS, 0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, Math.PI / 2.0);

		// Same geometry, but reconstructed from a serialised CHIOS configuration
		// through the registry path.
		String serialised = ChiosProjectConfigurationPersistenceService.serialiseAlignmentConfigs(
				singletonConfig(ccwQuarterArcConfig()));
		List<ChiosAlignment> built = ChiosAlignmentRegistry.createAll(
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(serialised));
		ChiosCircularArcAlignment registry = (ChiosCircularArcAlignment) built.get(0);

		double midEasting = CENTER_E + RADIUS / Math.sqrt(2.0);
		double midNorthing = CENTER_N + RADIUS / Math.sqrt(2.0);

		assertProjectionsMatch("start", direct, registry, CENTER_N, CENTER_E + RADIUS);
		assertProjectionsMatch("mid", direct, registry, midNorthing, midEasting);
		assertProjectionsMatch("end", direct, registry, CENTER_N + RADIUS, CENTER_E);

		double midChainage = RADIUS * Math.PI / 4.0;
		checkExact("registry derived Northing at mid chainage",
				registry.getDerivedNorthing(midChainage), direct.getDerivedNorthing(midChainage));
		checkExact("registry derived Easting at mid chainage",
				registry.getDerivedEasting(midChainage), direct.getDerivedEasting(midChainage));
		checkExact("registry arc length", registry.getLength(), direct.getLength());

		// And the absolute Stage 13A expected values themselves.
		ChiosAlignmentProjection mid = registry.project(midNorthing, midEasting);
		checkClose("registry mid chainage equals Stage 13A value", mid.getChainage(), midChainage);
		checkClose("registry start chainage equals Stage 13A value",
				registry.project(CENTER_N, CENTER_E + RADIUS).getChainage(), 0.0);
		checkClose("registry end chainage equals Stage 13A value",
				registry.project(CENTER_N + RADIUS, CENTER_E).getChainage(), RADIUS * Math.PI / 2.0);
	}

	// --- 6. Invalid circular arc configuration is rejected ----------------------

	private static void testInvalidCircularArcConfigurationRejected() {
		System.out.println("\n=== 6. Invalid circular arc configuration is rejected ===");

		expectInvalid("zero radius config rejected", () ->
				ChiosAlignmentConfig.circularArc("BAD", CENTER_E, CENTER_N, 0.0, 0.0, Math.PI / 2.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));
		expectInvalid("negative radius config rejected", () ->
				ChiosAlignmentConfig.circularArc("BAD", CENTER_E, CENTER_N, -RADIUS, 0.0, Math.PI / 2.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));
		expectInvalid("zero sweep config rejected", () ->
				ChiosAlignmentConfig.circularArc("BAD", CENTER_E, CENTER_N, RADIUS, 0.0, 0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));
		expectInvalid("full-turn sweep config rejected", () ->
				ChiosAlignmentConfig.circularArc("BAD", CENTER_E, CENTER_N, RADIUS, 0.0, 2.0 * Math.PI,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));
		expectInvalid("non-finite centre config rejected", () ->
				ChiosAlignmentConfig.circularArc("BAD", Double.NaN, CENTER_N, RADIUS, 0.0, Math.PI / 2.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));
		expectInvalid("null direction config rejected", () ->
				ChiosAlignmentConfig.circularArc("BAD", CENTER_E, CENTER_N, RADIUS, 0.0, Math.PI / 2.0, null));
		expectInvalid("empty name config rejected", () ->
				ChiosAlignmentConfig.circularArc(" ", CENTER_E, CENTER_N, RADIUS, 0.0, Math.PI / 2.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));

		// An invalid arc serialised by hand must also be rejected by deserialisation.
		String badRadiusText =
				ChiosProjectConfigurationPersistenceService.HEADER_V2 + "\n" +
				"alignments=1\n" +
				"ALIGNMENT\n" +
				"type=CIRCULAR_ARC\n" +
				"name=BAD\n" +
				"centerEasting=1000.0\n" +
				"centerNorthing=2000.0\n" +
				"radius=0.0\n" +
				"startAngle=0.0\n" +
				"sweepAngle=1.5707963267948966\n" +
				"direction=COUNTER_CLOCKWISE\n" +
				"END_ALIGNMENT\n" +
				"END_CHIOS_PROJECT_CONFIG\n";
		expectInvalid("invalid arc text rejected on deserialise", () ->
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(badRadiusText));
	}

	// --- 7. Missing alignment type is rejected ----------------------------------

	private static void testMissingAlignmentTypeRejected() {
		System.out.println("\n=== 7. Missing alignment type is rejected ===");

		String missingType =
				ChiosProjectConfigurationPersistenceService.HEADER_V2 + "\n" +
				"alignments=1\n" +
				"ALIGNMENT\n" +
				"name=ARC_CCW\n" +
				"centerEasting=1000.0\n" +
				"centerNorthing=2000.0\n" +
				"radius=100.0\n" +
				"startAngle=0.0\n" +
				"sweepAngle=1.5707963267948966\n" +
				"direction=COUNTER_CLOCKWISE\n" +
				"END_ALIGNMENT\n" +
				"END_CHIOS_PROJECT_CONFIG\n";
		expectInvalid("V2 block without type rejected", () ->
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(missingType));
		expectInvalid("empty type token rejected", () -> ChiosAlignmentConfig.Kind.fromToken(""));
		expectInvalid("null type token rejected", () -> ChiosAlignmentConfig.Kind.fromToken(null));
	}

	// --- 8. Unknown alignment type is rejected ----------------------------------

	private static void testUnknownAlignmentTypeRejected() {
		System.out.println("\n=== 8. Unknown alignment type is rejected ===");

		String unknownType =
				ChiosProjectConfigurationPersistenceService.HEADER_V2 + "\n" +
				"alignments=1\n" +
				"ALIGNMENT\n" +
				"type=CLOTHOID\n" +
				"name=NOT_SUPPORTED\n" +
				"END_ALIGNMENT\n" +
				"END_CHIOS_PROJECT_CONFIG\n";
		expectInvalid("unknown type rejected on deserialise", () ->
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(unknownType));
		expectInvalid("unknown type token rejected", () -> ChiosAlignmentConfig.Kind.fromToken("CLOTHOID"));

		String unknownDirection =
				ChiosProjectConfigurationPersistenceService.HEADER_V2 + "\n" +
				"alignments=1\n" +
				"ALIGNMENT\n" +
				"type=CIRCULAR_ARC\n" +
				"name=ARC\n" +
				"centerEasting=1000.0\n" +
				"centerNorthing=2000.0\n" +
				"radius=100.0\n" +
				"startAngle=0.0\n" +
				"sweepAngle=1.5707963267948966\n" +
				"direction=SIDEWAYS\n" +
				"END_ALIGNMENT\n" +
				"END_CHIOS_PROJECT_CONFIG\n";
		expectInvalid("unknown arc direction rejected on deserialise", () ->
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(unknownDirection));

		String unknownHeader = "CHIOS_PROJECT_CONFIG_V9\nalignments=1\n";
		expectInvalid("unknown header rejected", () ->
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(unknownHeader));
	}

	// --- 9. No implicit VPW300 fallback -----------------------------------------

	private static void testNoImplicitVpw300Fallback() {
		System.out.println("\n=== 9. No implicit VPW300 fallback is introduced ===");

		expectInvalid("registry rejects null config", () -> ChiosAlignmentRegistry.create(null));
		expectInvalid("registry rejects null config list", () -> ChiosAlignmentRegistry.createAll(null));
		expectInvalid("registry rejects empty config list", () ->
				ChiosAlignmentRegistry.createAll(new ArrayList<ChiosAlignmentConfig>()));
		expectInvalid("empty config text rejected", () ->
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(""));
		expectInvalid("garbage config text rejected", () ->
				ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs("GARBAGE_NOT_A_CONFIG"));

		// A circular arc configuration never silently degrades into VPW300: the
		// registry returns the circular arc geometry, not a straight-line default.
		ChiosAlignment arc = ChiosAlignmentRegistry.create(ccwQuarterArcConfig());
		checkTrue("circular arc config does not fall back to straight line",
				arc instanceof ChiosCircularArcAlignment);
		checkTrue("circular arc config is not a straight-line VPW300 alignment",
				!(arc instanceof ChiosStraightProjectSpec.AlignmentParameters));
	}

	// --- 10. Failed circular arc config produces no raw network mutation --------

	private static void testFailedCircularArcConfigurationProducesNoRawNetworkMutation() throws Exception {
		System.out.println("\n=== 10. Failed circular arc configuration produces no raw network mutation ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		Map<Point, double[]> before = snapshot(fixture.getNetwork());

		String invalidArcText =
				ChiosProjectConfigurationPersistenceService.HEADER_V2 + "\n" +
				"alignments=1\n" +
				"ALIGNMENT\n" +
				"type=CIRCULAR_ARC\n" +
				"name=ARC_BAD\n" +
				"centerEasting=1000.0\n" +
				"centerNorthing=2000.0\n" +
				"radius=-100.0\n" +
				"startAngle=0.0\n" +
				"sweepAngle=1.5707963267948966\n" +
				"direction=COUNTER_CLOCKWISE\n" +
				"END_ALIGNMENT\n" +
				"END_CHIOS_PROJECT_CONFIG\n";

		boolean threw = false;
		try {
			List<ChiosAlignment> alignments = ChiosAlignmentRegistry.createAll(
					ChiosProjectConfigurationPersistenceService.deserialiseAlignmentConfigs(invalidArcText));
			// Unreachable: the invalid arc configuration must fail before any preview.
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), alignments);
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("invalid circular arc configuration throws before any network mutation", threw);
		checkNetworkUnchanged("after failed circular arc configuration", fixture.getNetwork(), before);
	}

	// --- Helpers ----------------------------------------------------------------

	private static ChiosAlignmentConfig ccwQuarterArcConfig() {
		return ChiosAlignmentConfig.circularArc(
				"ARC_CCW", CENTER_E, CENTER_N, RADIUS, 0.0, Math.PI / 2.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);
	}

	private static List<ChiosAlignmentConfig> singletonConfig(ChiosAlignmentConfig config) {
		List<ChiosAlignmentConfig> list = new ArrayList<ChiosAlignmentConfig>();
		list.add(config);
		return list;
	}

	private static void assertProjectionsMatch(
			String label,
			ChiosCircularArcAlignment direct,
			ChiosCircularArcAlignment registry,
			double northing,
			double easting) {
		ChiosAlignmentProjection d = direct.project(northing, easting);
		ChiosAlignmentProjection r = registry.project(northing, easting);
		checkExact(label + " projected Easting matches", r.getProjectedEasting(), d.getProjectedEasting());
		checkExact(label + " projected Northing matches", r.getProjectedNorthing(), d.getProjectedNorthing());
		checkExact(label + " chainage matches", r.getChainage(), d.getChainage());
		checkExact(label + " free coordinate matches", r.getFreeCoordinate(), d.getFreeCoordinate());
		checkExact(label + " signed offset matches", r.getSignedOffset(), d.getSignedOffset());
	}

	private static Map<Point, double[]> snapshot(org.applied_geodesy.adjustment.network.NetworkAdjustment network) {
		Map<Point, double[]> result = new LinkedHashMap<Point, double[]>();
		for (Point point : readPoints(network))
			result.put(point, new double[] { point.getX(), point.getY(), point.getX0(), point.getY0() });
		return result;
	}

	@SuppressWarnings("unchecked")
	private static List<Point> readPoints(org.applied_geodesy.adjustment.network.NetworkAdjustment network) {
		try {
			java.lang.reflect.Field field =
					org.applied_geodesy.adjustment.network.NetworkAdjustment.class.getDeclaredField("allPoints");
			field.setAccessible(true);
			Map<String, Point> allPoints = (Map<String, Point>) field.get(network);
			return new ArrayList<Point>(allPoints.values());
		}
		catch (ReflectiveOperationException e) {
			throw new IllegalStateException("Unable to read points from NetworkAdjustment", e);
		}
	}

	private static void checkNetworkUnchanged(
			String label,
			org.applied_geodesy.adjustment.network.NetworkAdjustment network,
			Map<Point, double[]> before) {
		for (Map.Entry<Point, double[]> entry : before.entrySet()) {
			Point point = entry.getKey();
			double[] values = entry.getValue();
			checkClose(label + " " + point.getName() + " X", point.getX(), values[0]);
			checkClose(label + " " + point.getName() + " Y", point.getY(), values[1]);
			checkClose(label + " " + point.getName() + " X0", point.getX0(), values[2]);
			checkClose(label + " " + point.getName() + " Y0", point.getY0(), values[3]);
		}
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

	// --- Check helpers ----------------------------------------------------------

	private static void expectInvalid(String what, ThrowingRunnable runnable) {
		boolean threw = false;
		try {
			runnable.run();
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue(what, threw);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected == null ? got == null : expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%s expected=%s%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Double.isFinite(got) && Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=% .12f expected=% .12f%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-58s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private interface ThrowingRunnable {
		void run();
	}
}
