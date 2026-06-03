/***********************************************************************
 * CHIOS Stage 13C: circular arc workflow safety gate.
 *
 * Proves that circular arc configurations are prevented from being
 * accidentally processed through straight-line-only production
 * adjustment/writeback logic, and that this safety check does not
 * affect the existing straight-line VPW300 workflow in any way.
 *
 *  1. Straight-line VPW300 read-write workflow still succeeds.
 *  2. Straight-line VPW300 GUI preview/writeback path still succeeds.
 *  3. Circular arc configuration loads through the registry.
 *  4. Circular arc projection and chainage still work.
 *  5. Circular arc read-write adjustment workflow is rejected safely.
 *  6. Circular arc GUI writeback workflow is rejected safely.
 *  7. Rejected circular arc workflow produces no raw network mutation.
 *  8. Rejected circular arc workflow produces no result sidecar.
 *  9. No implicit VPW300 fallback is introduced.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.point.Point;

public class ChiosCircularArcWorkflowSafetyTest {

	private static final double ATOL = 1.0e-9;
	private static final double SOLVE_TOL = 1.0e-4;

	// Stage 13A/13B arc fixture.
	private static final double CENTER_E = 1000.0;
	private static final double CENTER_N = 2000.0;
	private static final double RADIUS = 100.0;

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testStraightLineReadWriteWorkflowSucceeds();
		testStraightLineGuiPreviewWritebackSucceeds();
		testCircularArcConfigurationLoadsAndProjects();
		testCapabilityCheckCorrectlyClassifies();
		testCircularArcReadWriteWorkflowRejectedSafely();
		testCircularArcGuiWritebackWorkflowRejectedSafely();
		testRejectedCircularArcProducesNoNetworkMutation();
		testRejectedCircularArcProducesNoResultSidecar();
		testNoImplicitVpw300Fallback();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CIRCULAR ARC WORKFLOW SAFETY GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// --- 1. Straight-line VPW300 read-write workflow still succeeds -------------

	private static void testStraightLineReadWriteWorkflowSucceeds() throws Exception {
		System.out.println("=== 1. Straight-line VPW300 read-write workflow still succeeds ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosStraightProjectSpec.AlignmentParameters alignment = fixture.getAlignment();

		ChiosReadWriteAdapterWorkflowService.Result result =
				ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), alignment);

		checkTrue("straight-line preview converges", result.getAdjustmentResult().isConverged());
		checkTrue("straight-line preview has sidecar", result.getPersistedSidecar() != null
				&& !result.getPersistedSidecar().isEmpty());
		checkTrue("capability check passes for straight-line",
				ChiosAlignmentCapability.supportsLiveAdjustment(alignment));
		checkClose("straight-line bHat near VPW300 truth",
				result.getAdjustmentResult().getGroupResults().get(0).getBHat(),
				ChiosStraightProjectFactory.VPW300_B_HAT, SOLVE_TOL);
	}

	// --- 2. Straight-line VPW300 GUI preview/writeback path still succeeds ------

	private static void testStraightLineGuiPreviewWritebackSucceeds() throws Exception {
		System.out.println("\n=== 2. Straight-line VPW300 GUI preview/writeback path still succeeds ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosStraightProjectSpec.AlignmentParameters alignment = fixture.getAlignment();
		ChiosGuiWorkflowService service = new ChiosGuiWorkflowService();

		ChiosReadWriteAdapterWorkflowService.Result previewResult =
				service.runPreview(fixture.getNetwork(), alignment);
		checkTrue("GUI preview converges", previewResult.getAdjustmentResult().isConverged());
		checkTrue("GUI has pending writeback after preview", service.hasPendingWriteBack());

		service.writeBackPendingResult();
		checkTrue("GUI has no pending writeback after commit", !service.hasPendingWriteBack());
		checkTrue("GUI pending result is null after commit", service.getPendingResult() == null);
	}

	// --- 3. Circular arc configuration loads through the registry ---------------

	private static void testCircularArcConfigurationLoadsAndProjects() {
		System.out.println("\n=== 3. Circular arc configuration loads through the registry ===");

		ChiosAlignmentConfig config = ccwQuarterArcConfig();
		ChiosAlignment alignment = ChiosAlignmentRegistry.create(config);

		checkTrue("registry produced a ChiosCircularArcAlignment",
				alignment instanceof ChiosCircularArcAlignment);
		ChiosCircularArcAlignment arc = (ChiosCircularArcAlignment) alignment;
		checkEquals("arc name", arc.getAlignmentName(), "ARC_CCW");
		checkClose("arc radius", arc.getRadius(), RADIUS);
		checkClose("arc length", arc.getLength(), RADIUS * Math.PI / 2.0);
		checkEquals("arc direction", arc.getDirection(),
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);
	}

	// --- 4. Capability check and circular arc projection/chainage still work ----

	private static void testCapabilityCheckCorrectlyClassifies() {
		System.out.println("\n=== 4. Capability check correctly classifies each alignment type ===");

		ChiosStraightProjectSpec.AlignmentParameters straight =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);

		ChiosCircularArcAlignment arc = ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CCW", CENTER_E, CENTER_N, RADIUS, 0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, Math.PI / 2.0);

		checkTrue("straight-line supportsLiveAdjustment = true",
				ChiosAlignmentCapability.supportsLiveAdjustment(straight));
		checkTrue("circular arc supportsLiveAdjustment = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));

		boolean straightOk = false;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport(straight);
			straightOk = true;
		}
		catch (RuntimeException e) {
			// should not throw
		}
		checkTrue("requireAdjustmentSupport does not throw for straight-line", straightOk);

		boolean arcThrew = false;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport(arc);
		}
		catch (UnsupportedOperationException e) {
			arcThrew = true;
		}
		checkTrue("requireAdjustmentSupport throws UnsupportedOperationException for arc", arcThrew);

		// Verify the exception message names the alignment.
		String message = null;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport(arc);
		}
		catch (UnsupportedOperationException e) {
			message = e.getMessage();
		}
		checkTrue("exception message names alignment", message != null && message.contains("ARC_CCW"));

		// Circular arc projection and chainage still work correctly.
		ChiosAlignmentProjection start = arc.project(CENTER_N, CENTER_E + RADIUS);
		checkClose("arc start chainage", start.getChainage(), 0.0);
		checkClose("arc start projected Easting", start.getProjectedEasting(), CENTER_E + RADIUS);
		double midEasting = CENTER_E + RADIUS / Math.sqrt(2.0);
		double midNorthing = CENTER_N + RADIUS / Math.sqrt(2.0);
		ChiosAlignmentProjection mid = arc.project(midNorthing, midEasting);
		checkClose("arc mid chainage", mid.getChainage(), RADIUS * Math.PI / 4.0);
		checkClose("arc end chainage",
				arc.project(CENTER_N + RADIUS, CENTER_E).getChainage(), RADIUS * Math.PI / 2.0);

		// Collection overload also throws for a list containing a circular arc.
		List<ChiosAlignment> mixed = new ArrayList<ChiosAlignment>();
		mixed.add(straight);
		mixed.add(arc);
		boolean listThrew = false;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport(mixed);
		}
		catch (UnsupportedOperationException e) {
			listThrew = true;
		}
		checkTrue("requireAdjustmentSupport(collection) throws for mixed list", listThrew);

		// A list containing only straight-line alignments passes.
		List<ChiosAlignment> straightOnly = new ArrayList<ChiosAlignment>();
		straightOnly.add(straight);
		boolean straightListOk = false;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport(straightOnly);
			straightListOk = true;
		}
		catch (RuntimeException e) {
			// should not throw
		}
		checkTrue("requireAdjustmentSupport(collection) passes for straight-only list", straightListOk);
	}

	// --- 5. Circular arc read-write adjustment workflow is rejected safely ------

	private static void testCircularArcReadWriteWorkflowRejectedSafely() throws Exception {
		System.out.println("\n=== 5. Circular arc read-write adjustment workflow is rejected safely ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildCcwQuarterArc();

		boolean threw = false;
		boolean unsupportedOpThrown = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		}
		catch (UnsupportedOperationException e) {
			threw = true;
			unsupportedOpThrown = true;
		}
		catch (RuntimeException e) {
			threw = true;
		}
		checkTrue("circular arc read-write preview throws", threw);
		checkTrue("circular arc throws UnsupportedOperationException", unsupportedOpThrown);

		// The same rejection applies to a list form.
		List<ChiosAlignment> arcList = new ArrayList<ChiosAlignment>();
		arcList.add(arc);
		boolean listThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arcList);
		}
		catch (RuntimeException e) {
			listThrew = true;
		}
		checkTrue("circular arc preview (list form) also throws", listThrew);

		// execute() (preview + writeback) also rejects.
		boolean executeThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.execute(fixture.getNetwork(), arc);
		}
		catch (RuntimeException e) {
			executeThrew = true;
		}
		checkTrue("circular arc execute() also throws", executeThrew);
	}

	// --- 6. Circular arc GUI writeback workflow is rejected safely --------------

	private static void testCircularArcGuiWritebackWorkflowRejectedSafely() throws Exception {
		System.out.println("\n=== 6. Circular arc GUI writeback workflow is rejected safely ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildCcwQuarterArc();
		ChiosGuiWorkflowService service = new ChiosGuiWorkflowService();

		// runPreview() must throw.
		boolean previewThrew = false;
		try {
			service.runPreview(fixture.getNetwork(), arc);
		}
		catch (RuntimeException e) {
			previewThrew = true;
		}
		checkTrue("GUI runPreview throws for circular arc", previewThrew);

		// After the failed preview: no pending writeback, getPendingResult is null.
		checkTrue("no pending writeback after failed GUI preview", !service.hasPendingWriteBack());
		checkTrue("getPendingResult is null after failed preview", service.getPendingResult() == null);

		// writeBackPendingResult() must also throw because there is nothing pending.
		boolean writebackThrew = false;
		try {
			service.writeBackPendingResult();
		}
		catch (IllegalStateException e) {
			writebackThrew = true;
		}
		checkTrue("GUI writeBackPendingResult throws after failed preview", writebackThrew);

		// The state is consistent: calling runPreview with arc again still throws.
		boolean secondThrew = false;
		try {
			service.runPreview(fixture.getNetwork(), arc);
		}
		catch (RuntimeException e) {
			secondThrew = true;
		}
		checkTrue("repeated GUI arc preview still throws", secondThrew);
		checkTrue("still no pending writeback after repeated failure", !service.hasPendingWriteBack());
	}

	// --- 7. Rejected circular arc workflow produces no raw network mutation -----

	private static void testRejectedCircularArcProducesNoNetworkMutation() throws Exception {
		System.out.println("\n=== 7. Rejected circular arc workflow produces no raw network mutation ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		Map<Point, double[]> before = snapshot(fixture.getNetwork());

		ChiosCircularArcAlignment arc = buildCcwQuarterArc();

		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		}
		catch (RuntimeException ignored) {
		}

		checkNetworkUnchanged("after rejected preview", fixture.getNetwork(), before);

		// Also verify via execute().
		try {
			ChiosReadWriteAdapterWorkflowService.execute(fixture.getNetwork(), arc);
		}
		catch (RuntimeException ignored) {
		}

		checkNetworkUnchanged("after rejected execute", fixture.getNetwork(), before);

		// And via GUI service.
		ChiosGuiWorkflowService service = new ChiosGuiWorkflowService();
		try {
			service.runPreview(fixture.getNetwork(), arc);
		}
		catch (RuntimeException ignored) {
		}

		checkNetworkUnchanged("after rejected GUI preview", fixture.getNetwork(), before);
	}

	// --- 8. Rejected circular arc workflow produces no result sidecar ----------

	private static void testRejectedCircularArcProducesNoResultSidecar() throws Exception {
		System.out.println("\n=== 8. Rejected circular arc workflow produces no result sidecar ===");

		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		ChiosCircularArcAlignment arc = buildCcwQuarterArc();

		ChiosReadWriteAdapterWorkflowService.Result result = null;
		try {
			result = ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		}
		catch (RuntimeException ignored) {
		}
		checkTrue("preview returns null result for circular arc (no sidecar created)", result == null);

		// GUI service also must produce no pending result.
		ChiosGuiWorkflowService service = new ChiosGuiWorkflowService();
		try {
			service.runPreview(fixture.getNetwork(), arc);
		}
		catch (RuntimeException ignored) {
		}
		checkTrue("GUI service holds no adjustment result for circular arc",
				service.getAdjustmentResult() == null);
		checkTrue("GUI service holds no pending result for circular arc",
				service.getPendingResult() == null);
	}

	// --- 9. No implicit VPW300 fallback is introduced --------------------------

	private static void testNoImplicitVpw300Fallback() {
		System.out.println("\n=== 9. No implicit VPW300 fallback is introduced ===");

		ChiosCircularArcAlignment arc = buildCcwQuarterArc();

		// Capability check with null throws, not silently passes.
		boolean nullThrew = false;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport((ChiosAlignment) null);
		}
		catch (IllegalArgumentException e) {
			nullThrew = true;
		}
		checkTrue("requireAdjustmentSupport(null) throws", nullThrew);

		boolean nullListThrew = false;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport((java.util.Collection<ChiosAlignment>) null);
		}
		catch (IllegalArgumentException e) {
			nullListThrew = true;
		}
		checkTrue("requireAdjustmentSupport(null collection) throws", nullListThrew);

		// supportsLiveAdjustment(null) also throws.
		boolean supportsNullThrew = false;
		try {
			ChiosAlignmentCapability.supportsLiveAdjustment(null);
		}
		catch (IllegalArgumentException e) {
			supportsNullThrew = true;
		}
		checkTrue("supportsLiveAdjustment(null) throws", supportsNullThrew);

		// Circular arc is explicitly rejected, not degraded to straight-line.
		checkTrue("circular arc supportsLiveAdjustment returns false (not silently true)",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
		checkTrue("circular arc is not an instance of AlignmentParameters",
				!((ChiosAlignment) arc instanceof ChiosStraightProjectSpec.AlignmentParameters));

		// A straight-line alignment built from VPW300 constants is accepted.
		ChiosStraightProjectSpec.AlignmentParameters vpw300 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		checkTrue("VPW300 supportsLiveAdjustment remains true",
				ChiosAlignmentCapability.supportsLiveAdjustment(vpw300));
	}

	// --- Helpers ----------------------------------------------------------------

	private static ChiosCircularArcAlignment buildCcwQuarterArc() {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CCW", CENTER_E, CENTER_N, RADIUS, 0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, Math.PI / 2.0);
	}

	private static ChiosAlignmentConfig ccwQuarterArcConfig() {
		return ChiosAlignmentConfig.circularArc(
				"ARC_CCW", CENTER_E, CENTER_N, RADIUS, 0.0, Math.PI / 2.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);
	}

	private static Map<Point, double[]> snapshot(
			org.applied_geodesy.adjustment.network.NetworkAdjustment network) {
		Map<Point, double[]> result = new LinkedHashMap<Point, double[]>();
		for (Point point : readPoints(network))
			result.put(point, new double[] { point.getX(), point.getY(), point.getX0(), point.getY0() });
		return result;
	}

	@SuppressWarnings("unchecked")
	private static java.util.List<Point> readPoints(
			org.applied_geodesy.adjustment.network.NetworkAdjustment network) {
		try {
			java.lang.reflect.Field field =
					org.applied_geodesy.adjustment.network.NetworkAdjustment.class
					.getDeclaredField("allPoints");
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

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkClose(String what, double got, double expected) {
		checkClose(what, got, expected, ATOL);
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Double.isFinite(got) && Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=% .12f expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected == null ? got == null : expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}
}
