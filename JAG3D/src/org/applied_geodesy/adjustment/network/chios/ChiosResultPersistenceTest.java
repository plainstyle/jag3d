/***********************************************************************
 * CHIOS Stage 8: result persistence gate.
 *
 * Verifies that ChiosResultPersistenceService can serialise and
 * deserialise a ChiosAdjustmentResult with:
 *   - no numerical drift (exact Double.toString / Double.parseDouble
 *     round-trip for all double fields)
 *   - correct boolean and integer fields
 *   - all group and point records preserved in order
 *   - VPW300 E/N convention: serialised Easting is not Northing
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;

public class ChiosResultPersistenceTest {
	private static final double ATOL = 0.0;
	private static final double E589 = 266198.000;
	private static final double E612 = 266030.000;
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		ChiosStraightProjectFactory.Project project = ChiosStraightProjectFactory.createVPW300Project();
		NetworkAdjustment network = project.getNetworkAdjustment();
		network.setMaximalNumberOfIterations(20);

		System.out.println("=== Solve VPW300 factory project ===");
		EstimationStateType state = network.estimateModel();
		checkEquals("estimateModel converged", state, EstimationStateType.ERROR_FREE_ESTIMATION);

		ChiosAdjustmentResult original = ChiosResultWriteBackService.collect(project, state);

		System.out.println("\n=== Serialise result ===");
		String serialised = ChiosResultPersistenceService.serialise(original);
		checkTrue("serialised starts with header", serialised.startsWith(ChiosResultPersistenceService.HEADER));
		checkTrue("serialised is non-empty", serialised.length() > 0);
		System.out.println("  Serialised length: " + serialised.length() + " chars");

		System.out.println("\n=== Deserialise result ===");
		ChiosAdjustmentResult restored = ChiosResultPersistenceService.deserialise(serialised);
		checkTrue("deserialised is not null", restored != null);

		System.out.println("\n=== Top-level fields round-trip ===");
		checkEquals("converged", restored.isConverged(), original.isConverged());
		checkExact("maxAbsDx", restored.getMaxAbsDx(), original.getMaxAbsDx());
		checkInt("group count", restored.getGroupResults().size(), original.getGroupResults().size());

		System.out.println("\n=== Group fields round-trip ===");
		checkInt("group count", restored.getGroupResults().size(), 1);
		ChiosGroupResult origGroup = original.getGroupResults().get(0);
		ChiosGroupResult restGroup = restored.getGroupResults().get(0);

		checkEquals("groupName", restGroup.getGroupName(), origGroup.getGroupName());
		checkExact("bHat", restGroup.getBHat(), origGroup.getBHat());
		checkExact("sigmaBHat", restGroup.getSigmaBHat(), origGroup.getSigmaBHat());
		checkInt("sourceObservationCount", restGroup.getSourceObservationCount(), origGroup.getSourceObservationCount());
		checkEquals("group converged", restGroup.isConverged(), origGroup.isConverged());
		checkInt("point count", restGroup.getPointResults().size(), origGroup.getPointResults().size());

		System.out.println("\n=== Point fields round-trip ===");
		checkInt("total point count", restored.getAllPointResults().size(), 2);

		for (int i = 0; i < origGroup.getPointResults().size(); i++) {
			ChiosPointResult origPt = origGroup.getPointResults().get(i);
			ChiosPointResult restPt = restGroup.getPointResults().get(i);
			String tag = origPt.getPointName();
			checkEquals(tag + " pointName", restPt.getPointName(), origPt.getPointName());
			checkEquals(tag + " groupName", restPt.getGroupName(), origPt.getGroupName());
			checkExact(tag + " chainage", restPt.getChainage(), origPt.getChainage());
			checkExact(tag + " adjustedEasting", restPt.getAdjustedEasting(), origPt.getAdjustedEasting());
			checkExact(tag + " derivedNorthing", restPt.getDerivedNorthing(), origPt.getDerivedNorthing());
			checkExact(tag + " sigmaEasting", restPt.getSigmaEasting(), origPt.getSigmaEasting());
			checkEquals(tag + " converged", restPt.isConverged(), origPt.isConverged());
		}

		System.out.println("\n=== VPW300 E/N convention: persisted Easting != Northing ===");
		ChiosPointResult pt589 = findPoint(restored, "VPW300(4,N,589)");
		ChiosPointResult pt612 = findPoint(restored, "VPW300(4,N,612)");
		checkTrue("pt589 found", pt589 != null);
		checkTrue("pt612 found", pt612 != null);
		checkClose("pt589 adjustedEasting near truth", pt589.getAdjustedEasting(), E589, 1.0e-4);
		checkClose("pt612 adjustedEasting near truth", pt612.getAdjustedEasting(), E612, 1.0e-4);
		checkApart("pt589 Easting != Northing (swapped E/N detectable)",
				pt589.getAdjustedEasting(), pt589.getDerivedNorthing(), 1.0);
		checkApart("pt612 Easting != Northing (swapped E/N detectable)",
				pt612.getAdjustedEasting(), pt612.getDerivedNorthing(), 1.0);

		System.out.println("\n=== Re-serialise and compare text ===");
		String reserialised = ChiosResultPersistenceService.serialise(restored);
		checkEquals("re-serialised text is identical", reserialised, serialised);

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS RESULT PERSISTENCE OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static ChiosPointResult findPoint(ChiosAdjustmentResult result, String name) {
		for (ChiosPointResult pr : result.getAllPointResults())
			if (name.equals(pr.getPointName()))
				return pr;
		return null;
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
		System.out.printf("  [%s] %-56s got=%s expected=%s%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkInt(String what, int got, int expected) {
		boolean ok = got == expected;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-56s got=%d expected=%d%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkExact(String what, double got, double expected) {
		boolean ok = Double.doubleToLongBits(got) == Double.doubleToLongBits(expected);
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-56s got=%s expected=%s%n",
				ok ? "PASS" : "FAIL", what, Double.toString(got), Double.toString(expected));
	}

	private static void checkClose(String what, double got, double expected, double tolerance) {
		boolean ok = Math.abs(got - expected) <= tolerance;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-56s got=% .6f expected=% .6f%n", ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static void checkApart(String what, double a, double b, double minGap) {
		boolean ok = Math.abs(a - b) >= minGap;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-56s |delta|=%.3f%n", ok ? "PASS" : "FAIL", what, Math.abs(a - b));
	}
}
