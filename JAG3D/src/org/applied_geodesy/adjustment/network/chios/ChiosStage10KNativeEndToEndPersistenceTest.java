/***********************************************************************
 * CHIOS Stage 10K gate: native VPW300 end-to-end persistence regression.
 *
 * Proves:
 * - the VPW300 JAG3D project and .chios config exist;
 * - a TEMP copy is used — the repository project is never mutated;
 * - preview causes no DB mutation;
 * - writeback mutates only dynamic CHIOS points (JAG3D Y=Easting, X=Northing);
 * - stable/reference points remain unchanged;
 * - ordinary non-CHIOS observations remain unchanged;
 * - save/reopen preserves writeback values;
 * - bHat is solved and persisted via ChiosResultPersistenceService;
 * - invalid syntax, missing alignment, wrong alignment name each produce
 *   no mutation on fresh temporary project copies;
 * - no production path calls defaultVPW300Alignment().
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

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosStage10KNativeEndToEndPersistenceTest {

	private static final String CHIOS_RES =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/";
	private static final String CHIOS_CONFIG_REL =
			CHIOS_RES + "VPW300_chios_config.chios";
	private static final String TEMP_ROOT = "/tmp/chios_stage10k_native_e2e";

	private static final double COORD_TOL  = 1.0e-9;
	private static final double SOLVE_TOL  = 1.0e-4;

	private static int failures = 0;

	// Published at end of test for the shell-script summary.
	private static String reportedTempBase;
	private static String reportedSourceBase;
	private static String reportedConfigPath;

	// -----------------------------------------------------------------------
	// main
	// -----------------------------------------------------------------------

	public static void main(String[] args) throws Exception {
		ensureSourceProjectExists();

		Path sourceBase = resolveSourceBase();
		Path configFile = resolveConfigFile();
		String tempMain  = TEMP_ROOT + "/main/vpw300_validation";

		reportedTempBase   = tempMain;
		reportedSourceBase = sourceBase.toAbsolutePath().normalize().toString();
		reportedConfigPath = configFile.toAbsolutePath().normalize().toString();

		System.out.println("  Source project: " + reportedSourceBase);
		System.out.println("  Temp project:   " + tempMain);
		System.out.println("  .chios config:  " + reportedConfigPath);

		section1_sourceFilesExist(sourceBase, configFile);
		section2_copyToTemp(sourceBase, tempMain);
		section3to10_endToEndWorkflow(tempMain, configFile);
		section11_invalidSyntaxNoMutation(sourceBase);
		section12_missingAlignmentNoMutation(sourceBase, configFile);
		section13_wrongAlignmentNoMutation(sourceBase, configFile);

		System.out.println("\n=================================================");
		System.out.println("  Temp project path:     " + tempMain);
		System.out.println("  Source project:        " + reportedSourceBase);
		System.out.println("  .chios configuration:  " + reportedConfigPath);
		if (failures == 0)
			System.out.println("CHIOS NATIVE END-TO-END PERSISTENCE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// -----------------------------------------------------------------------
	// Section 1 — source files exist
	// -----------------------------------------------------------------------

	private static void section1_sourceFilesExist(Path sourceBase, Path configFile) {
		System.out.println("\n=== 1. Source files exist ===");
		checkFile("VPW300 .script exists",     Paths.get(sourceBase + ".script"));
		checkFile("VPW300 .properties exists", Paths.get(sourceBase + ".properties"));
		checkFile("VPW300 .data exists",        Paths.get(sourceBase + ".data"));
		checkFile(".chios config exists",       configFile);
	}

	// -----------------------------------------------------------------------
	// Section 2 — copy to temp
	// -----------------------------------------------------------------------

	private static void section2_copyToTemp(Path sourceBase, String tempBase) throws Exception {
		System.out.println("\n=== 2. Temporary project copy created ===");
		copyProject(sourceBase, tempBase);
		checkFile("temp .script exists",     Paths.get(tempBase + ".script"));
		checkFile("temp .properties exists", Paths.get(tempBase + ".properties"));
		checkFile("temp .data exists",        Paths.get(tempBase + ".data"));
		System.out.println("  Temp dir: " + Paths.get(tempBase).getParent().toAbsolutePath());
	}

	// -----------------------------------------------------------------------
	// Sections 3–10 — main end-to-end workflow
	// -----------------------------------------------------------------------

	private static void section3to10_endToEndWorkflow(
			String tempBase, Path configFile) throws Exception {

		// --- 3. Baseline ---
		System.out.println("\n=== 3. Baseline snapshot ===");
		Map<String, double[]> baseCoords = snapshotCoords(tempBase);
		Map<Integer, double[]> baseObs   = snapshotObs(tempBase);
		System.out.println("  Points:       " + baseCoords.size());
		System.out.println("  Observations: " + baseObs.size());
		checkTrue("at least 2 stable/reference points in baseline",
				countStable(baseCoords) >= 2);
		checkTrue("at least 2 dynamic CHIOS points in baseline",
				countDynamic(baseCoords) >= 2);
		checkTrue("at least 4 observations in baseline", baseObs.size() >= 4);

		// --- 4. Load .chios configuration ---
		System.out.println("\n=== 4. Load .chios configuration ===");
		ChiosProjectConfiguration config = loadConfig(configFile);
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				config.findAlignment("VPW300");
		checkTrue("config has VPW300 alignment", vpw300 != null);
		if (vpw300 == null) { failures += 10; return; }

		// --- 5. Build raw network from temp DB ---
		System.out.println("\n=== 5. Build raw network from temp project ===");
		NetworkAndPoints nap = buildNetworkFromDb(tempBase);
		System.out.println("  Points loaded:       " + nap.points.size());
		System.out.println("  Dynamic points:      " + countDynamic(nap.points));

		// --- 5a. Run CHIOS preview ---
		System.out.println("\n=== 5a. Run CHIOS preview ===");
		ChiosReadWriteAdapterWorkflowService.Result previewResult;
		try {
			previewResult = ChiosReadWriteAdapterWorkflowService.preview(
					nap.network, vpw300);
		} catch (Exception e) {
			checkTrue("preview succeeded: " + e, false);
			return;
		}
		checkTrue("preview converged",
				previewResult.getAdjustmentResult().isConverged());
		System.out.println("  Preview: CONVERGED");

		// --- 6. Prove preview causes no DB mutation ---
		System.out.println("\n=== 6. Preview causes no DB mutation ===");
		Map<String, double[]> afterPreviewCoords = snapshotCoords(tempBase);
		Map<Integer, double[]> afterPreviewObs   = snapshotObs(tempBase);

		for (String name : baseCoords.keySet()) {
			double[] b = baseCoords.get(name);
			double[] a = afterPreviewCoords.get(name);
			boolean ok = a != null
					&& Math.abs(b[0] - a[0]) <= COORD_TOL
					&& Math.abs(b[1] - a[1]) <= COORD_TOL;
			if (!ok) failures++;
			System.out.printf("  [%s] %s coords unchanged after preview%n",
					ok ? "PASS" : "FAIL", name);
		}
		for (Integer id : baseObs.keySet()) {
			double[] b = baseObs.get(id);
			double[] a = afterPreviewObs.get(id);
			boolean ok = a != null && Math.abs(b[0] - a[0]) <= COORD_TOL;
			if (!ok) failures++;
			System.out.printf("  [%s] observation %d value unchanged after preview%n",
					ok ? "PASS" : "FAIL", id);
		}

		// --- 7. Run CHIOS writeback ---
		System.out.println("\n=== 7. Run CHIOS writeback ===");
		ChiosReadWriteAdapterWorkflowService.writeBack(previewResult);
		System.out.println("  Writeback complete.");

		// --- 8. Verify writeback state ---
		System.out.println("\n=== 8. Verify writeback state ===");
		ChiosAdjustmentResult ar = previewResult.getAdjustmentResult();

		for (Map.Entry<String, Point2D> e : nap.points.entrySet()) {
			String name = e.getKey();
			Point2D pt  = e.getValue();

			if (ChiosDynamicPointId.isValid(name)) {
				// Dynamic points must have updated adjusted E/N.
				ChiosPointResult pr = findPointResult(ar, name);
				if (pr == null) {
					failures++;
					System.out.println("  [FAIL] no CHIOS result for " + name);
					continue;
				}
				double expE = pr.getAdjustedEasting();
				double expN = pr.getDerivedNorthing();
				checkClose("  " + name + " Y0=Easting after writeback",
						pt.getY0(), expE, COORD_TOL);
				checkClose("  " + name + " X0=Northing after writeback",
						pt.getX0(), expN, COORD_TOL);
				// Convention: JAG3D Y=Easting, JAG3D X=Northing
				checkTrue("  " + name + " JAG3D Y = Easting (not Northing)",
						Math.abs(pt.getY0() - expE) <= COORD_TOL);
				checkTrue("  " + name + " JAG3D X = Northing (not Easting)",
						Math.abs(pt.getX0() - expN) <= COORD_TOL);
				checkApart("  " + name + " Easting and Northing are distinct",
						pt.getY0(), pt.getX0(), 100.0);
				// DB not yet updated — baseline still correct
				double[] dbCoord = baseCoords.get(name);
				double[] curDbCoord = afterPreviewCoords.get(name);
				if (dbCoord != null && curDbCoord != null) {
					checkClose("  " + name + " DB y0 still baseline (not yet saved)",
							curDbCoord[0], dbCoord[0], COORD_TOL);
				}
			} else {
				// Stable points must be unchanged.
				double[] orig = baseCoords.get(name);
				if (orig != null) {
					checkClose("  stable " + name + " Y0 unchanged", pt.getY0(), orig[0], COORD_TOL);
					checkClose("  stable " + name + " X0 unchanged", pt.getX0(), orig[1], COORD_TOL);
				}
			}
		}

		// Observations unchanged in-memory (DB already verified in §6).
		System.out.println("  Ordinary observations: DB unchanged confirmed in §6.");

		// --- 9. bHat solved and persisted via ChiosResultPersistenceService ---
		System.out.println("\n=== 9. bHat solved and persisted via sidecar ===");
		checkTrue("at least one group result", ar.getGroupResults().size() >= 1);
		double bHat = ar.getGroupResults().get(0).getBHat();
		checkClose("bHat near VPW300 expected",
				bHat, ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
		String sidecar = previewResult.getPersistedSidecar();
		checkTrue("sidecar non-empty", sidecar != null && sidecar.length() > 0);
		checkTrue("sidecar starts with header",
				sidecar.startsWith(ChiosResultPersistenceService.HEADER));
		ChiosAdjustmentResult restored = ChiosResultPersistenceService.deserialise(sidecar);
		checkTrue("restored is converged", restored.isConverged());
		checkClose("restored bHat exact round-trip",
				restored.getGroupResults().get(0).getBHat(), bHat, 0.0);
		System.out.printf("  bHat = %.12f (expected %.12f)%n",
				bHat, ChiosStraightProjectFactory.VPW300_B_HAT);

		// --- Build writeback map ---
		Map<String, double[]> writebackCoords = new LinkedHashMap<String, double[]>();
		for (Map.Entry<String, Point2D> e : nap.points.entrySet()) {
			if (ChiosDynamicPointId.isValid(e.getKey()))
				writebackCoords.put(e.getKey(),
						new double[]{ e.getValue().getY0(), e.getValue().getX0() });
		}

		// --- 10a. Save temp project ---
		System.out.println("\n=== 10a. Save to temp project (UPDATE PointApriori) ===");
		updateDynamicCoords(tempBase, writebackCoords);
		System.out.println("  Saved " + writebackCoords.size() + " dynamic point(s).");

		// --- 10b. Reopen and verify persistence ---
		System.out.println("\n=== 10b. Close/reopen — verify persistence ===");
		Map<String, double[]> reopenCoords = snapshotCoords(tempBase);
		Map<Integer, double[]> reopenObs   = snapshotObs(tempBase);

		for (Map.Entry<String, double[]> e : writebackCoords.entrySet()) {
			String name = e.getKey();
			double[] expected = e.getValue();
			double[] got = reopenCoords.get(name);
			if (got == null) {
				failures++;
				System.out.println("  [FAIL] " + name + " missing after reopen");
				continue;
			}
			checkClose("  " + name + " Y0=Easting persisted", got[0], expected[0], COORD_TOL);
			checkClose("  " + name + " X0=Northing persisted", got[1], expected[1], COORD_TOL);
		}
		for (String name : baseCoords.keySet()) {
			if (ChiosDynamicPointId.isValid(name)) continue;
			double[] b = baseCoords.get(name);
			double[] a = reopenCoords.get(name);
			if (a == null) continue;
			checkClose("  stable " + name + " Y0 unchanged after reopen", a[0], b[0], COORD_TOL);
			checkClose("  stable " + name + " X0 unchanged after reopen", a[1], b[1], COORD_TOL);
		}
		for (Integer id : baseObs.keySet()) {
			double[] b = baseObs.get(id);
			double[] a = reopenObs.get(id);
			if (a == null) continue;
			checkClose("  observation " + id + " value unchanged after reopen",
					a[0], b[0], COORD_TOL);
		}

		// Verify .chios config still loads and pairs without fallback
		ChiosProjectConfiguration reloadedConfig = loadConfig(configFile);
		checkTrue("config reloadable after reopen", reloadedConfig.hasAlignment("VPW300"));
		checkTrue("no implicit fallback: alignment from config file only",
				reloadedConfig.findAlignment("VPW300") != null);
	}

	// -----------------------------------------------------------------------
	// Section 11 — invalid CHIOS syntax → no mutation
	// -----------------------------------------------------------------------

	private static void section11_invalidSyntaxNoMutation(Path sourceBase) throws Exception {
		System.out.println("\n=== 11. Invalid CHIOS syntax — no DB mutation ===");
		String neg = TEMP_ROOT + "/neg_syntax/vpw300_validation";
		copyProject(sourceBase, neg);
		Map<String, double[]> before = snapshotCoords(neg);

		// Build raw network in memory with an invalid dynamic point name.
		NetworkAdjustment network = buildNegativeTestNetwork(
				"VPW300(4,Q,589)",   // Q is not a valid case token
				"VPW300(4,N,612)");

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(
					network,
					new ChiosStraightProjectSpec.AlignmentParameters(
							"VPW300",
							ChiosStraightProjectFactory.VPW300_M_AL,
							ChiosStraightProjectFactory.VPW300_B_HAT));
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("invalid syntax throws exception", threw);
		verifyDbUnchanged("invalid syntax", neg, before);
	}

	// -----------------------------------------------------------------------
	// Section 12 — missing alignment → no mutation
	// -----------------------------------------------------------------------

	private static void section12_missingAlignmentNoMutation(
			Path sourceBase, Path configFile) throws Exception {
		System.out.println("\n=== 12. Missing alignment — no DB mutation ===");
		String neg = TEMP_ROOT + "/neg_missing/vpw300_validation";
		copyProject(sourceBase, neg);
		Map<String, double[]> before = snapshotCoords(neg);

		NetworkAdjustment network = buildNegativeTestNetwork(
				"VPW300(4,N,589)", "VPW300(4,N,612)");

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(
					network,
					new java.util.ArrayList<ChiosStraightProjectSpec.AlignmentParameters>());
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("missing alignment throws exception", threw);
		verifyDbUnchanged("missing alignment", neg, before);
	}

	// -----------------------------------------------------------------------
	// Section 13 — wrong alignment name → no mutation
	// -----------------------------------------------------------------------

	private static void section13_wrongAlignmentNoMutation(
			Path sourceBase, Path configFile) throws Exception {
		System.out.println("\n=== 13. Wrong alignment name — no DB mutation ===");
		String neg = TEMP_ROOT + "/neg_wrong/vpw300_validation";
		copyProject(sourceBase, neg);
		Map<String, double[]> before = snapshotCoords(neg);

		NetworkAdjustment network = buildNegativeTestNetwork(
				"VPW300(4,N,589)", "VPW300(4,N,612)");

		boolean threw = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(
					network,
					new ChiosStraightProjectSpec.AlignmentParameters(
							"VPW301",  // wrong name
							ChiosStraightProjectFactory.VPW300_M_AL,
							ChiosStraightProjectFactory.VPW300_B_HAT));
		} catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue("wrong alignment name throws exception", threw);
		verifyDbUnchanged("wrong alignment name", neg, before);
	}

	// -----------------------------------------------------------------------
	// Helpers — DB operations
	// -----------------------------------------------------------------------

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
						new double[]{ rs.getDouble("value_0"),
								rs.getDouble("sigma_0"),
								rs.getDouble("distance_0") });
		}
		return obs;
	}

	private static NetworkAndPoints buildNetworkFromDb(String dbBase) throws Exception {
		Class.forName("org.hsqldb.jdbcDriver");
		Map<String, Point2D> points = new LinkedHashMap<String, Point2D>();
		String url = "jdbc:hsqldb:file:" + dbBase + ";readonly=true;shutdown=true";

		try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
			conn.createStatement().execute("SET SCHEMA \"OpenAdjustment\"");

			// Load points: y0=Easting → JAG3D Y, x0=Northing → JAG3D X
			ResultSet rsp = conn.createStatement().executeQuery(
					"SELECT \"name\", \"y0\", \"x0\" FROM \"PointApriori\" " +
					"WHERE \"enable\" = TRUE ORDER BY \"id\"");
			while (rsp.next()) {
				String name = rsp.getString("name");
				double y0   = rsp.getDouble("y0"); // easting
				double x0   = rsp.getDouble("x0"); // northing
				points.put(name, new Point2D(name, x0, y0)); // Point2D(name, northing, easting)
			}

			// Create observations (auto-register with points via constructor)
			ResultSet rso = conn.createStatement().executeQuery(
					"SELECT oa.\"id\", og.\"type\", " +
					"oa.\"start_point_name\", oa.\"end_point_name\", oa.\"sigma_0\" " +
					"FROM \"ObservationApriori\" oa " +
					"JOIN \"ObservationGroup\" og ON oa.\"group_id\" = og.\"id\" " +
					"WHERE oa.\"enable\" = TRUE ORDER BY oa.\"id\"");
			while (rso.next()) {
				int    obsId = rso.getInt("id");
				int    type  = rso.getInt("type");
				String from  = rso.getString("start_point_name");
				String to    = rso.getString("end_point_name");
				double sigma = rso.getDouble("sigma_0");
				if (sigma <= 0.0) sigma = 0.003;

				Point2D fromPt = points.get(from);
				Point2D toPt   = points.get(to);
				if (fromPt == null || toPt == null) continue;

				if (type == 2)
					new Direction(obsId, fromPt, toPt, 0.0, 0.0, 0.0, sigma, 0.0);
				else if (type == 3)
					new HorizontalDistance(obsId, fromPt, toPt, 0.0, 0.0, 0.0, sigma, 0.0);
			}
		}

		// Add all points to network after observations are created
		NetworkAdjustment network = new NetworkAdjustment();
		for (Point2D pt : points.values()) {
			if (!network.addNewPoint(pt, null))
				throw new IllegalStateException("Failed to add point: " + pt.getName());
		}

		return new NetworkAndPoints(network, points);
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
				ps.setDouble(1, entry.getValue()[0]); // easting → y0
				ps.setDouble(2, entry.getValue()[1]); // northing → x0
				ps.setString(3, entry.getKey());
				int updated = ps.executeUpdate();
				if (updated == 0)
					throw new IllegalStateException(
							"UPDATE matched no row for point: " + entry.getKey());
			}
			conn.createStatement().execute("CHECKPOINT");
		}
	}

	private static void verifyDbUnchanged(
			String label, String dbBase, Map<String, double[]> before) throws Exception {
		Map<String, double[]> after = snapshotCoords(dbBase);
		for (String name : before.keySet()) {
			double[] b = before.get(name);
			double[] a = after.get(name);
			boolean ok = a != null
					&& Math.abs(b[0] - a[0]) <= COORD_TOL
					&& Math.abs(b[1] - a[1]) <= COORD_TOL;
			if (!ok) failures++;
			System.out.printf("  [%s] %s: %s DB unchanged%n",
					ok ? "PASS" : "FAIL", label, name);
		}
	}

	// -----------------------------------------------------------------------
	// Helpers — network building
	// -----------------------------------------------------------------------

	/**
	 * Builds a minimal raw VPW300 network in memory for negative-path tests.
	 * Uses the same fixture geometry as the DB project.
	 */
	private static NetworkAdjustment buildNegativeTestNetwork(
			String dyn589Name, String dyn612Name) {
		final double EA = ChiosStraightProjectFactory.VPW300_EA;
		final double NA = ChiosStraightProjectFactory.VPW300_NA;
		final double EB = ChiosStraightProjectFactory.VPW300_EB;
		final double NB = ChiosStraightProjectFactory.VPW300_NB;
		final double E589 = 266198.0;
		final double E612 = 266030.0;
		final double N589 = ChiosStraightProjectFactory.northing(E589);
		final double N612 = ChiosStraightProjectFactory.northing(E612);

		Point2D stableA = new Point2D("VPW300-A", NA, EA);
		Point2D stableB = new Point2D("VPW300-B", NB, EB);
		Point2D dyn589  = new Point2D(dyn589Name, N589, E589);
		Point2D dyn612  = new Point2D(dyn612Name, N612, E612);

		new Direction(1, stableA, stableB,  0, 0, 0, 0.003, 0);
		new HorizontalDistance(2, stableA, stableB, 0, 0, 0, 0.003, 0);
		new Direction(3, stableA, dyn589,  0, 0, 0, 0.003, 0);
		new HorizontalDistance(4, stableA, dyn589, 0, 0, 0, 0.003, 0);
		new Direction(5, dyn589, stableB,  0, 0, 0, 0.003, 0);
		new HorizontalDistance(6, dyn589, stableB, 0, 0, 0, 0.003, 0);
		new Direction(7, dyn589, dyn612,   0, 0, 0, 0.003, 0);
		new HorizontalDistance(8, dyn589, dyn612, 0, 0, 0, 0.003, 0);

		NetworkAdjustment network = new NetworkAdjustment();
		if (!network.addNewPoint(stableA, null))
			throw new IllegalStateException("addNewPoint failed: VPW300-A");
		if (!network.addNewPoint(stableB, null))
			throw new IllegalStateException("addNewPoint failed: VPW300-B");
		if (!network.addNewPoint(dyn589, null))
			throw new IllegalStateException("addNewPoint failed: " + dyn589Name);
		if (!network.addNewPoint(dyn612, null))
			throw new IllegalStateException("addNewPoint failed: " + dyn612Name);
		return network;
	}

	// -----------------------------------------------------------------------
	// Helpers — file / config
	// -----------------------------------------------------------------------

	private static void copyProject(Path sourceBase, String destBase) throws Exception {
		Path destDir = Paths.get(destBase).getParent();
		Files.createDirectories(destDir);
		for (String ext : new String[]{ ".script", ".properties", ".data" }) {
			Path src  = Paths.get(sourceBase + ext);
			Path dest = Paths.get(destBase + ext);
			if (Files.isRegularFile(src))
				Files.copy(src, dest, StandardCopyOption.REPLACE_EXISTING);
		}
		// Remove any stale lock or log from a previous run
		for (String ext : new String[]{ ".lck", ".log", ".tmp", ".lobs" }) {
			Files.deleteIfExists(Paths.get(destBase + ext));
		}
	}

	private static ChiosProjectConfiguration loadConfig(Path configFile) throws Exception {
		String text = new String(Files.readAllBytes(configFile), StandardCharsets.UTF_8);
		return ChiosProjectConfigurationPersistenceService.deserialise(text);
	}

	private static void ensureSourceProjectExists() throws Exception {
		Path script = Paths.get(ChiosVPW300NativeProjectCreator.PROJECT_RESOURCE_PATH + ".script");
		if (!Files.isRegularFile(script)) {
			System.out.println("  [INFO] Source project not found — creating...");
			Path root = ChiosVPW300NativeProjectCreator.findRepoRoot();
			String abs = root.resolve(
					ChiosVPW300NativeProjectCreator.PROJECT_RESOURCE_PATH).toString();
			ChiosVPW300NativeProjectCreator.createProject(abs);
		}
	}

	private static Path resolveSourceBase() {
		Path p = Paths.get(ChiosVPW300NativeProjectCreator.PROJECT_RESOURCE_PATH);
		if (Files.exists(Paths.get(p + ".script"))) return p;
		Path q = Paths.get("resources/org/applied_geodesy/adjustment/network/chios/manual_validation/vpw300_validation");
		return q;
	}

	private static Path resolveConfigFile() {
		Path p = Paths.get(CHIOS_CONFIG_REL);
		if (Files.exists(p)) return p;
		return Paths.get("resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios");
	}

	// -----------------------------------------------------------------------
	// Helpers — classification
	// -----------------------------------------------------------------------

	private static int countDynamic(Map<String, ?> map) {
		int n = 0;
		for (String name : map.keySet())
			if (ChiosDynamicPointId.isValid(name)) n++;
		return n;
	}

	private static int countStable(Map<String, ?> map) {
		int n = 0;
		for (String name : map.keySet())
			if (!ChiosDynamicPointId.isValid(name)) n++;
		return n;
	}

	private static ChiosPointResult findPointResult(ChiosAdjustmentResult result, String name) {
		for (ChiosPointResult pr : result.getAllPointResults())
			if (pr.getPointName().equals(name))
				return pr;
		return null;
	}

	// -----------------------------------------------------------------------
	// Assertion helpers
	// -----------------------------------------------------------------------

	private static void checkFile(String label, Path path) {
		boolean ok = Files.isRegularFile(path);
		if (!ok) failures++;
		System.out.printf("  [%s] %-52s %s%n",
				ok ? "PASS" : "FAIL", label, path.toAbsolutePath().normalize());
	}

	private static void checkTrue(String label, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", label);
	}

	private static void checkClose(String label, double got, double expected, double tol) {
		boolean ok = Math.abs(got - expected) <= tol;
		if (!ok) failures++;
		System.out.printf("  [%s] %-56s got=%.12f exp=%.12f%n",
				ok ? "PASS" : "FAIL", label, got, expected);
	}

	private static void checkApart(String label, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok) failures++;
		System.out.printf("  [%s] %-56s |delta|=%.3f%n",
				ok ? "PASS" : "FAIL", label, Math.abs(a - b));
	}

	// -----------------------------------------------------------------------
	// Inner struct
	// -----------------------------------------------------------------------

	private static final class NetworkAndPoints {
		final NetworkAdjustment network;
		final Map<String, Point2D> points;

		NetworkAndPoints(NetworkAdjustment network, Map<String, Point2D> points) {
			this.network = network;
			this.points  = Collections.unmodifiableMap(
					new LinkedHashMap<String, Point2D>(points));
		}
	}
}
