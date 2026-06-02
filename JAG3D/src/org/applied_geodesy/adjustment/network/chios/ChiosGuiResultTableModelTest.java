/***********************************************************************
 * CHIOS Stage 10C: read-only GUI result table model gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ChiosGuiResultTableModelTest {
	private static final double ATOL = 1.0e-12;
	private static final double B_HAT = 12640.75;
	private static final double ORIGINAL_E_589 = 266198.125;
	private static final double ORIGINAL_N_589 = 295849.875;
	private static final double ADJUSTED_E_589 = 266199.500;
	private static final double ADJUSTED_N_589 = 295852.250;
	private static int failures = 0;

	public static void main(String[] args) {
		testPersistedRows();
		testMissingResults();
		testMalformedResults();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS GUI RESULT TABLE MODEL GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testPersistedRows() {
		System.out.println("=== Persisted CHIOS results -> display rows ===");
		String persisted = ChiosResultPersistenceService.serialise(fixtureResult());
		checkTrue("persisted result contains original Easting", persisted.contains("originalEasting="));
		checkTrue("persisted result contains original Northing", persisted.contains("originalNorthing="));

		ChiosGuiResultTableModel model = ChiosGuiResultTableModel.fromPersistedText(persisted);
		checkEquals("model state", model.getState(), ChiosGuiResultTableModel.State.READY);
		checkInt("row count", model.getRows().size(), 2);
		checkEquals("model convention label", model.getConventionLabel(), ChiosGuiResultTableModel.CONVENTION_LABEL);

		ChiosGuiResultTableModel.Row row = model.getRows().get(0);
		checkEquals("point id", row.getPointId(), "VPW300(4,N,589)");
		checkEquals("dynamic group id", row.getDynamicGroupId(), "VPW300");
		checkExact("chainage", row.getChainage(), 589.0);

		System.out.println("\n=== Easting/Northing display order guard ===");
		checkExact("original Easting is not swapped", row.getOriginalEasting(), ORIGINAL_E_589);
		checkExact("original Northing is not swapped", row.getOriginalNorthing(), ORIGINAL_N_589);
		checkExact("adjusted Easting is not swapped", row.getAdjustedEasting(), ADJUSTED_E_589);
		checkExact("adjusted Northing is not swapped", row.getAdjustedNorthing(), ADJUSTED_N_589);
		checkExact("delta Easting", row.getDeltaEasting(), ADJUSTED_E_589 - ORIGINAL_E_589);
		checkExact("delta Northing", row.getDeltaNorthing(), ADJUSTED_N_589 - ORIGINAL_N_589);
		checkApart("original E and N remain distinguishable",
				row.getOriginalEasting(), row.getOriginalNorthing(), 1000.0);
		checkApart("adjusted E and N remain distinguishable",
				row.getAdjustedEasting(), row.getAdjustedNorthing(), 1000.0);

		System.out.println("\n=== Movement, bHat, and convention ===");
		double expectedMovement = Math.hypot(
				ADJUSTED_E_589 - ORIGINAL_E_589,
				ADJUSTED_N_589 - ORIGINAL_N_589);
		checkClose("movement", row.getMovement().doubleValue(), expectedMovement, ATOL);
		checkExact("shared bHat / intercept", row.getSharedBHatIntercept(), B_HAT);
		checkTrue("VPW300 convention flag", row.isVpw300Convention());
		checkEquals("row convention label", row.getConventionLabel(), ChiosGuiResultTableModel.CONVENTION_LABEL);
	}

	private static void testMissingResults() {
		System.out.println("\n=== Missing CHIOS result -> empty display model ===");
		ChiosGuiResultTableModel nullText = ChiosGuiResultTableModel.fromPersistedText(null);
		checkEquals("null text state", nullText.getState(), ChiosGuiResultTableModel.State.EMPTY);
		checkInt("null text row count", nullText.getRows().size(), 0);
		checkEquals("null text message", nullText.getMessage(), ChiosGuiResultTableModel.EMPTY_MESSAGE);

		ChiosGuiResultTableModel blankText = ChiosGuiResultTableModel.fromPersistedText(" \n ");
		checkEquals("blank text state", blankText.getState(), ChiosGuiResultTableModel.State.EMPTY);
		checkInt("blank text row count", blankText.getRows().size(), 0);

		ChiosAdjustmentResult emptyResult = new ChiosAdjustmentResult(true, 0.0,
				Collections.<ChiosGroupResult>emptyList());
		ChiosGuiResultTableModel emptyModel = ChiosGuiResultTableModel.fromResult(emptyResult);
		checkEquals("empty result state", emptyModel.getState(), ChiosGuiResultTableModel.State.EMPTY);
		checkInt("empty result row count", emptyModel.getRows().size(), 0);

		ChiosGuiResultTableModel staleModel = ChiosGuiResultTableModel.stale();
		checkEquals("stale model state", staleModel.getState(), ChiosGuiResultTableModel.State.STALE);
		checkTrue("stale model message", staleModel.getMessage().contains("Run CHIOS preview again"));

		ChiosGuiResultTableModel committedModel = ChiosGuiResultTableModel.committed(
				ChiosGuiResultTableModel.fromResult(fixtureResult()).getRows());
		checkEquals("committed model state", committedModel.getState(), ChiosGuiResultTableModel.State.COMMITTED);
		checkInt("committed model keeps rows", committedModel.getRows().size(), 2);
	}

	private static void testMalformedResults() {
		System.out.println("\n=== Malformed CHIOS result -> safe error display model ===");
		String malformed = ChiosResultPersistenceService.HEADER +
				"\nconverged=true\nmaxAbsDx=not-a-number\n";
		ChiosGuiResultTableModel model = ChiosGuiResultTableModel.fromPersistedText(malformed);
		checkEquals("malformed state", model.getState(), ChiosGuiResultTableModel.State.ERROR);
		checkInt("malformed row count", model.getRows().size(), 0);
		checkTrue("malformed message", model.getMessage().startsWith(ChiosGuiResultTableModel.ERROR_MESSAGE));
	}

	private static ChiosAdjustmentResult fixtureResult() {
		List<ChiosPointResult> points = new ArrayList<ChiosPointResult>();
		points.add(new ChiosPointResult(
				"VPW300(4,N,589)",
				"VPW300",
				589.0,
				ORIGINAL_E_589,
				ORIGINAL_N_589,
				ADJUSTED_E_589,
				ADJUSTED_N_589,
				0.0025,
				true));
		points.add(new ChiosPointResult(
				"VPW300(4,N,612)",
				"VPW300",
				612.0,
				266030.875,
				296106.625,
				266031.125,
				296107.875,
				0.0035,
				true));

		List<ChiosGroupResult> groups = new ArrayList<ChiosGroupResult>();
		groups.add(new ChiosGroupResult("VPW300", B_HAT, 0.004, 8, points, true));
		return new ChiosAdjustmentResult(true, 1.0e-8, groups);
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		boolean ok = expected.equals(got);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-45s got=%s expected=%s%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-45s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-45s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-45s got=% .12f expected=% .12f tol=% .1e%n",
				ok ? "PASS" : "FAIL", what, got, expected, tolerance);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-45s |delta|=%.3f%n", ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}
}
