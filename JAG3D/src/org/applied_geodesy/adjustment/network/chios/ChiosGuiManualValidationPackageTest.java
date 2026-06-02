/***********************************************************************
 * CHIOS Stage 10I gate: GUI manual validation package.
 *
 * Proves:
 * - the VPW300 .chios file exists and can be deserialised through
 *   ChiosProjectConfigurationPersistenceService;
 * - the manual validation README exists at the canonical path;
 * - the README carries every mandatory content element required for
 *   a defensible manual acceptance record.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class ChiosGuiManualValidationPackageTest {

	private static final String CHIOS_RES =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/";
	private static final String CHIOS_CONFIG_REL =
			CHIOS_RES + "VPW300_chios_config.chios";
	private static final String README_REL =
			CHIOS_RES + "manual_validation/README_STAGE10I.md";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		Path configFile = resolve(CHIOS_CONFIG_REL,
				"resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios");
		Path readme = resolve(README_REL,
				"resources/org/applied_geodesy/adjustment/network/chios/manual_validation/README_STAGE10I.md");

		testChiosConfigExistsAndLoads(configFile);
		testReadmeExistsAndContent(readme);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS GUI MANUAL VALIDATION PACKAGE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// -----------------------------------------------------------------------

	private static void testChiosConfigExistsAndLoads(Path configFile) throws Exception {
		System.out.println("=== 1. VPW300 .chios config exists and loads through persistence service ===");
		checkFile("VPW300 .chios config resource exists", configFile);
		if (!Files.isRegularFile(configFile)) {
			System.out.println("  Skipping parse checks — file missing");
			failures += 3;
			return;
		}
		String text = new String(Files.readAllBytes(configFile), StandardCharsets.UTF_8);
		checkTrue("config begins with persistence header",
				text.startsWith(ChiosProjectConfigurationPersistenceService.HEADER));

		ChiosProjectConfiguration config =
				ChiosProjectConfigurationPersistenceService.deserialise(text);
		checkTrue("config deserialised successfully", config != null);
		checkTrue("config has VPW300 alignment", config != null && config.hasAlignment("VPW300"));

		if (config != null) {
			ChiosStraightProjectSpec.AlignmentParameters ap = config.findAlignment("VPW300");
			checkTrue("VPW300 alignment parameters loaded", ap != null);
			if (ap != null)
				checkEquals("alignment name round-trips", ap.getAlignmentName(), "VPW300");
		}
	}

	// -----------------------------------------------------------------------

	private static void testReadmeExistsAndContent(Path readme) throws Exception {
		System.out.println("\n=== 2. Manual validation README exists and contains required content ===");
		checkFile("README_STAGE10I.md exists", readme);
		if (!Files.isRegularFile(readme)) {
			System.out.println("  Skipping content checks — README missing");
			failures += 7;
			return;
		}
		String text = new String(Files.readAllBytes(readme), StandardCharsets.UTF_8);

		checkContains("README contains exact .chios resource path",
				text, "JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios");
		checkContains("README contains GUI launch command",
				text, "bash JAG3D/scripts/run_chios_stage10h_jag3d_gui.sh");
		checkContains("README states JAG3D X = Northing",
				text, "JAG3D X = Northing");
		checkContains("README states JAG3D Y = Easting",
				text, "JAG3D Y = Easting");
		checkContains("README states stable/reference points remain unchanged",
				text, "stable/reference points remain unchanged");
		checkContains("README states ordinary non-CHIOS observations remain unchanged",
				text, "ordinary non-CHIOS observations remain unchanged");
		checkContains("README documents Stage 10J blocker for GUI-loadable project",
				text, "Stage 10J");
	}

	// -----------------------------------------------------------------------

	private static Path resolve(String rootRelative, String jag3dRelative) {
		Path p = Paths.get(rootRelative);
		if (Files.exists(p))
			return p;
		return Paths.get(jag3dRelative);
	}

	private static void checkFile(String label, Path path) {
		boolean ok = Files.isRegularFile(path);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-56s %s%n",
				ok ? "PASS" : "FAIL", label, path.toAbsolutePath().normalize());
	}

	private static void checkTrue(String label, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", label);
	}

	private static void checkEquals(String label, String got, String expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-56s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", label, got, expected);
	}

	private static void checkContains(String label, String text, String expected) {
		boolean ok = text.contains(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-56s contains=%s%n",
				ok ? "PASS" : "FAIL", label, expected);
	}
}
