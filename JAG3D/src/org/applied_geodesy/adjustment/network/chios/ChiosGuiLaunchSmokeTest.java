/***********************************************************************
 * CHIOS Stage 10E: GUI launch smoke gate.
 *
 * Tests real launchable GUI wiring that is NOT covered by Stage 10D:
 *   1. MenuItemType carries CHIOS_PREVIEW and CHIOS_WRITE_BACK entries.
 *   2. ChiosGuiWorkflowController.getInstance() is identity-stable
 *      (the same singleton that MenuEventHandler dispatches to).
 *   3. defaultVPW300Alignment() returns the expected VPW300 name.
 *   4. writeBackPendingResult() guard: calling without a prior preview
 *      throws IllegalStateException — exactly what protects the live
 *      menu item before the user runs preview.
 *   5. VPW300 fixture preview via service: the real vpw300_fixture.csv
 *      resource produces a READY result model with correct convention label.
 *   6. VPW300 fixture writeback convention: every point result satisfies
 *      derivedNorthing == northing(adjustedEasting), confirming that the
 *      convention JAG3D X = Northing, JAG3D Y = Easting holds on the
 *      real fixture data after an explicit writeback.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.jag3d.ui.chios.ChiosGuiWorkflowController;

public class ChiosGuiLaunchSmokeTest {
	private static final double ATOL = 1.0e-6;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testMenuItemTypesPresent();
		testSingletonIdentity();
		testDefaultAlignmentName();
		testWriteBackGuardWithoutPreview();
		testFixturePreviewViaService();
		testFixtureWriteBackConvention();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS GUI LAUNCH SMOKE GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testMenuItemTypesPresent() throws Exception {
		System.out.println("=== MenuItemType has CHIOS_PREVIEW and CHIOS_WRITE_BACK ===");
		// MenuItemType is package-private; use reflection to verify wiring from this package.
		Class<?> menuItemTypeClass = Class.forName("org.applied_geodesy.jag3d.ui.menu.MenuItemType");
		boolean hasPreview = false;
		boolean hasWriteBack = false;
		for (Object constant : menuItemTypeClass.getEnumConstants()) {
			String name = ((Enum<?>) constant).name();
			if ("CHIOS_PREVIEW".equals(name))   hasPreview   = true;
			if ("CHIOS_WRITE_BACK".equals(name)) hasWriteBack = true;
		}
		checkTrue("MenuItemType.CHIOS_PREVIEW present in enum",   hasPreview);
		checkTrue("MenuItemType.CHIOS_WRITE_BACK present in enum", hasWriteBack);
	}

	private static void testSingletonIdentity() {
		System.out.println("\n=== getInstance() is identity-stable ===");
		ChiosGuiWorkflowController first  = ChiosGuiWorkflowController.getInstance();
		ChiosGuiWorkflowController second = ChiosGuiWorkflowController.getInstance();
		checkNotNull("singleton is not null", first);
		checkTrue("getInstance() returns same object on repeated calls", first == second);
	}

	private static void testDefaultAlignmentName() {
		System.out.println("\n=== defaultVPW300Alignment() returns alignment named VPW300 ===");
		ChiosStraightProjectSpec.AlignmentParameters alignment =
				ChiosGuiWorkflowController.defaultVPW300Alignment();
		checkNotNull("defaultVPW300Alignment() is not null", alignment);
		checkEquals("alignment name", alignment.getAlignmentName(), "VPW300");
	}

	private static void testWriteBackGuardWithoutPreview() {
		System.out.println("\n=== writeBackPendingResult() without prior preview throws ===");
		ChiosGuiWorkflowService svc = new ChiosGuiWorkflowService();
		checkFalse("fresh service has no pending writeback", svc.hasPendingWriteBack());
		boolean threw = false;
		try {
			svc.writeBackPendingResult();
		} catch (IllegalStateException e) {
			threw = true;
		}
		checkTrue("writeBackPendingResult() without preview raises IllegalStateException", threw);
		checkFalse("still no pending writeback after guard trip", svc.hasPendingWriteBack());
	}

	private static void testFixturePreviewViaService() throws Exception {
		System.out.println("\n=== VPW300 fixture preview: result model is READY ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosGuiWorkflowService svc = new ChiosGuiWorkflowService();
		ChiosReadWriteAdapterWorkflowService.Result preview =
				svc.runPreview(fixture.getNetwork(), fixture.getAlignment());

		checkNotNull("fixture preview result is not null", preview);
		checkTrue("fixture preview pending writeback set", svc.hasPendingWriteBack());

		ChiosGuiResultTableModel model = svc.getResultModel();
		checkEquals("fixture model state is READY",
				model.getState(), ChiosGuiResultTableModel.State.READY);
		checkTrue("fixture model has at least one row", model.getRows().size() >= 1);
		checkEquals("fixture model convention label",
				model.getConventionLabel(), ChiosGuiResultTableModel.CONVENTION_LABEL);
	}

	private static void testFixtureWriteBackConvention() throws Exception {
		System.out.println("\n=== VPW300 fixture writeback: derivedNorthing == northing(adjustedEasting) ===");
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosGuiWorkflowService svc = new ChiosGuiWorkflowService();
		ChiosReadWriteAdapterWorkflowService.Result preview =
				svc.runPreview(fixture.getNetwork(), fixture.getAlignment());
		svc.writeBackPendingResult();
		checkFalse("pending preview is consumed after writeback",
				svc.hasPendingWriteBack());
		checkEquals("result model is committed after writeback",
				svc.getResultModel().getState(), ChiosGuiResultTableModel.State.COMMITTED);

		ChiosAdjustmentResult result = preview.getAdjustmentResult();
		checkTrue("adjustment result has at least one point", result.getAllPointResults().size() >= 1);
		for (ChiosPointResult pr : result.getAllPointResults()) {
			double expectedNorthing = ChiosStraightProjectFactory.northing(pr.getAdjustedEasting());
			checkClose(pr.getPointName() + " derivedNorthing == northing(adjustedEasting)",
					pr.getDerivedNorthing(), expectedNorthing, ATOL);
		}
	}

	private static void checkNotNull(String what, Object value) {
		boolean ok = value != null;
		if (!ok) failures++;
		System.out.printf("  [%s] %s%n", ok ? "PASS" : "FAIL", what);
	}

	private static void checkTrue(String what, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkFalse(String what, boolean value) {
		checkTrue(what, !value);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok) failures++;
		System.out.printf("  [%s] %-62s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok) failures++;
		System.out.printf("  [%s] %-62s got=% .9f expected=% .9f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}
}
