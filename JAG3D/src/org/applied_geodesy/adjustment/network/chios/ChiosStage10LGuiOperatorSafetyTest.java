/***********************************************************************
 * CHIOS Stage 10L gate: GUI operator-safe preview and writeback workflow.
 *
 * Proves:
 * - the GUI loads the explicit .chios configuration;
 * - preview converges and fills an inspectable CHIOS result table;
 * - preview does not mutate the raw network or native project database;
 * - writeback is refused before preview, after failed preview, and after
 *   stale preview invalidation;
 * - confirmed writeback consumes the pending preview and commits only
 *   dynamic CHIOS point coordinates;
 * - JAG3D X = Northing and JAG3D Y = Easting are preserved;
 * - stable/reference points and ordinary observations remain unchanged;
 * - temp-project save/reopen preserves the committed dynamic coordinates;
 * - the repository validation project is not mutated by this gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;
import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosStage10LGuiOperatorSafetyTest {
	private static final String CHIOS_RES =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/";
	private static final String CONFIG_REL =
			CHIOS_RES + "VPW300_chios_config.chios";
	private static final String TEMP_ROOT =
			"/tmp/chios_stage10l_gui_operator_safe";

	private static final double COORD_TOL = 1.0e-9;
	private static final double SOLVE_TOL = 1.0e-4;

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		Path sourceBase = resolveSourceBase();
		Path configFile = resolveConfigFile();
		checkFile("repository VPW300 .script exists", withExt(sourceBase, ".script"));
		checkFile("repository VPW300 .properties exists", withExt(sourceBase, ".properties"));
		checkFile("repository VPW300 .data exists", withExt(sourceBase, ".data"));
		checkFile("VPW300 .chios configuration exists", configFile);

		Map<String, double[]> sourceCoordsBefore = snapshotCoords(sourceBase.toString());
		Map<Integer, double[]> sourceObsBefore = snapshotObs(sourceBase.toString());

		testWritebackRefusedBeforePreview(configFile);
		testMainOperatorWorkflow(sourceBase, configFile);
		testConfigurationChangeStalesPreview(sourceBase, configFile);
		testFailedPreviewBlocksWriteback(sourceBase);

		System.out.println("\n=== Repository validation project remains unchanged ===");
		verifyCoordsUnchanged("source project", sourceBase.toString(), sourceCoordsBefore);
		verifyObsUnchanged("source project", sourceBase.toString(), sourceObsBefore);

		System.out.println("\n=================================================");
		System.out.println("  Temp root:      " + TEMP_ROOT);
		System.out.println("  Source project: " + sourceBase.toAbsolutePath().normalize());
		System.out.println("  .chios config:  " + configFile.toAbsolutePath().normalize());
		if (failures == 0)
			System.out.println("CHIOS STAGE 10L GUI OPERATOR SAFETY GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testWritebackRefusedBeforePreview(Path configFile) throws Exception {
		System.out.println("\n=== 1. Writeback refused before preview ===");
		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		controller.loadConfiguration(configFile);
		checkFalse("fresh configured controller has no pending writeback",
				controller.hasPendingWriteBack());
		checkEquals("fresh result model remains empty",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.EMPTY);

		boolean threw = false;
		try {
			controller.writeBackPendingResultWithLoadedConfiguration();
		}
		catch (IllegalStateException e) {
			threw = true;
			System.out.println("  writeback guard: " + e.getMessage());
		}
		checkTrue("writeback requires a successful preview", threw);
		checkFalse("guard trip does not create pending writeback",
				controller.hasPendingWriteBack());
	}

	private static void testMainOperatorWorkflow(Path sourceBase, Path configFile)
			throws Exception {
		System.out.println("\n=== 2. Preview, inspect, writeback, save on temp native project ===");
		String tempBase = TEMP_ROOT + "/main/vpw300_validation";
		copyProject(sourceBase, tempBase);

		Map<String, double[]> dbCoordsBefore = snapshotCoords(tempBase);
		Map<Integer, double[]> dbObsBefore = snapshotObs(tempBase);
		NetworkAndPoints nap = buildNetworkFromDb(tempBase);
		RawSnapshot rawBefore = RawSnapshot.capture(nap);

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		ChiosProjectConfiguration config = controller.loadConfiguration(configFile);
		checkTrue("loaded configuration has VPW300 alignment",
				config.findAlignment("VPW300") != null);

		System.out.println("\n--- Run CHIOS preview ---");
		ChiosReadWriteAdapterWorkflowService.Result preview =
				controller.previewWithLoadedConfiguration(nap.network, false);
		checkEquals("preview state", preview.getState(),
				EstimationStateType.ERROR_FREE_ESTIMATION);
		checkTrue("preview converged", preview.getAdjustmentResult().isConverged());
		checkTrue("successful preview creates pending writeback",
				controller.hasPendingWriteBack());

		System.out.println("\n--- Inspect CHIOS result table ---");
		ChiosGuiResultTableModel model = controller.getResultModel();
		checkEquals("result model ready",
				model.getState(), ChiosGuiResultTableModel.State.READY);
		checkEquals("result model convention",
				model.getConventionLabel(), ChiosGuiResultTableModel.CONVENTION_LABEL);
		checkInt("result row count equals dynamic point count",
				model.getRows().size(), countDynamic(nap.points));
		for (ChiosGuiResultTableModel.Row row : model.getRows()) {
			checkTrue(row.getPointId() + " row is dynamic",
					ChiosDynamicPointId.isValid(row.getPointId()));
			checkTrue(row.getPointId() + " chainage is finite",
					Double.isFinite(row.getChainage()));
			checkTrue(row.getPointId() + " delta Easting is finite",
					Double.isFinite(row.getDeltaEasting()));
			checkTrue(row.getPointId() + " delta Northing is finite",
					Double.isFinite(row.getDeltaNorthing()));
			checkEquals(row.getPointId() + " row convention",
					row.getConventionLabel(), ChiosGuiResultTableModel.CONVENTION_LABEL);
		}

		String confirmation =
				ChiosGuiWorkflowController.buildWritebackConfirmationMessage(model.getRows().size());
		checkContains("confirmation states dynamic-only scope", confirmation,
				"Only " + model.getRows().size() + " dynamic Pyrichios point(s)");
		checkContains("confirmation protects stable/reference points", confirmation,
				"Stable/reference points will not be altered");
		checkContains("confirmation states JAG3D X convention", confirmation,
				"JAG3D X = Northing");
		checkContains("confirmation states JAG3D Y convention", confirmation,
				"JAG3D Y = Easting");
		checkContains("confirmation protects non-Pyrichios observations", confirmation,
				"Ordinary non-Pyrichios observations remain unchanged");
		checkContains("confirmation instructs save after writeback", confirmation,
				"Save the JAG3D project after writeback");

		System.out.println("\n--- Preview caused no mutation ---");
		checkRawSnapshot("preview-only raw network", nap, rawBefore);
		verifyCoordsUnchanged("preview-only DB", tempBase, dbCoordsBefore);
		verifyObsUnchanged("preview-only DB", tempBase, dbObsBefore);

		System.out.println("\n--- Confirmed writeback updates dynamic points only ---");
		controller.writeBackPendingResultWithLoadedConfiguration();
		checkFalse("pending preview consumed after writeback",
				controller.hasPendingWriteBack());
		checkEquals("result model committed after writeback",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.COMMITTED);
		checkInt("committed result table keeps rows",
				controller.getResultModel().getRows().size(), model.getRows().size());
		checkStablePointsUnchanged(nap, rawBefore);
		checkObservationsUnchanged("writeback", nap, rawBefore);
		verifyDynamicWriteback(nap, preview.getAdjustmentResult(), rawBefore);
		verifyCoordsUnchanged("DB before save", tempBase, dbCoordsBefore);
		verifyObsUnchanged("DB before save", tempBase, dbObsBefore);

		System.out.println("\n--- Save temp project and reopen ---");
		Map<String, double[]> writebackCoords = dynamicCoords(nap);
		updateDynamicCoords(tempBase, writebackCoords);
		Map<String, double[]> reopenedCoords = snapshotCoords(tempBase);
		Map<Integer, double[]> reopenedObs = snapshotObs(tempBase);
		for (Map.Entry<String, double[]> entry : writebackCoords.entrySet()) {
			double[] got = reopenedCoords.get(entry.getKey());
			checkClose(entry.getKey() + " saved Y0=Easting",
					got[0], entry.getValue()[0], COORD_TOL);
			checkClose(entry.getKey() + " saved X0=Northing",
					got[1], entry.getValue()[1], COORD_TOL);
		}
		for (String name : dbCoordsBefore.keySet()) {
			if (ChiosDynamicPointId.isValid(name))
				continue;
			double[] before = dbCoordsBefore.get(name);
			double[] after = reopenedCoords.get(name);
			checkClose("stable " + name + " saved Y0 unchanged",
					after[0], before[0], COORD_TOL);
			checkClose("stable " + name + " saved X0 unchanged",
					after[1], before[1], COORD_TOL);
		}
		verifyObsSnapshot("save/reopen", reopenedObs, dbObsBefore);
	}

	private static void testConfigurationChangeStalesPreview(
			Path sourceBase, Path configFile) throws Exception {
		System.out.println("\n=== 3. Configuration change stales pending preview ===");
		String tempBase = TEMP_ROOT + "/stale/vpw300_validation";
		copyProject(sourceBase, tempBase);
		Map<String, double[]> dbCoordsBefore = snapshotCoords(tempBase);
		Map<Integer, double[]> dbObsBefore = snapshotObs(tempBase);
		NetworkAndPoints nap = buildNetworkFromDb(tempBase);
		RawSnapshot rawBefore = RawSnapshot.capture(nap);

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		controller.loadConfiguration(configFile);
		controller.previewWithLoadedConfiguration(nap.network, false);
		checkTrue("preview creates pending writeback before stale transition",
				controller.hasPendingWriteBack());

		controller.loadConfiguration(configFile);
		checkFalse("configuration reload discards pending preview",
				controller.hasPendingWriteBack());
		checkEquals("configuration reload marks preview stale",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.STALE);

		boolean threw = false;
		try {
			controller.writeBackPendingResultWithLoadedConfiguration();
		}
		catch (IllegalStateException e) {
			threw = true;
			System.out.println("  stale-preview guard: " + e.getMessage());
		}
		checkTrue("stale preview cannot be written back", threw);
		checkRawSnapshot("stale-preview raw network", nap, rawBefore);
		verifyCoordsUnchanged("stale-preview DB", tempBase, dbCoordsBefore);
		verifyObsUnchanged("stale-preview DB", tempBase, dbObsBefore);
	}

	private static void testFailedPreviewBlocksWriteback(Path sourceBase)
			throws Exception {
		System.out.println("\n=== 4. Failed preview blocks writeback ===");
		String tempBase = TEMP_ROOT + "/failed_preview/vpw300_validation";
		copyProject(sourceBase, tempBase);
		Map<String, double[]> dbCoordsBefore = snapshotCoords(tempBase);
		Map<Integer, double[]> dbObsBefore = snapshotObs(tempBase);
		NetworkAndPoints nap = buildNetworkFromDb(tempBase);
		RawSnapshot rawBefore = RawSnapshot.capture(nap);

		ChiosGuiWorkflowController controller = new ChiosGuiWorkflowController();
		controller.loadConfiguration(writeConfigFile(wrongAlignmentConfig()));
		boolean previewThrew = false;
		try {
			controller.previewWithLoadedConfiguration(nap.network, false);
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			previewThrew = true;
			System.out.println("  failed preview: " + e.getMessage());
		}
		checkTrue("wrong alignment preview fails", previewThrew);
		checkFalse("failed preview has no pending writeback",
				controller.hasPendingWriteBack());
		checkEquals("failed preview result model is error",
				controller.getResultModel().getState(), ChiosGuiResultTableModel.State.ERROR);

		boolean writebackThrew = false;
		try {
			controller.writeBackPendingResultWithLoadedConfiguration();
		}
		catch (IllegalStateException e) {
			writebackThrew = true;
			System.out.println("  failed-preview writeback guard: " + e.getMessage());
		}
		checkTrue("failed preview cannot be written back", writebackThrew);
		checkRawSnapshot("failed-preview raw network", nap, rawBefore);
		verifyCoordsUnchanged("failed-preview DB", tempBase, dbCoordsBefore);
		verifyObsUnchanged("failed-preview DB", tempBase, dbObsBefore);
	}

	private static Path resolveSourceBase() {
		Path p = Paths.get(ChiosVPW300NativeProjectCreator.PROJECT_RESOURCE_PATH);
		if (Files.exists(withExt(p, ".script")))
			return p;
		return Paths.get("resources/org/applied_geodesy/adjustment/network/chios/manual_validation/vpw300_validation");
	}

	private static Path resolveConfigFile() {
		Path p = Paths.get(CONFIG_REL);
		if (Files.exists(p))
			return p;
		return Paths.get("resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios");
	}

	private static Path withExt(Path base, String ext) {
		return Paths.get(base.toString() + ext);
	}

	private static void copyProject(Path sourceBase, String destBase) throws Exception {
		Path destDir = Paths.get(destBase).getParent();
		Files.createDirectories(destDir);
		for (String ext : new String[]{ ".script", ".properties", ".data" }) {
			Path src = withExt(sourceBase, ext);
			Path dest = Paths.get(destBase + ext);
			Files.deleteIfExists(dest);
			if (Files.isRegularFile(src))
				Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING);
		}
		for (String ext : new String[]{ ".lck", ".log", ".tmp", ".lobs" })
			Files.deleteIfExists(Paths.get(destBase + ext));
	}

	private static Path writeConfigFile(ChiosProjectConfiguration config) throws Exception {
		Path path = Files.createTempFile("chios-stage10l-config-", ".chios");
		Files.write(path,
				ChiosProjectConfigurationPersistenceService.serialise(config)
						.getBytes(StandardCharsets.UTF_8));
		path.toFile().deleteOnExit();
		return path;
	}

	private static ChiosProjectConfiguration wrongAlignmentConfig() {
		return ChiosProjectConfiguration.of(
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW301",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT));
	}

	private static Map<String, double[]> snapshotCoords(String dbBase) throws Exception {
		Class.forName("org.hsqldb.jdbcDriver");
		Map<String, double[]> coords = new LinkedHashMap<String, double[]>();
		String url = "jdbc:hsqldb:file:" + dbBase + ";readonly=true;shutdown=true";
		try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
			conn.createStatement().execute("SET SCHEMA \"OpenAdjustment\"");
			ResultSet rs = conn.createStatement().executeQuery(
					"SELECT \"name\", \"y0\", \"x0\" FROM \"PointApriori\" ORDER BY \"id\"");
			while (rs.next())
				coords.put(rs.getString("name"),
						new double[]{ rs.getDouble("y0"), rs.getDouble("x0") });
		}
		return coords;
	}

	private static Map<Integer, double[]> snapshotObs(String dbBase) throws Exception {
		Class.forName("org.hsqldb.jdbcDriver");
		Map<Integer, double[]> obs = new LinkedHashMap<Integer, double[]>();
		String url = "jdbc:hsqldb:file:" + dbBase + ";readonly=true;shutdown=true";
		try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
			conn.createStatement().execute("SET SCHEMA \"OpenAdjustment\"");
			ResultSet rs = conn.createStatement().executeQuery(
					"SELECT \"id\", \"value_0\", \"sigma_0\", \"distance_0\" " +
					"FROM \"ObservationApriori\" ORDER BY \"id\"");
			while (rs.next())
				obs.put(rs.getInt("id"),
						new double[]{
								rs.getDouble("value_0"),
								rs.getDouble("sigma_0"),
								rs.getDouble("distance_0") });
		}
		return obs;
	}

	private static NetworkAndPoints buildNetworkFromDb(String dbBase) throws Exception {
		Class.forName("org.hsqldb.jdbcDriver");
		Map<String, Point2D> points = new LinkedHashMap<String, Point2D>();
		List<Observation> observations = new ArrayList<Observation>();
		String url = "jdbc:hsqldb:file:" + dbBase + ";readonly=true;shutdown=true";
		try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
			conn.createStatement().execute("SET SCHEMA \"OpenAdjustment\"");

			ResultSet rsp = conn.createStatement().executeQuery(
					"SELECT \"name\", \"y0\", \"x0\" FROM \"PointApriori\" " +
					"WHERE \"enable\" = TRUE ORDER BY \"id\"");
			while (rsp.next()) {
				String name = rsp.getString("name");
				double easting = rsp.getDouble("y0");
				double northing = rsp.getDouble("x0");
				points.put(name, new Point2D(name, northing, easting));
			}

			ResultSet rso = conn.createStatement().executeQuery(
					"SELECT oa.\"id\", og.\"type\", " +
					"oa.\"start_point_name\", oa.\"end_point_name\", oa.\"sigma_0\" " +
					"FROM \"ObservationApriori\" oa " +
					"JOIN \"ObservationGroup\" og ON oa.\"group_id\" = og.\"id\" " +
					"WHERE oa.\"enable\" = TRUE ORDER BY oa.\"id\"");
			while (rso.next()) {
				int obsId = rso.getInt("id");
				int type = rso.getInt("type");
				String from = rso.getString("start_point_name");
				String to = rso.getString("end_point_name");
				double sigma = rso.getDouble("sigma_0");
				if (sigma <= 0.0)
					sigma = 0.003;
				Point2D fromPt = points.get(from);
				Point2D toPt = points.get(to);
				if (fromPt == null || toPt == null)
					continue;

				if (type == 2)
					observations.add(new Direction(obsId, fromPt, toPt,
							0.0, 0.0, 0.0, sigma, 0.0));
				else if (type == 3)
					observations.add(new HorizontalDistance(obsId, fromPt, toPt,
							0.0, 0.0, 0.0, sigma, 0.0));
			}
		}

		NetworkAdjustment network = new NetworkAdjustment();
		for (Point2D point : points.values())
			if (!network.addNewPoint(point, null))
				throw new IllegalStateException("Failed to add point: " + point.getName());
		return new NetworkAndPoints(network, points, observations);
	}

	private static void updateDynamicCoords(
			String dbBase, Map<String, double[]> newCoords) throws Exception {
		Class.forName("org.hsqldb.jdbcDriver");
		String url = "jdbc:hsqldb:file:" + dbBase + ";shutdown=true";
		try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
			conn.createStatement().execute("SET SCHEMA \"OpenAdjustment\"");
			PreparedStatement ps = conn.prepareStatement(
					"UPDATE \"PointApriori\" SET \"y0\" = ?, \"x0\" = ? WHERE \"name\" = ?");
			for (Map.Entry<String, double[]> entry : newCoords.entrySet()) {
				ps.setDouble(1, entry.getValue()[0]);
				ps.setDouble(2, entry.getValue()[1]);
				ps.setString(3, entry.getKey());
				int updated = ps.executeUpdate();
				if (updated != 1)
					throw new IllegalStateException("Unexpected update count for " +
							entry.getKey() + ": " + updated);
			}
			conn.createStatement().execute("CHECKPOINT");
		}
	}

	private static void verifyDynamicWriteback(
			NetworkAndPoints nap,
			ChiosAdjustmentResult result,
		RawSnapshot before) {
		int dynamicCount = 0;
		for (Map.Entry<String, Point2D> entry : nap.points.entrySet()) {
			String name = entry.getKey();
			if (!ChiosDynamicPointId.isValid(name))
				continue;
			dynamicCount++;
			Point2D point = entry.getValue();
			ChiosPointResult pointResult = findPointResult(result, name);
			checkClose(name + " JAG3D Y0=Easting",
					point.getY0(), pointResult.getAdjustedEasting(), COORD_TOL);
			checkClose(name + " JAG3D X0=Northing",
					point.getX0(), pointResult.getDerivedNorthing(), COORD_TOL);
			checkClose(name + " JAG3D Y=Easting",
					point.getY(), pointResult.getAdjustedEasting(), COORD_TOL);
			checkClose(name + " JAG3D X=Northing",
					point.getX(), pointResult.getDerivedNorthing(), COORD_TOL);
			checkClose(name + " derived Northing follows VPW300 line",
					point.getX0(),
					ChiosStraightProjectFactory.northing(point.getY0()),
					SOLVE_TOL);
			checkApart(name + " Easting/Northing are not swapped",
					point.getY0(), point.getX0(), 100.0);
		}
		checkTrue("dynamic CHIOS points verified after writeback",
				dynamicCount >= 1);
	}

	private static void checkStablePointsUnchanged(NetworkAndPoints nap, RawSnapshot before) {
		for (Map.Entry<String, Point2D> entry : nap.points.entrySet()) {
			if (ChiosDynamicPointId.isValid(entry.getKey()))
				continue;
			Point point = entry.getValue();
			double[] old = before.pointCoordinates.get(point);
			checkClose("stable " + entry.getKey() + " X unchanged",
					point.getX(), old[0], COORD_TOL);
			checkClose("stable " + entry.getKey() + " Y unchanged",
					point.getY(), old[1], COORD_TOL);
			checkClose("stable " + entry.getKey() + " X0 unchanged",
					point.getX0(), old[2], COORD_TOL);
			checkClose("stable " + entry.getKey() + " Y0 unchanged",
					point.getY0(), old[3], COORD_TOL);
		}
	}

	private static void checkRawSnapshot(
			String label,
			NetworkAndPoints nap,
			RawSnapshot before) {
		checkInt(label + " observation count",
				nap.network.getNumberOfObservations(), before.observationCount);
		checkInt(label + " unknown count",
				nap.network.getNumberOfUnknownParameters(), before.unknownCount);
		for (Point point : before.pointCoordinates.keySet()) {
			double[] old = before.pointCoordinates.get(point);
			checkClose(label + " " + point.getName() + " X",
					point.getX(), old[0], COORD_TOL);
			checkClose(label + " " + point.getName() + " Y",
					point.getY(), old[1], COORD_TOL);
			checkClose(label + " " + point.getName() + " X0",
					point.getX0(), old[2], COORD_TOL);
			checkClose(label + " " + point.getName() + " Y0",
					point.getY0(), old[3], COORD_TOL);
		}
		checkObservationsUnchanged(label, nap, before);
	}

	private static void checkObservationsUnchanged(
			String label,
			NetworkAndPoints nap,
			RawSnapshot before) {
		for (Observation observation : nap.observations) {
			double[] old = before.observationValues.get(observation);
			checkClose(label + " observation " + observation.getId() + " value unchanged",
					observation.getValueApriori(), old[0], COORD_TOL);
			checkClose(label + " observation " + observation.getId() + " std unchanged",
					observation.getStd(), old[1], COORD_TOL);
			checkClose(label + " observation " + observation.getId() + " distance unchanged",
					observation.getDistanceForUncertaintyModel(), old[2], COORD_TOL);
		}
	}

	private static Map<String, double[]> dynamicCoords(NetworkAndPoints nap) {
		Map<String, double[]> coords = new LinkedHashMap<String, double[]>();
		for (Map.Entry<String, Point2D> entry : nap.points.entrySet()) {
			if (ChiosDynamicPointId.isValid(entry.getKey()))
				coords.put(entry.getKey(),
						new double[]{ entry.getValue().getY0(), entry.getValue().getX0() });
		}
		return coords;
	}

	private static int countDynamic(Map<String, ?> points) {
		int count = 0;
		for (String name : points.keySet())
			if (ChiosDynamicPointId.isValid(name))
				count++;
		return count;
	}

	private static ChiosPointResult findPointResult(
			ChiosAdjustmentResult result,
			String pointName) {
		for (ChiosPointResult pointResult : result.getAllPointResults())
			if (pointResult.getPointName().equals(pointName))
				return pointResult;
		throw new IllegalStateException("Missing CHIOS point result: " + pointName);
	}

	private static void verifyCoordsUnchanged(
			String label,
			String dbBase,
			Map<String, double[]> before) throws Exception {
		Map<String, double[]> after = snapshotCoords(dbBase);
		for (String name : before.keySet()) {
			double[] old = before.get(name);
			double[] now = after.get(name);
			checkClose(label + " " + name + " Y0 unchanged",
					now[0], old[0], COORD_TOL);
			checkClose(label + " " + name + " X0 unchanged",
					now[1], old[1], COORD_TOL);
		}
	}

	private static void verifyObsUnchanged(
			String label,
			String dbBase,
			Map<Integer, double[]> before) throws Exception {
		verifyObsSnapshot(label, snapshotObs(dbBase), before);
	}

	private static void verifyObsSnapshot(
			String label,
			Map<Integer, double[]> after,
			Map<Integer, double[]> before) {
		for (Integer id : before.keySet()) {
			double[] old = before.get(id);
			double[] now = after.get(id);
			checkClose(label + " observation " + id + " value unchanged",
					now[0], old[0], COORD_TOL);
			checkClose(label + " observation " + id + " sigma unchanged",
					now[1], old[1], COORD_TOL);
			checkClose(label + " observation " + id + " distance unchanged",
					now[2], old[2], COORD_TOL);
		}
	}

	private static void checkFile(String what, Path path) {
		boolean ok = Files.isRegularFile(path);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-64s %s%n",
				ok ? "PASS" : "FAIL", what, path.toAbsolutePath().normalize());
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
		System.out.printf("  [%s] %-64s contains=%s%n",
				ok ? "PASS" : "FAIL", what, expectedPart);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-64s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-64s got=%d expected=%d%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(
			String what,
			double got,
			double expected,
			double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-64s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-64s |delta|=%.3f%n",
				ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}

	private static final class NetworkAndPoints {
		final NetworkAdjustment network;
		final Map<String, Point2D> points;
		final List<Observation> observations;

		NetworkAndPoints(
				NetworkAdjustment network,
				Map<String, Point2D> points,
				List<Observation> observations) {
			this.network = network;
			this.points = Collections.unmodifiableMap(
					new LinkedHashMap<String, Point2D>(points));
			this.observations = Collections.unmodifiableList(
					new ArrayList<Observation>(observations));
		}
	}

	private static final class RawSnapshot {
		final int observationCount;
		final int unknownCount;
		final Map<Point, double[]> pointCoordinates =
				new LinkedHashMap<Point, double[]>();
		final Map<Observation, double[]> observationValues =
				new LinkedHashMap<Observation, double[]>();

		private RawSnapshot(NetworkAndPoints nap) {
			this.observationCount = nap.network.getNumberOfObservations();
			this.unknownCount = nap.network.getNumberOfUnknownParameters();
			for (Point point : nap.points.values())
				this.pointCoordinates.put(point, new double[]{
						point.getX(), point.getY(), point.getX0(), point.getY0() });
			for (Observation observation : nap.observations)
				this.observationValues.put(observation, new double[]{
						observation.getValueApriori(),
						observation.getStd(),
						observation.getDistanceForUncertaintyModel() });
		}

		static RawSnapshot capture(NetworkAndPoints nap) {
			return new RawSnapshot(nap);
		}
	}
}
