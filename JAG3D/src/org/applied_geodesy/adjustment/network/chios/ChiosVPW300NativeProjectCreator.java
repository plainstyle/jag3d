/***********************************************************************
 * CHIOS Stage 10J: VPW300 native JAG3D project creator.
 *
 * Creates a valid JAG3D HSQLDB project database populated with the
 * VPW300 CHIOS fixture data.  The database uses the native JAG3D
 * persistence format and is openable by the JAG3D GUI without any
 * special code path or migration.
 *
 * Run once with main() from the repo root to (re)generate the
 * committed project files under
 *   JAG3D/resources/.../manual_validation/vpw300_validation.*
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.Statement;

public class ChiosVPW300NativeProjectCreator {

	public static final String PROJECT_RESOURCE_PATH =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/manual_validation/vpw300_validation";

	// Current JAG3D database version — matches Version.get(VersionType.DATABASE)
	static final double CURRENT_DB_VERSION = 20260428.0;

	// VPW300 coordinates (from ChiosStraightProjectFactory)
	private static final double EA = ChiosStraightProjectFactory.VPW300_EA;
	private static final double NA = ChiosStraightProjectFactory.VPW300_NA;
	private static final double EB = ChiosStraightProjectFactory.VPW300_EB;
	private static final double NB = ChiosStraightProjectFactory.VPW300_NB;
	private static final double M  = ChiosStraightProjectFactory.VPW300_M_AL;
	private static final double B  = ChiosStraightProjectFactory.VPW300_B_HAT;
	private static final double E589 = 266198.0;
	private static final double E612 = 266030.0;

	private static double n(double easting) { return M * easting + B; }
	private static double dist(double n1, double e1, double n2, double e2) {
		return Math.sqrt((n2 - n1) * (n2 - n1) + (e2 - e1) * (e2 - e1));
	}
	private static double az(double nFrom, double eFrom, double nTo, double eTo) {
		double a = Math.atan2(eTo - eFrom, nTo - nFrom);
		return a < 0 ? a + 2.0 * Math.PI : a;
	}

	public static void main(String[] args) throws Exception {
		String dbPath = args.length > 0 ? args[0] : PROJECT_RESOURCE_PATH;
		Path root = findRepoRoot();
		String absPath = root.resolve(dbPath).toString();
		for (String ext : new String[]{".script", ".properties", ".data", ".lobs", ".log", ".tmp"}) {
			Files.deleteIfExists(Paths.get(absPath + ext));
		}
		createProject(absPath);
		System.out.println("[ChiosVPW300NativeProjectCreator] Created project: " + absPath + ".script");
	}

	static Path findRepoRoot() {
		Path p = Paths.get("").toAbsolutePath();
		while (p != null) {
			if (p.resolve("JAG3D").toFile().isDirectory()) return p;
			p = p.getParent();
		}
		return Paths.get("").toAbsolutePath();
	}

	public static void createProject(String dbPath) throws Exception {
		// Ensure parent directory exists
		new File(dbPath).getParentFile().mkdirs();
		Class.forName("org.hsqldb.jdbcDriver");
		String url = "jdbc:hsqldb:file:" + dbPath + ";shutdown=true";
		try (Connection conn = DriverManager.getConnection(url, "sa", "")) {
			setupSchema(conn);
			createAllTables(conn);
			insertSingletonRows(conn);
			insertVPW300Data(conn);
		}
	}

	// -----------------------------------------------------------------------
	// Schema setup
	// -----------------------------------------------------------------------

	private static void setupSchema(Connection conn) throws Exception {
		Statement s = conn.createStatement();
		s.execute("SET FILES NIO SIZE 8192");
		s.execute("DROP SCHEMA \"OpenAdjustment\" IF EXISTS CASCADE");
		s.execute("CREATE SCHEMA \"OpenAdjustment\"");
		s.execute("SET INITIAL SCHEMA \"OpenAdjustment\"");
		s.execute("SET SCHEMA \"OpenAdjustment\"");
	}

	// -----------------------------------------------------------------------
	// Table DDL (all final schemas after JAG3D version 20260428)
	// -----------------------------------------------------------------------

	private static void createAllTables(Connection conn) throws Exception {
		Statement s = conn.createStatement();

		// --- Version table (critical: isOADBVersionFX checks for this) ---
		s.execute("CREATE CACHED TABLE \"Version\"(" +
				"\"type\" SMALLINT NOT NULL PRIMARY KEY, " +
				"\"version\" DOUBLE NOT NULL)");

		// --- Project metadata ---
		s.execute("CREATE CACHED TABLE \"ProjectMetadata\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"name\" VARCHAR(256) DEFAULT '' NOT NULL, " +
				"\"operator\" VARCHAR(256) DEFAULT '' NOT NULL, " +
				"\"description\" VARCHAR(10000) DEFAULT '' NOT NULL, " +
				"\"date\" TIMESTAMP(6) DEFAULT NOW() NOT NULL, " +
				"\"customer_id\" VARCHAR(256) DEFAULT '' NOT NULL, " +
				"\"project_id\" VARCHAR(256) DEFAULT '' NOT NULL)");

		// --- Adjustment definition (final schema after all migrations) ---
		s.execute("CREATE CACHED TABLE \"AdjustmentDefinition\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"type\" SMALLINT DEFAULT 1 NOT NULL, " +
				"\"number_of_iterations\" INTEGER DEFAULT 50 NOT NULL, " +
				"\"robust_estimation_limit\" DOUBLE DEFAULT 1.05 NOT NULL, " +
				"\"number_of_principal_components\" INTEGER DEFAULT 3 NOT NULL, " +
				"\"estimate_direction_set_orientation_approximation\" BOOLEAN DEFAULT TRUE NOT NULL, " +
				"\"congruence_analysis\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"apply_variance_of_unit_weight\" BOOLEAN DEFAULT TRUE NOT NULL, " +
				"\"confidence_level\" DOUBLE DEFAULT 0.001 NOT NULL, " +
				"\"exclude_underdetermined_points\" BOOLEAN DEFAULT FALSE NOT NULL)");

		// --- Test statistic definition ---
		s.execute("CREATE CACHED TABLE \"TestStatisticDefinition\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"type\" SMALLINT DEFAULT 1 NOT NULL, " +
				"\"probability_value\" DOUBLE DEFAULT 0.001 NOT NULL, " +
				"\"power_of_test\" DOUBLE DEFAULT 0.80 NOT NULL, " +
				"\"familywise_error_rate\" BOOLEAN DEFAULT FALSE NOT NULL)");

		// --- Rank defect ---
		s.execute("CREATE CACHED TABLE \"RankDefect\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"user_defined\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"ty\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"tx\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"tz\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"ry\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"rx\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"rz\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"sy\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"sx\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"sz\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"my\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"mx\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"mz\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"mxy\" BOOLEAN DEFAULT FALSE NOT NULL, " +
				"\"mxyz\" BOOLEAN DEFAULT FALSE NOT NULL)");

		// --- Reduction definition (final: no earth_radius, has axes) ---
		s.execute("CREATE CACHED TABLE \"ReductionDefinition\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"projection_type\" SMALLINT DEFAULT 0 NOT NULL, " +
				"\"reference_height\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"x0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"y0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"z0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"reference_latitude\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"reference_longitude\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"major_axis\" DOUBLE DEFAULT 6371000.0 NOT NULL, " +
				"\"minor_axis\" DOUBLE DEFAULT 6371000.0 NOT NULL)");

		s.execute("CREATE CACHED TABLE \"ReductionTask\"(" +
				"\"reduction_id\" INTEGER NOT NULL, " +
				"\"type\" SMALLINT NOT NULL, " +
				"PRIMARY KEY(\"reduction_id\", \"type\"), " +
				"CONSTRAINT \"ReductionDefinitionOnGroupDelete\" FOREIGN KEY(\"reduction_id\") REFERENCES \"ReductionDefinition\"(\"id\") ON DELETE CASCADE)");

		// --- Unscented transformation ---
		s.execute("CREATE CACHED TABLE \"UnscentedTransformation\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"scaling\" DOUBLE DEFAULT 1.0 NOT NULL, " +
				"\"damping\" DOUBLE DEFAULT 2.0 NOT NULL, " +
				"\"weight_zero\" DOUBLE DEFAULT 0.0 NOT NULL)");

		// --- Export result ---
		s.execute("CREATE CACHED TABLE \"ExportResult\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"type\" INTEGER DEFAULT 0 NOT NULL)");

		// --- Formatter options ---
		s.execute("CREATE CACHED TABLE \"FormatterOption\"(" +
				"\"type\" SMALLINT NOT NULL PRIMARY KEY, " +
				"\"unit\" SMALLINT NULL, " +
				"\"digits\" TINYINT NOT NULL)");

		// --- Table row highlight (with opacity from migration 20221220) ---
		s.execute("CREATE CACHED TABLE \"TableRowHighlightScheme\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"type\" SMALLINT DEFAULT 0 NOT NULL)");

		s.execute("CREATE CACHED TABLE \"TableRowHighlightRange\"(" +
				"\"type\" SMALLINT NOT NULL PRIMARY KEY, " +
				"\"left_boundary\" DOUBLE NOT NULL, " +
				"\"right_boundary\" DOUBLE NOT NULL)");

		s.execute("CREATE CACHED TABLE \"TableRowHighlightProperty\"(" +
				"\"type\" SMALLINT NOT NULL PRIMARY KEY, " +
				"\"red\" DOUBLE DEFAULT 0.5 NOT NULL, " +
				"\"green\" DOUBLE DEFAULT 0.5 NOT NULL, " +
				"\"blue\" DOUBLE DEFAULT 0.5 NOT NULL, " +
				"\"opacity\" DOUBLE DEFAULT 1.0 NOT NULL)");

		// --- Table column properties ---
		s.execute("CREATE CACHED TABLE \"TableColumnProperty\"(" +
				"\"table_type\" SMALLINT NOT NULL, " +
				"\"column_type\" SMALLINT NOT NULL, " +
				"\"width\" DOUBLE DEFAULT 125 NOT NULL, " +
				"\"sort_type\" TINYINT DEFAULT 1 NOT NULL, " +
				"\"sort_order\" SMALLINT DEFAULT -1 NOT NULL, " +
				"\"column_order\" SMALLINT DEFAULT 0 NOT NULL, " +
				"PRIMARY KEY(\"table_type\",\"column_type\"))");

		// --- Import separation ---
		s.execute("CREATE CACHED TABLE \"ImportSeparation\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"separate\" BOOLEAN DEFAULT FALSE NOT NULL)");

		// --- Point groups (type: REFERENCE=1, STOCHASTIC=2, DATUM=3, NEW=4) ---
		s.execute("CREATE CACHED TABLE \"PointGroup\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"name\" VARCHAR(256) NOT NULL, " +
				"\"type\" SMALLINT NOT NULL, " +
				"\"dimension\" TINYINT NOT NULL, " +
				"\"enable\" BOOLEAN NOT NULL, " +
				"\"order\" INTEGER DEFAULT 0 NOT NULL)");

		s.execute("CREATE CACHED TABLE \"PointGroupUncertainty\"(" +
				"\"group_id\" INTEGER NOT NULL, " +
				"\"type\" SMALLINT NOT NULL, " +
				"\"value\" DOUBLE NOT NULL, " +
				"PRIMARY KEY(\"group_id\",\"type\"), " +
				"CONSTRAINT \"PointGroupUncertaintyOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"PointGroup\"(\"id\") ON DELETE CASCADE)");

		s.execute("CREATE CACHED TABLE \"PointApriori\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"group_id\" INTEGER NOT NULL, " +
				"\"name\" VARCHAR(256) NOT NULL, " +
				"\"code\" VARCHAR(256) NOT NULL, " +
				"\"y0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"x0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"z0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"sigma_y0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"sigma_x0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"sigma_z0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"enable\" BOOLEAN DEFAULT TRUE NOT NULL, " +
				"CONSTRAINT \"PointOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"PointGroup\"(\"id\") ON DELETE CASCADE, " +
				"CONSTRAINT \"UniquePointName\" UNIQUE (\"name\"))");

		// PointAposteriori — final schema (includes renamed helmert→confidence_ellipse_* columns)
		s.execute("CREATE CACHED TABLE \"PointAposteriori\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"y\" DOUBLE NOT NULL, \"x\" DOUBLE NOT NULL, \"z\" DOUBLE NOT NULL, " +
				"\"sigma_y0\" DOUBLE NOT NULL, \"sigma_x0\" DOUBLE NOT NULL, \"sigma_z0\" DOUBLE NOT NULL, " +
				"\"sigma_y\" DOUBLE NOT NULL, \"sigma_x\" DOUBLE NOT NULL, \"sigma_z\" DOUBLE NOT NULL, " +
				"\"confidence_major_axis\" DOUBLE NOT NULL, \"confidence_middle_axis\" DOUBLE NOT NULL, \"confidence_minor_axis\" DOUBLE NOT NULL, " +
				"\"confidence_alpha\" DOUBLE NOT NULL, \"confidence_beta\" DOUBLE NOT NULL, \"confidence_gamma\" DOUBLE NOT NULL, " +
				"\"confidence_ellipse_major_axis\" DOUBLE NOT NULL, " +
				"\"confidence_ellipse_minor_axis\" DOUBLE NOT NULL, " +
				"\"confidence_ellipse_angle\" DOUBLE NOT NULL, " +
				"\"redundancy_y\" DOUBLE NOT NULL, \"redundancy_x\" DOUBLE NOT NULL, \"redundancy_z\" DOUBLE NOT NULL, " +
				"\"gross_error_y\" DOUBLE NOT NULL, \"gross_error_x\" DOUBLE NOT NULL, \"gross_error_z\" DOUBLE NOT NULL, " +
				"\"minimal_detectable_bias_y\" DOUBLE NOT NULL, \"minimal_detectable_bias_x\" DOUBLE NOT NULL, \"minimal_detectable_bias_z\" DOUBLE NOT NULL, " +
				"\"influence_on_position_y\" DOUBLE NOT NULL, \"influence_on_position_x\" DOUBLE NOT NULL, \"influence_on_position_z\" DOUBLE NOT NULL, " +
				"\"influence_on_network_distortion\" DOUBLE NOT NULL, " +
				"\"first_principal_component_y\" DOUBLE NOT NULL, \"first_principal_component_x\" DOUBLE NOT NULL, \"first_principal_component_z\" DOUBLE NOT NULL, " +
				"\"omega\" DOUBLE NOT NULL, \"p_prio\" DOUBLE NOT NULL, \"p_post\" DOUBLE NOT NULL, " +
				"\"t_prio\" DOUBLE NOT NULL, \"t_post\" DOUBLE NOT NULL, \"significant\" BOOLEAN NOT NULL, \"covar_index\" INTEGER NOT NULL, " +
				"\"residual_x\" DOUBLE DEFAULT 0 NOT NULL, \"residual_y\" DOUBLE DEFAULT 0 NOT NULL, \"residual_z\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"maximum_tolerable_bias_x\" DOUBLE DEFAULT 0 NOT NULL, \"maximum_tolerable_bias_y\" DOUBLE DEFAULT 0 NOT NULL, \"maximum_tolerable_bias_z\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"number_of_observations\" INTEGER DEFAULT 0 NOT NULL, " +
				"CONSTRAINT \"PointOnDelete\" FOREIGN KEY(\"id\") REFERENCES \"PointApriori\"(\"id\") ON DELETE CASCADE)");

		// --- Observation groups (type: DIRECTION=2, HORIZONTAL_DISTANCE=3) ---
		s.execute("CREATE CACHED TABLE \"ObservationGroup\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"name\" VARCHAR(256) NOT NULL, " +
				"\"type\" SMALLINT NOT NULL, " +
				"\"enable\" BOOLEAN NOT NULL, " +
				"\"reference_epoch\" BOOLEAN DEFAULT TRUE NOT NULL, " +
				"\"order\" INTEGER DEFAULT 0 NOT NULL)");

		s.execute("CREATE CACHED TABLE \"ObservationGroupUncertainty\"(" +
				"\"group_id\" INTEGER NOT NULL, " +
				"\"type\" SMALLINT NOT NULL, " +
				"\"value\" DOUBLE NOT NULL, " +
				"PRIMARY KEY(\"group_id\",\"type\"), " +
				"CONSTRAINT \"ObservationGroupUncertaintyOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"ObservationGroup\"(\"id\") ON DELETE CASCADE)");

		s.execute("CREATE CACHED TABLE \"ObservationApriori\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"group_id\" INTEGER NOT NULL, " +
				"\"start_point_name\" VARCHAR(256) NOT NULL, " +
				"\"end_point_name\" VARCHAR(256) NOT NULL, " +
				"\"instrument_height\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"reflector_height\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"value_0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"sigma_0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"distance_0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"enable\" BOOLEAN DEFAULT TRUE NOT NULL, " +
				"CONSTRAINT \"ObservationOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"ObservationGroup\"(\"id\") ON DELETE CASCADE)");

		// ObservationAposteriori — final schema (includes residual, maximum_tolerable_bias)
		s.execute("CREATE CACHED TABLE \"ObservationAposteriori\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"value\" DOUBLE NOT NULL, \"sigma_0\" DOUBLE NOT NULL, \"sigma\" DOUBLE NOT NULL, " +
				"\"redundancy\" DOUBLE NOT NULL, \"gross_error\" DOUBLE NOT NULL, " +
				"\"minimal_detectable_bias\" DOUBLE NOT NULL, \"influence_on_position\" DOUBLE NOT NULL, " +
				"\"influence_on_network_distortion\" DOUBLE NOT NULL, \"omega\" DOUBLE NOT NULL, " +
				"\"p_prio\" DOUBLE NOT NULL, \"p_post\" DOUBLE NOT NULL, " +
				"\"t_prio\" DOUBLE NOT NULL, \"t_post\" DOUBLE NOT NULL, \"significant\" BOOLEAN NOT NULL, " +
				"\"residual\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"maximum_tolerable_bias\" DOUBLE DEFAULT 0 NOT NULL, " +
				"CONSTRAINT \"ObservationOnDelete\" FOREIGN KEY(\"id\") REFERENCES \"ObservationApriori\"(\"id\") ON DELETE CASCADE)");

		// --- Additional parameters ---
		s.execute("CREATE CACHED TABLE \"AdditionalParameterApriori\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"group_id\" INTEGER NOT NULL, " +
				"\"type\" SMALLINT NOT NULL, " +
				"\"value_0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"enable\" BOOLEAN NOT NULL, " +
				"CONSTRAINT \"AdditionalParameterOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"ObservationGroup\"(\"id\") ON DELETE CASCADE)");

		s.execute("CREATE CACHED TABLE \"AdditionalParameterAposteriori\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"value\" DOUBLE NOT NULL, \"sigma\" DOUBLE NOT NULL, \"confidence\" DOUBLE NOT NULL, " +
				"\"gross_error\" DOUBLE NOT NULL, \"minimal_detectable_bias\" DOUBLE NOT NULL, " +
				"\"p_prio\" DOUBLE NOT NULL, \"p_post\" DOUBLE NOT NULL, " +
				"\"t_prio\" DOUBLE NOT NULL, \"t_post\" DOUBLE NOT NULL, \"significant\" BOOLEAN NOT NULL, " +
				"CONSTRAINT \"AdditionalParameterOnDelete\" FOREIGN KEY(\"id\") REFERENCES \"AdditionalParameterApriori\"(\"id\") ON DELETE CASCADE)");

		// --- GNSS observations (empty — no GNSS in VPW300 fixture) ---
		s.execute("CREATE CACHED TABLE \"GNSSObservationApriori\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"group_id\" INTEGER NOT NULL, " +
				"\"start_point_name\" VARCHAR(256) NOT NULL, \"end_point_name\" VARCHAR(256) NOT NULL, " +
				"\"y0\" DOUBLE DEFAULT 0 NOT NULL, \"x0\" DOUBLE DEFAULT 0 NOT NULL, \"z0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"sigma_y0\" DOUBLE DEFAULT 0 NOT NULL, \"sigma_x0\" DOUBLE DEFAULT 0 NOT NULL, \"sigma_z0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"enable\" BOOLEAN DEFAULT TRUE NOT NULL, " +
				"CONSTRAINT \"GNSSObservationOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"ObservationGroup\"(\"id\") ON DELETE CASCADE)");

		s.execute("CREATE CACHED TABLE \"GNSSObservationAposteriori\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"y\" DOUBLE NOT NULL, \"x\" DOUBLE NOT NULL, \"z\" DOUBLE NOT NULL, " +
				"\"sigma_y0\" DOUBLE NOT NULL, \"sigma_x0\" DOUBLE NOT NULL, \"sigma_z0\" DOUBLE NOT NULL, " +
				"\"sigma_y\" DOUBLE NOT NULL, \"sigma_x\" DOUBLE NOT NULL, \"sigma_z\" DOUBLE NOT NULL, " +
				"\"redundancy_y\" DOUBLE NOT NULL, \"redundancy_x\" DOUBLE NOT NULL, \"redundancy_z\" DOUBLE NOT NULL, " +
				"\"gross_error_y\" DOUBLE NOT NULL, \"gross_error_x\" DOUBLE NOT NULL, \"gross_error_z\" DOUBLE NOT NULL, " +
				"\"minimal_detectable_bias_y\" DOUBLE NOT NULL, \"minimal_detectable_bias_x\" DOUBLE NOT NULL, \"minimal_detectable_bias_z\" DOUBLE NOT NULL, " +
				"\"influence_on_position_y\" DOUBLE NOT NULL, \"influence_on_position_x\" DOUBLE NOT NULL, \"influence_on_position_z\" DOUBLE NOT NULL, " +
				"\"influence_on_network_distortion\" DOUBLE NOT NULL, \"omega\" DOUBLE NOT NULL, " +
				"\"p_prio\" DOUBLE NOT NULL, \"p_post\" DOUBLE NOT NULL, \"t_prio\" DOUBLE NOT NULL, \"t_post\" DOUBLE NOT NULL, \"significant\" BOOLEAN NOT NULL, " +
				"\"residual_x\" DOUBLE DEFAULT 0 NOT NULL, \"residual_y\" DOUBLE DEFAULT 0 NOT NULL, \"residual_z\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"maximum_tolerable_bias_x\" DOUBLE DEFAULT 0 NOT NULL, \"maximum_tolerable_bias_y\" DOUBLE DEFAULT 0 NOT NULL, \"maximum_tolerable_bias_z\" DOUBLE DEFAULT 0 NOT NULL, " +
				"CONSTRAINT \"GNSSObservationOnDelete\" FOREIGN KEY(\"id\") REFERENCES \"GNSSObservationApriori\"(\"id\") ON DELETE CASCADE)");

		// --- Congruence analysis (empty) ---
		s.execute("CREATE CACHED TABLE \"CongruenceAnalysisGroup\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"name\" VARCHAR(256) NOT NULL, \"dimension\" TINYINT NOT NULL, " +
				"\"enable\" BOOLEAN NOT NULL, \"order\" INTEGER DEFAULT 0 NOT NULL)");

		s.execute("CREATE CACHED TABLE \"CongruenceAnalysisPointPairApriori\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"group_id\" INTEGER NOT NULL, \"start_point_name\" VARCHAR(256) NOT NULL, " +
				"\"end_point_name\" VARCHAR(256) NOT NULL, \"enable\" BOOLEAN NOT NULL, " +
				"CONSTRAINT \"CongruenceAnalysisPointPairAprioriOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"CongruenceAnalysisGroup\"(\"id\") ON DELETE CASCADE, " +
				"CONSTRAINT \"CongruenceAnalysisUniquePointNamesPerGroup\" UNIQUE (\"group_id\",\"start_point_name\",\"end_point_name\"))");

		s.execute("CREATE CACHED TABLE \"CongruenceAnalysisPointPairAposteriori\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"y\" DOUBLE NOT NULL, \"x\" DOUBLE NOT NULL, \"z\" DOUBLE NOT NULL, " +
				"\"sigma_y\" DOUBLE NOT NULL, \"sigma_x\" DOUBLE NOT NULL, \"sigma_z\" DOUBLE NOT NULL, " +
				"\"confidence_major_axis\" DOUBLE NOT NULL, \"confidence_middle_axis\" DOUBLE NOT NULL, \"confidence_minor_axis\" DOUBLE NOT NULL, " +
				"\"confidence_alpha\" DOUBLE NOT NULL, \"confidence_beta\" DOUBLE NOT NULL, \"confidence_gamma\" DOUBLE NOT NULL, " +
				"\"confidence_ellipse_major_axis\" DOUBLE NOT NULL, \"confidence_ellipse_minor_axis\" DOUBLE NOT NULL, \"confidence_ellipse_angle\" DOUBLE NOT NULL, " +
				"\"gross_error_y\" DOUBLE NOT NULL, \"gross_error_x\" DOUBLE NOT NULL, \"gross_error_z\" DOUBLE NOT NULL, " +
				"\"minimal_detectable_bias_y\" DOUBLE NOT NULL, \"minimal_detectable_bias_x\" DOUBLE NOT NULL, \"minimal_detectable_bias_z\" DOUBLE NOT NULL, " +
				"\"p_prio\" DOUBLE NOT NULL, \"p_post\" DOUBLE NOT NULL, \"t_prio\" DOUBLE NOT NULL, \"t_post\" DOUBLE NOT NULL, \"significant\" BOOLEAN NOT NULL, " +
				"CONSTRAINT \"CongruenceAnalysisPointPairOnDelete\" FOREIGN KEY(\"id\") REFERENCES \"CongruenceAnalysisPointPairApriori\"(\"id\") ON DELETE CASCADE)");

		s.execute("CREATE CACHED TABLE \"CongruenceAnalysisStrainParameterRestriction\"(" +
				"\"group_id\" INTEGER NOT NULL, \"type\" SMALLINT NOT NULL, \"enable\" BOOLEAN NOT NULL, " +
				"PRIMARY KEY(\"group_id\",\"type\"), " +
				"CONSTRAINT \"CongruenceAnalysisStrainParameterRestrictionOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"CongruenceAnalysisGroup\"(\"id\") ON DELETE CASCADE)");

		s.execute("CREATE CACHED TABLE \"CongruenceAnalysisStrainParameterAposteriori\"(" +
				"\"group_id\" INTEGER NOT NULL, \"type\" SMALLINT NOT NULL, " +
				"\"value\" DOUBLE NOT NULL, \"sigma\" DOUBLE NOT NULL, \"confidence\" DOUBLE NOT NULL, " +
				"\"gross_error\" DOUBLE NOT NULL, \"minimal_detectable_bias\" DOUBLE NOT NULL, " +
				"\"p_prio\" DOUBLE NOT NULL, \"p_post\" DOUBLE NOT NULL, \"t_prio\" DOUBLE NOT NULL, \"t_post\" DOUBLE NOT NULL, \"significant\" BOOLEAN NOT NULL, " +
				"PRIMARY KEY(\"group_id\",\"type\"), " +
				"CONSTRAINT \"CongruenceAnalysisStrainParameterAposterioriOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"CongruenceAnalysisGroup\"(\"id\") ON DELETE CASCADE)");

		// --- Vertical deflection (empty) ---
		s.execute("CREATE CACHED TABLE \"VerticalDeflectionGroup\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"name\" VARCHAR(256) NOT NULL, \"type\" SMALLINT NOT NULL, " +
				"\"enable\" BOOLEAN NOT NULL, \"order\" INTEGER DEFAULT 0 NOT NULL)");

		s.execute("CREATE CACHED TABLE \"VerticalDeflectionGroupUncertainty\"(" +
				"\"group_id\" INTEGER NOT NULL, \"type\" SMALLINT NOT NULL, \"value\" DOUBLE NOT NULL, " +
				"PRIMARY KEY(\"group_id\",\"type\"), " +
				"CONSTRAINT \"VerticalDeflectionUncertaintyOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"VerticalDeflectionGroup\"(\"id\") ON DELETE CASCADE)");

		s.execute("CREATE CACHED TABLE \"VerticalDeflectionApriori\"(" +
				"\"id\" INTEGER GENERATED BY DEFAULT AS IDENTITY(START WITH 0) NOT NULL PRIMARY KEY, " +
				"\"group_id\" INTEGER NOT NULL, \"name\" VARCHAR(256) NOT NULL, " +
				"\"y0\" DOUBLE DEFAULT 0 NOT NULL, \"x0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"sigma_y0\" DOUBLE DEFAULT 0 NOT NULL, \"sigma_x0\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"enable\" BOOLEAN DEFAULT TRUE NOT NULL, " +
				"CONSTRAINT \"VerticalDeflectionOnGroupDelete\" FOREIGN KEY(\"group_id\") REFERENCES \"VerticalDeflectionGroup\"(\"id\") ON DELETE CASCADE, " +
				"CONSTRAINT \"UniqueVerticalDeflectionName\" UNIQUE (\"name\"))");

		s.execute("CREATE CACHED TABLE \"VerticalDeflectionAposteriori\"(" +
				"\"id\" INTEGER NOT NULL PRIMARY KEY, " +
				"\"y\" DOUBLE NOT NULL, \"x\" DOUBLE NOT NULL, " +
				"\"sigma_y0\" DOUBLE NOT NULL, \"sigma_x0\" DOUBLE NOT NULL, " +
				"\"sigma_y\" DOUBLE NOT NULL, \"sigma_x\" DOUBLE NOT NULL, " +
				"\"residual_y\" DOUBLE DEFAULT 0 NOT NULL, \"residual_x\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"confidence_major_axis\" DOUBLE NOT NULL, \"confidence_minor_axis\" DOUBLE NOT NULL, " +
				"\"redundancy_y\" DOUBLE NOT NULL, \"redundancy_x\" DOUBLE NOT NULL, " +
				"\"gross_error_y\" DOUBLE NOT NULL, \"gross_error_x\" DOUBLE NOT NULL, " +
				"\"minimal_detectable_bias_y\" DOUBLE NOT NULL, \"minimal_detectable_bias_x\" DOUBLE NOT NULL, " +
				"\"maximum_tolerable_bias_y\" DOUBLE DEFAULT 0 NOT NULL, \"maximum_tolerable_bias_x\" DOUBLE DEFAULT 0 NOT NULL, " +
				"\"omega\" DOUBLE NOT NULL, \"p_prio\" DOUBLE NOT NULL, \"p_post\" DOUBLE NOT NULL, " +
				"\"t_prio\" DOUBLE NOT NULL, \"t_post\" DOUBLE NOT NULL, \"significant\" BOOLEAN NOT NULL, \"covar_index\" INTEGER NOT NULL, " +
				"CONSTRAINT \"VerticalDeflectionOnDelete\" FOREIGN KEY(\"id\") REFERENCES \"VerticalDeflectionApriori\"(\"id\") ON DELETE CASCADE)");

		// --- Variance, statistics (empty result tables) ---
		s.execute("CREATE CACHED TABLE \"VarianceComponent\"(" +
				"\"type\" SMALLINT NOT NULL PRIMARY KEY, \"redundancy\" DOUBLE NOT NULL, " +
				"\"omega\" DOUBLE NOT NULL, \"sigma2apost\" DOUBLE NOT NULL, " +
				"\"number_of_observations\" INTEGER NOT NULL, " +
				"\"number_of_effective_observations\" INTEGER DEFAULT 0 NOT NULL, " +
				"\"number_of_negative_residuals\" INTEGER DEFAULT 0 NOT NULL)");

		s.execute("CREATE CACHED TABLE \"TestStatistic\"(" +
				"\"d1\" DOUBLE NOT NULL, \"d2\" DOUBLE NOT NULL, " +
				"\"probability_value\" DOUBLE NOT NULL, \"power_of_test\" DOUBLE NOT NULL, " +
				"\"quantile\" DOUBLE NOT NULL, \"non_centrality_parameter\" DOUBLE NOT NULL, \"p_value\" DOUBLE NOT NULL, " +
				"PRIMARY KEY(\"d1\",\"d2\",\"probability_value\",\"power_of_test\"))");

		s.execute("CREATE CACHED TABLE \"PrincipalComponent\"(" +
				"\"index\" INTEGER NOT NULL PRIMARY KEY, \"value\" DOUBLE NOT NULL, \"ratio\" DOUBLE NOT NULL)");

		s.execute("CREATE CACHED TABLE \"BinomialTestStatistic\"(" +
				"\"number_of_trials\" INTEGER NOT NULL PRIMARY KEY, \"success_probability\" DOUBLE NOT NULL, " +
				"\"probability_value\" DOUBLE NOT NULL, \"lower_tail_quantile\" DOUBLE NOT NULL, \"upper_tail_quantile\" DOUBLE NOT NULL)");

		s.execute("CREATE CACHED TABLE \"AverageThreshold\"(" +
				"\"type\" SMALLINT NOT NULL PRIMARY KEY, \"value\" DOUBLE)");
	}

	// -----------------------------------------------------------------------
	// Singleton rows (metadata, defaults)
	// -----------------------------------------------------------------------

	private static void insertSingletonRows(Connection conn) throws Exception {
		Statement s = conn.createStatement();

		// Version: all three types at current version (prevents ANY migration)
		// VersionType: ADJUSTMENT_CORE=1, DATABASE=2, USER_INTERFACE=3
		s.execute("INSERT INTO \"Version\" (\"type\", \"version\") VALUES (1, " + CURRENT_DB_VERSION + ")");
		s.execute("INSERT INTO \"Version\" (\"type\", \"version\") VALUES (2, " + CURRENT_DB_VERSION + ")");
		s.execute("INSERT INTO \"Version\" (\"type\", \"version\") VALUES (3, " + CURRENT_DB_VERSION + ")");

		s.execute("INSERT INTO \"ProjectMetadata\" (\"id\", \"name\", \"operator\", \"description\") " +
				"VALUES (1, 'VPW300 CHIOS Validation', 'CHIOS Stage 10J', " +
				"'VPW300 CHIOS Stage 10J manual validation project')");

		s.execute("INSERT INTO \"AdjustmentDefinition\" (\"id\") VALUES (1)");
		s.execute("INSERT INTO \"TestStatisticDefinition\" (\"id\") VALUES (1)");
		s.execute("INSERT INTO \"RankDefect\" (\"id\") VALUES (1)");
		s.execute("INSERT INTO \"ReductionDefinition\" (\"id\") VALUES (1)");
		s.execute("INSERT INTO \"UnscentedTransformation\" (\"id\") VALUES (1)");
		s.execute("INSERT INTO \"ExportResult\" (\"id\") VALUES (1)");
		s.execute("INSERT INTO \"TableRowHighlightScheme\" (\"id\") VALUES (1)");

		// TableRowHighlightRange: REDUNDANCY=2 [0.3,0.7], P_PRIO_VALUE=4 [0.01,0.05], INFLUENCE=3 [0.001,0.005]
		s.execute("INSERT INTO \"TableRowHighlightRange\" (\"type\", \"left_boundary\", \"right_boundary\") VALUES (2, 0.3, 0.7)");
		s.execute("INSERT INTO \"TableRowHighlightRange\" (\"type\", \"left_boundary\", \"right_boundary\") VALUES (4, 0.01, 0.05)");
		s.execute("INSERT INTO \"TableRowHighlightRange\" (\"type\", \"left_boundary\", \"right_boundary\") VALUES (3, 0.001, 0.005)");

		// TableRowHighlightProperty: EXCELLENT=3 (#bcee68), SATISFACTORY=2 (#ffec8b), INADEQUATE=1 (#ff3030)
		s.execute("INSERT INTO \"TableRowHighlightProperty\" (\"type\", \"red\", \"green\", \"blue\", \"opacity\") VALUES " +
				"(3, 0.7372549019607843, 0.9333333333333333, 0.4078431372549020, 1.0)");
		s.execute("INSERT INTO \"TableRowHighlightProperty\" (\"type\", \"red\", \"green\", \"blue\", \"opacity\") VALUES " +
				"(2, 1.0, 0.9254901960784314, 0.5450980392156862, 1.0)");
		s.execute("INSERT INTO \"TableRowHighlightProperty\" (\"type\", \"red\", \"green\", \"blue\", \"opacity\") VALUES " +
				"(1, 1.0, 0.1882352941176471, 0.1882352941176471, 1.0)");

		// ImportSeparation: ObservationType LEVELING=1..GNSS3D=8, all FALSE by default
		for (int i = 1; i <= 8; i++)
			s.execute("INSERT INTO \"ImportSeparation\" (\"id\", \"separate\") VALUES (" + i + ", FALSE)");

		// AverageThreshold: one row per observation type
		double[] thresholds = {0.001, 0.0003, 0.001, 0.001, 0.0003, 0.001, 0.001, 0.001};
		for (int i = 1; i <= 8; i++)
			s.execute("INSERT INTO \"AverageThreshold\" (\"type\", \"value\") VALUES (" + i + ", " + thresholds[i - 1] + ")");
	}

	// -----------------------------------------------------------------------
	// VPW300 data
	// -----------------------------------------------------------------------

	private static void insertVPW300Data(Connection conn) throws Exception {
		Statement s = conn.createStatement();

		// PointGroup 1: Reference/Stable (type=1=REFERENCE_POINT, dimension=2)
		s.execute("INSERT INTO \"PointGroup\" (\"id\", \"name\", \"type\", \"dimension\", \"enable\", \"order\") " +
				"VALUES (1, 'VPW300 Stable Points', 1, 2, TRUE, 1)");
		// PointGroup 2: New/Dynamic (type=4=NEW_POINT, dimension=2)
		s.execute("INSERT INTO \"PointGroup\" (\"id\", \"name\", \"type\", \"dimension\", \"enable\", \"order\") " +
				"VALUES (2, 'VPW300 Dynamic Points', 4, 2, TRUE, 2)");

		// PointGroupUncertainty — types: COMPONENT_X=20, COMPONENT_Y=21
		for (int gid : new int[]{1, 2}) {
			s.execute("INSERT INTO \"PointGroupUncertainty\" (\"group_id\", \"type\", \"value\") VALUES (" + gid + ", 20, 0.001)");
			s.execute("INSERT INTO \"PointGroupUncertainty\" (\"group_id\", \"type\", \"value\") VALUES (" + gid + ", 21, 0.001)");
		}

		// Stable points — JAG3D: y0=Easting, x0=Northing
		insertPoint(conn, 1, "VPW300-A", "0", EA, NA);
		insertPoint(conn, 1, "VPW300-B", "0", EB, NB);

		// Dynamic points — northing from straight-line model
		double N589 = n(E589);
		double N612 = n(E612);
		insertPoint(conn, 2, "VPW300(4,N,589)", "0", E589, N589);
		insertPoint(conn, 2, "VPW300(4,N,612)", "0", E612, N612);

		// ObservationGroup 1: Directions (type=2=DIRECTION)
		s.execute("INSERT INTO \"ObservationGroup\" (\"id\", \"name\", \"type\", \"enable\", \"order\") " +
				"VALUES (1, 'VPW300 Directions', 2, TRUE, 1)");
		// ObservationGroup 2: Horizontal distances (type=3=HORIZONTAL_DISTANCE)
		s.execute("INSERT INTO \"ObservationGroup\" (\"id\", \"name\", \"type\", \"enable\", \"order\") " +
				"VALUES (2, 'VPW300 Distances', 3, TRUE, 2)");

		// ObservationGroupUncertainty — types: ZERO_POINT_OFFSET=10, SQRT_DIST=11, DIST=12
		for (int gid : new int[]{1, 2}) {
			s.execute("INSERT INTO \"ObservationGroupUncertainty\" (\"group_id\", \"type\", \"value\") VALUES (" + gid + ", 10, 0.0003)");
			s.execute("INSERT INTO \"ObservationGroupUncertainty\" (\"group_id\", \"type\", \"value\") VALUES (" + gid + ", 11, 0.0001)");
			s.execute("INSERT INTO \"ObservationGroupUncertainty\" (\"group_id\", \"type\", \"value\") VALUES (" + gid + ", 12, 0.0)");
		}

		// Orientation parameter for direction group (ParameterType.ORIENTATION=1, enabled=true, value=0)
		s.execute("INSERT INTO \"AdditionalParameterApriori\" (\"group_id\", \"type\", \"value_0\", \"enable\") VALUES (1, 1, 0.0, TRUE)");

		// Directions (8 observations from fixture)
		// from fixture: A→B, A→589, 589→B, 589→612
		insertDir(conn, 1, "VPW300-A",       "VPW300-B",         az(NA, EA, NB, EB));
		insertDir(conn, 1, "VPW300-A",       "VPW300(4,N,589)",  az(NA, EA, N589, E589));
		insertDir(conn, 1, "VPW300(4,N,589)","VPW300-B",         az(N589, E589, NB, EB));
		insertDir(conn, 1, "VPW300(4,N,589)","VPW300(4,N,612)",  az(N589, E589, N612, E612));

		// Distances (4 distances from fixture)
		insertDist(conn, 2, "VPW300-A",        "VPW300-B",          dist(NA, EA, NB, EB));
		insertDist(conn, 2, "VPW300-A",        "VPW300(4,N,589)",   dist(NA, EA, N589, E589));
		insertDist(conn, 2, "VPW300(4,N,589)", "VPW300-B",          dist(N589, E589, NB, EB));
		insertDist(conn, 2, "VPW300(4,N,589)", "VPW300(4,N,612)",   dist(N589, E589, N612, E612));
	}

	private static void insertPoint(Connection conn, int groupId, String name, String code,
			double easting, double northing) throws Exception {
		PreparedStatement ps = conn.prepareStatement(
				"INSERT INTO \"PointApriori\" (\"group_id\", \"name\", \"code\", \"y0\", \"x0\", \"z0\", " +
				"\"sigma_y0\", \"sigma_x0\", \"sigma_z0\", \"enable\") VALUES (?,?,?,?,?,?,?,?,?,?)");
		ps.setInt(1, groupId);
		ps.setString(2, name);
		ps.setString(3, code);
		ps.setDouble(4, easting);
		ps.setDouble(5, northing);
		ps.setDouble(6, 0.0);
		ps.setDouble(7, 0.0);
		ps.setDouble(8, 0.0);
		ps.setDouble(9, 0.0);
		ps.setBoolean(10, true);
		ps.execute();
	}

	private static void insertDir(Connection conn, int groupId, String from, String to, double azimuthRad) throws Exception {
		PreparedStatement ps = conn.prepareStatement(
				"INSERT INTO \"ObservationApriori\" (\"group_id\", \"start_point_name\", \"end_point_name\", " +
				"\"value_0\", \"sigma_0\", \"distance_0\", \"enable\") VALUES (?,?,?,?,?,?,?)");
		ps.setInt(1, groupId);
		ps.setString(2, from);
		ps.setString(3, to);
		ps.setDouble(4, azimuthRad);
		ps.setDouble(5, 0.0003);  // approx 1 mgon sigma
		ps.setDouble(6, 0.0);
		ps.setBoolean(7, true);
		ps.execute();
	}

	private static void insertDist(Connection conn, int groupId, String from, String to, double distM) throws Exception {
		PreparedStatement ps = conn.prepareStatement(
				"INSERT INTO \"ObservationApriori\" (\"group_id\", \"start_point_name\", \"end_point_name\", " +
				"\"value_0\", \"sigma_0\", \"distance_0\", \"enable\") VALUES (?,?,?,?,?,?,?)");
		ps.setInt(1, groupId);
		ps.setString(2, from);
		ps.setString(3, to);
		ps.setDouble(4, distM);
		ps.setDouble(5, 0.003);  // 3 mm sigma
		ps.setDouble(6, distM);
		ps.setBoolean(7, true);
		ps.execute();
	}
}
