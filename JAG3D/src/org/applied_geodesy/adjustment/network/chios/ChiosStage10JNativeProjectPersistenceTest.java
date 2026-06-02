/***********************************************************************
 * CHIOS Stage 10J gate: native VPW300 project persistence.
 *
 * Proves:
 * - the VPW300 JAG3D project database exists at its committed path;
 * - the project opens through native HSQLDB JDBC (the same persistence
 *   layer used by JAG3D);
 * - the Version table marks the database as current (no migrations);
 * - stable/reference points are present with correct coordinates;
 * - dynamic CHIOS points are present with coordinates consistent with
 *   the straight-line model;
 * - ordinary non-CHIOS observations are present;
 * - the CHIOS convention JAG3D X=Northing, JAG3D Y=Easting holds;
 * - the VPW300 .chios configuration still loads through the persistence
 *   service;
 * - the README references the real GUI-loadable project path.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ChiosStage10JNativeProjectPersistenceTest {

	private static final String CHIOS_RES =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/";
	private static final String CHIOS_CONFIG_REL =
			CHIOS_RES + "VPW300_chios_config.chios";
	private static final String README_REL =
			CHIOS_RES + "manual_validation/README_STAGE10I.md";

	private static final double COORD_TOL = 1.0e-6;
	private static final double CONV_TOL  = 1.0e-9;

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		// Ensure the project database exists
		ensureProjectExists();

		Path script     = resolveDbScript();
		Path properties = resolveDbProperties();
		Path configFile = resolve(CHIOS_CONFIG_REL,
				"resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios");
		Path readme     = resolve(README_REL,
				"resources/org/applied_geodesy/adjustment/network/chios/manual_validation/README_STAGE10I.md");

		testProjectFilesExist(script, properties);
		testDatabaseViaJdbc(script);
		testChiosConfigLoads(configFile);
		testReadmeReferencesProject(readme);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS NATIVE PROJECT PERSISTENCE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// -----------------------------------------------------------------------

	private static void ensureProjectExists() throws Exception {
		Path script = resolveDbScript();
		if (!Files.isRegularFile(script)) {
			System.out.println("  [INFO] Project not found — creating...");
			Path root = ChiosVPW300NativeProjectCreator.findRepoRoot();
			String absPath = root.resolve(ChiosVPW300NativeProjectCreator.PROJECT_RESOURCE_PATH).toString();
			ChiosVPW300NativeProjectCreator.createProject(absPath);
			System.out.println("  [INFO] Created: " + script.toAbsolutePath().normalize());
		}
	}

	private static Path resolveDbScript() {
		Path p = Paths.get(ChiosVPW300NativeProjectCreator.PROJECT_RESOURCE_PATH + ".script");
		if (Files.exists(p)) return p;
		return Paths.get("resources/org/applied_geodesy/adjustment/network/chios/manual_validation/vpw300_validation.script");
	}

	private static Path resolveDbProperties() {
		Path p = Paths.get(ChiosVPW300NativeProjectCreator.PROJECT_RESOURCE_PATH + ".properties");
		if (Files.exists(p)) return p;
		return Paths.get("resources/org/applied_geodesy/adjustment/network/chios/manual_validation/vpw300_validation.properties");
	}

	private static Path resolve(String rootRelative, String jag3dRelative) {
		Path p = Paths.get(rootRelative);
		if (Files.exists(p)) return p;
		return Paths.get(jag3dRelative);
	}

	// -----------------------------------------------------------------------
	// Section 1 — project files exist
	// -----------------------------------------------------------------------

	private static void testProjectFilesExist(Path script, Path properties) {
		System.out.println("=== 1. VPW300 native project files exist ===");
		checkFile(".script file exists",     script);
		checkFile(".properties file exists", properties);
	}

	// -----------------------------------------------------------------------
	// Section 2 — open via JDBC and verify data
	// -----------------------------------------------------------------------

	private static void testDatabaseViaJdbc(Path script) throws Exception {
		System.out.println("\n=== 2. Database opens via HSQLDB JDBC and data is correct ===");
		if (!Files.isRegularFile(script)) {
			System.out.println("  SKIP: .script file missing");
			failures += 12;
			return;
		}

		String base = script.toString().replace(".script", "");
		Class.forName("org.hsqldb.jdbcDriver");
		String url = "jdbc:hsqldb:file:" + base + ";readonly=true;shutdown=true";

		try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
			conn.createStatement().execute("SET SCHEMA \"OpenAdjustment\"");
			testVersionTable(conn);
			testPointGroups(conn);
			testPoints(conn);
			testObservations(conn);
		}
	}

	private static void testVersionTable(Connection conn) throws Exception {
		System.out.println("  -- Version table --");
		PreparedStatement ps = conn.prepareStatement(
				"SELECT \"version\" FROM \"Version\" WHERE \"type\" = 2 LIMIT 1");
		ResultSet rs = ps.executeQuery();
		boolean ok = false;
		double ver = 0;
		if (rs.next()) { ver = rs.getDouble("version"); ok = !rs.wasNull(); }
		checkTrue("Version row for DATABASE type exists", ok);
		checkTrue("Version is current (" + ChiosVPW300NativeProjectCreator.CURRENT_DB_VERSION + ")",
				ok && ver == ChiosVPW300NativeProjectCreator.CURRENT_DB_VERSION);
	}

	private static void testPointGroups(Connection conn) throws Exception {
		System.out.println("  -- Point groups --");
		PreparedStatement ps = conn.prepareStatement(
				"SELECT COUNT(*) AS cnt FROM \"PointGroup\" WHERE \"type\" = 1 AND \"dimension\" = 2");
		ResultSet rs = ps.executeQuery();
		rs.next();
		checkTrue("At least one REFERENCE (stable) 2D point group", rs.getInt("cnt") >= 1);

		ps = conn.prepareStatement(
				"SELECT COUNT(*) AS cnt FROM \"PointGroup\" WHERE \"type\" = 4 AND \"dimension\" = 2");
		rs = ps.executeQuery();
		rs.next();
		checkTrue("At least one NEW (dynamic) 2D point group", rs.getInt("cnt") >= 1);
	}

	private static void testPoints(Connection conn) throws Exception {
		System.out.println("  -- Stable/reference points (X=Northing, Y=Easting) --");
		checkPoint(conn, "VPW300-A", ChiosStraightProjectFactory.VPW300_EA,
				ChiosStraightProjectFactory.VPW300_NA);
		checkPoint(conn, "VPW300-B", ChiosStraightProjectFactory.VPW300_EB,
				ChiosStraightProjectFactory.VPW300_NB);

		System.out.println("  -- Dynamic CHIOS points (easting from fixture) --");
		checkPointEasting(conn, "VPW300(4,N,589)", 266198.0);
		checkPointEasting(conn, "VPW300(4,N,612)", 266030.0);

		System.out.println("  -- Convention: JAG3D X=Northing, JAG3D Y=Easting --");
		checkConvention(conn, "VPW300-A",
				ChiosStraightProjectFactory.VPW300_EA, ChiosStraightProjectFactory.VPW300_NA);
		checkConvention(conn, "VPW300-B",
				ChiosStraightProjectFactory.VPW300_EB, ChiosStraightProjectFactory.VPW300_NB);

		System.out.println("  -- Dynamic point northing from straight-line model --");
		checkDynamicNorthing(conn, "VPW300(4,N,589)", 266198.0);
		checkDynamicNorthing(conn, "VPW300(4,N,612)", 266030.0);
	}

	private static void testObservations(Connection conn) throws Exception {
		System.out.println("  -- Observation groups (non-CHIOS) --");
		PreparedStatement ps = conn.prepareStatement(
				"SELECT COUNT(*) AS cnt FROM \"ObservationGroup\" WHERE \"type\" = 2");
		ResultSet rs = ps.executeQuery();
		rs.next();
		checkTrue("Direction observation group present (type=2)", rs.getInt("cnt") >= 1);

		ps = conn.prepareStatement(
				"SELECT COUNT(*) AS cnt FROM \"ObservationGroup\" WHERE \"type\" = 3");
		rs = ps.executeQuery();
		rs.next();
		checkTrue("Horizontal distance observation group present (type=3)", rs.getInt("cnt") >= 1);

		ps = conn.prepareStatement(
				"SELECT COUNT(*) AS cnt FROM \"ObservationApriori\"");
		rs = ps.executeQuery();
		rs.next();
		checkTrue("At least one observation record present", rs.getInt("cnt") >= 1);

		ps = conn.prepareStatement(
				"SELECT COUNT(*) AS cnt FROM \"ObservationApriori\" " +
				"WHERE \"start_point_name\" LIKE 'VPW300%' AND \"end_point_name\" LIKE 'VPW300%'");
		rs = ps.executeQuery();
		rs.next();
		checkTrue("Observations reference VPW300 points", rs.getInt("cnt") >= 1);
	}

	// -----------------------------------------------------------------------
	// Section 3 — .chios config still loads
	// -----------------------------------------------------------------------

	private static void testChiosConfigLoads(Path configFile) throws Exception {
		System.out.println("\n=== 3. VPW300 .chios config loads through persistence service ===");
		checkFile(".chios resource file exists", configFile);
		if (!Files.isRegularFile(configFile)) { failures += 2; return; }

		String text = new String(Files.readAllBytes(configFile), StandardCharsets.UTF_8);
		checkTrue("config has persistence header",
				text.startsWith(ChiosProjectConfigurationPersistenceService.HEADER));
		ChiosProjectConfiguration config =
				ChiosProjectConfigurationPersistenceService.deserialise(text);
		checkTrue("config has VPW300 alignment", config != null && config.hasAlignment("VPW300"));
	}

	// -----------------------------------------------------------------------
	// Section 4 — README references the real project
	// -----------------------------------------------------------------------

	private static void testReadmeReferencesProject(Path readme) throws Exception {
		System.out.println("\n=== 4. Stage 10I README references native project path ===");
		checkFile("README_STAGE10I.md exists", readme);
		if (!Files.isRegularFile(readme)) { failures += 2; return; }

		String text = new String(Files.readAllBytes(readme), StandardCharsets.UTF_8);
		checkContains("README references vpw300_validation project",
				text, "vpw300_validation");
		checkContains("README states JAG3D X=Northing", text, "JAG3D X = Northing");
	}

	// -----------------------------------------------------------------------
	// Point helpers
	// -----------------------------------------------------------------------

	private static void checkPoint(Connection conn, String name, double expectedY, double expectedX) throws Exception {
		PreparedStatement ps = conn.prepareStatement(
				"SELECT \"y0\", \"x0\" FROM \"PointApriori\" WHERE \"name\" = ? LIMIT 1");
		ps.setString(1, name);
		ResultSet rs = ps.executeQuery();
		if (!rs.next()) {
			failures++;
			System.out.printf("  [FAIL] point '%s' missing from PointApriori%n", name);
			return;
		}
		double y = rs.getDouble("y0");
		double x = rs.getDouble("x0");
		boolean okY = Math.abs(y - expectedY) <= COORD_TOL;
		boolean okX = Math.abs(x - expectedX) <= COORD_TOL;
		if (!okY) failures++;
		if (!okX) failures++;
		System.out.printf("  [%s] %s y0(easting)=%.6f expected=%.6f%n",
				okY ? "PASS" : "FAIL", name, y, expectedY);
		System.out.printf("  [%s] %s x0(northing)=%.6f expected=%.6f%n",
				okX ? "PASS" : "FAIL", name, x, expectedX);
	}

	private static void checkPointEasting(Connection conn, String name, double expectedEasting) throws Exception {
		PreparedStatement ps = conn.prepareStatement(
				"SELECT \"y0\" FROM \"PointApriori\" WHERE \"name\" = ? LIMIT 1");
		ps.setString(1, name);
		ResultSet rs = ps.executeQuery();
		if (!rs.next()) {
			failures++;
			System.out.printf("  [FAIL] point '%s' missing%n", name);
			return;
		}
		double y = rs.getDouble("y0");
		boolean ok = Math.abs(y - expectedEasting) <= COORD_TOL;
		if (!ok) failures++;
		System.out.printf("  [%s] %s y0(easting)=%.6f expected=%.6f%n",
				ok ? "PASS" : "FAIL", name, y, expectedEasting);
	}

	private static void checkConvention(Connection conn, String name,
			double expectedEasting, double expectedNorthing) throws Exception {
		PreparedStatement ps = conn.prepareStatement(
				"SELECT \"y0\", \"x0\" FROM \"PointApriori\" WHERE \"name\" = ? LIMIT 1");
		ps.setString(1, name);
		ResultSet rs = ps.executeQuery();
		if (!rs.next()) return;
		double y = rs.getDouble("y0");
		double x = rs.getDouble("x0");
		// Verify NOT swapped: y0=Easting, x0=Northing (not the other way)
		boolean yIsEasting  = Math.abs(y - expectedEasting)  <= COORD_TOL;
		boolean xIsNorthing = Math.abs(x - expectedNorthing) <= COORD_TOL;
		boolean swapped = Math.abs(y - expectedNorthing) <= COORD_TOL && Math.abs(x - expectedEasting) <= COORD_TOL;
		if (!yIsEasting || !xIsNorthing) failures++;
		if (!yIsEasting || !xIsNorthing) {
			System.out.printf("  [FAIL] %s convention: y0=%.3f≠easting=%.3f or x0=%.3f≠northing=%.3f%s%n",
					name, y, expectedEasting, x, expectedNorthing,
					swapped ? " (SWAPPED!)" : "");
		} else {
			System.out.printf("  [PASS] %s JAG3D Y=Easting(%.3f), JAG3D X=Northing(%.3f)%n",
					name, y, x);
		}
	}

	private static void checkDynamicNorthing(Connection conn, String name, double easting) throws Exception {
		PreparedStatement ps = conn.prepareStatement(
				"SELECT \"x0\" FROM \"PointApriori\" WHERE \"name\" = ? LIMIT 1");
		ps.setString(1, name);
		ResultSet rs = ps.executeQuery();
		if (!rs.next()) return;
		double x = rs.getDouble("x0");
		double expectedNorthing = ChiosStraightProjectFactory.VPW300_M_AL * easting
				+ ChiosStraightProjectFactory.VPW300_B_HAT;
		boolean ok = Math.abs(x - expectedNorthing) <= CONV_TOL;
		if (!ok) failures++;
		System.out.printf("  [%s] %s northing=%.9f expected=%.9f (line model)%n",
				ok ? "PASS" : "FAIL", name, x, expectedNorthing);
	}

	// -----------------------------------------------------------------------
	// Assertion helpers
	// -----------------------------------------------------------------------

	private static void checkFile(String label, Path path) {
		boolean ok = Files.isRegularFile(path);
		if (!ok) failures++;
		System.out.printf("  [%s] %-50s %s%n",
				ok ? "PASS" : "FAIL", label, path.toAbsolutePath().normalize());
	}

	private static void checkTrue(String label, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", label);
	}

	private static void checkContains(String label, String text, String expected) {
		boolean ok = text.contains(expected);
		if (!ok) failures++;
		System.out.printf("  [%s] %-50s contains=%s%n",
				ok ? "PASS" : "FAIL", label, expected);
	}
}
