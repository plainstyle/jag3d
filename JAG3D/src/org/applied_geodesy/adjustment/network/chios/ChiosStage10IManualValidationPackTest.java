/***********************************************************************
 * CHIOS Stage 10I: manual production validation evidence pack gate.
 *
 * Proves that all four evidence-pack artefacts exist in the repository
 * and that the guide and template contain the content required for a
 * defensible manual acceptance record.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class ChiosStage10IManualValidationPackTest {

	private static final String CHIOS_RES =
			"JAG3D/resources/org/applied_geodesy/adjustment/network/chios/";
	private static final String SCRIPTS =
			"JAG3D/scripts/";

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		Path vpw300Config   = resolve(CHIOS_RES + "VPW300_chios_config.chios",
				"resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios");
		Path guide          = resolve(CHIOS_RES + "stage10i_manual_validation.md",
				"resources/org/applied_geodesy/adjustment/network/chios/stage10i_manual_validation.md");
		Path record         = resolve(CHIOS_RES + "stage10i_validation_record.md",
				"resources/org/applied_geodesy/adjustment/network/chios/stage10i_validation_record.md");
		Path packScript     = resolve(SCRIPTS + "chios_stage10i_manual_validation_pack.sh",
				"scripts/chios_stage10i_manual_validation_pack.sh");

		testArtefactsExist(vpw300Config, guide, record, packScript);
		testGuideContent(guide);
		testEvidenceTemplateContent(record);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS STAGE 10I MANUAL VALIDATION PACK GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// -----------------------------------------------------------------------
	// Section 1 — artefacts exist
	// -----------------------------------------------------------------------

	private static void testArtefactsExist(Path vpw300Config, Path guide,
			Path record, Path packScript) {
		System.out.println("=== 1. Required evidence-pack artefacts exist ===");
		checkFile("VPW300 .chios config resource", vpw300Config);
		checkFile("manual validation guide", guide);
		checkFile("validation record template", record);
		checkFile("manual validation pack helper script", packScript);
	}

	// -----------------------------------------------------------------------
	// Section 2 — guide content
	// -----------------------------------------------------------------------

	private static void testGuideContent(Path guide) throws Exception {
		System.out.println("\n=== 2. Manual validation guide content ===");
		String text = read(guide);

		checkContains("guide mentions preview no-mutation",
				text, "preview does not mutate");
		checkContains("guide mentions confirmed writeback",
				text, "Confirm the writeback");
		checkContains("guide mentions JAG3D X = Northing",
				text, "JAG3D X = Northing");
		checkContains("guide mentions JAG3D Y = Easting",
				text, "JAG3D Y = Easting");
		checkContains("guide mentions stable/reference points remain unchanged",
				text, "stable/reference points remain unchanged");
		checkContains("guide mentions save step",
				text, "save");
		checkContains("guide mentions close step",
				text, "close");
		checkContains("guide mentions reopen step",
				text, "reopen");
	}

	// -----------------------------------------------------------------------
	// Section 3 — evidence template fields
	// -----------------------------------------------------------------------

	private static void testEvidenceTemplateContent(Path record) throws Exception {
		System.out.println("\n=== 3. Validation record template fields ===");
		String text = read(record);

		checkContains("template has Branch field",
				text, "Branch");
		checkContains("template has Commit hash field",
				text, "Commit hash");
		checkContains("template has Tag field",
				text, "Tag");
		checkContains("template has gate output file path field",
				text, "Gate output file path");
		checkContains("template has baseline coordinates section",
				text, "Baseline Dynamic Point Coordinates");
		checkContains("template has post-preview coordinates section",
				text, "Post-Preview Dynamic Point Coordinates");
		checkContains("template has post-writeback coordinates section",
				text, "Post-Writeback Dynamic Point Coordinates");
		checkContains("template has post-reopen coordinates section",
				text, "Post-Reopen Dynamic Point Coordinates");
		checkContains("template has Screenshots field",
				text, "Screenshots");
		checkContains("template has Defects field",
				text, "Defects");
		checkContains("template has pass/fail decision field",
				text, "Pass/Fail");
	}

	// -----------------------------------------------------------------------
	// Helpers
	// -----------------------------------------------------------------------

	private static Path resolve(String rootRelative, String jag3dRelative) {
		Path p = Paths.get(rootRelative);
		if (Files.exists(p))
			return p;
		return Paths.get(jag3dRelative);
	}

	private static String read(Path path) throws Exception {
		return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
	}

	private static void checkFile(String label, Path path) {
		boolean ok = Files.isRegularFile(path);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-52s %s%n",
				ok ? "PASS" : "FAIL", label, path.toAbsolutePath().normalize());
	}

	private static void checkContains(String label, String text, String expected) {
		boolean ok = text.contains(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-52s contains=%s%n",
				ok ? "PASS" : "FAIL", label, expected);
	}
}
