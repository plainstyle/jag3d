/***********************************************************************
 * CHIOS Stage 9: end-to-end invalid-input rejection gate.
 *
 * Proves that each CHIOS validation layer rejects malformed input and
 * that no partial result is ever produced when a rejection occurs:
 *
 *   Scenario A — ID parser: malformed CHIOS point IDs are rejected
 *   Scenario B — Adapter: dynamic point with no matching alignment
 *   Scenario C — Adapter: dynamic point with wrong alignment name
 *   Scenario D — Adapter constructor: duplicate alignment names
 *   Scenario E — AlignmentParameters: empty name
 *   Scenario F — AlignmentParameters: zero expansion gap
 *
 * For every scenario that reaches the adapter/factory, the test also
 * verifies that ChiosResultPersistenceService.serialise() is never
 * reached (serialised string stays null after the rejection).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.List;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosEndToEndInvalidSyntaxTest {
	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testScenarioA_malformedIds();
		testScenarioB_noAlignmentForDynamicPoint();
		testScenarioC_wrongAlignmentName();
		testScenarioD_duplicateAlignmentName();
		testScenarioE_emptyAlignmentName();
		testScenarioF_zeroExpansionGap();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS INVALID-INPUT REJECTION GATE OK");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// -----------------------------------------------------------------------
	// Scenario A: ID parser rejects malformed CHIOS point IDs
	// -----------------------------------------------------------------------
	private static void testScenarioA_malformedIds() {
		System.out.println("=== Scenario A: malformed CHIOS point ID parser ===");

		String[] badIds = {
			"VPW300(4,Q,589)",   // invalid side character Q
			"VPW300(4,n,589)",   // lowercase side 'n'
			"VPW300(4,N)",       // missing num field
			"VPW300 4,N,589",    // space instead of parenthesis
			"VPWN(589)",         // compact: no digit before N
			"VPW300X(589)",      // compact: non-N/S letter after digits
			"VPW300n(589)",      // compact: lowercase n
			"",                  // empty string
		};
		for (String bad : badIds) {
			boolean threw = false;
			try {
				ChiosDynamicPointId.parse(bad);
			} catch (IllegalArgumentException e) {
				threw = true;
			}
			checkTrue("parse() rejects: \"" + bad + "\"", threw);
			checkTrue("isValid() false: \"" + bad + "\"",
					!ChiosDynamicPointId.isValid(bad));
		}
	}

	// -----------------------------------------------------------------------
	// Scenario B: adapter rejects dynamic point with no alignment provided
	// -----------------------------------------------------------------------
	private static void testScenarioB_noAlignmentForDynamicPoint() {
		System.out.println("\n=== Scenario B: no alignment provided for dynamic point ===");

		NetworkAdjustment network = minimalDynamicNetwork("VPW300(4,N,589)");
		String serialised = null;
		boolean threw = false;
		try {
			// Empty alignment map → adapter must throw when it finds the dynamic point
			List<ChiosStraightProjectSpec.AlignmentParameters> noAlignments = new ArrayList<>();
			ChiosStraightProjectSpec spec =
					new ChiosReadOnlyNetworkAdapter(noAlignments).inspect(network);
			ChiosStraightProjectFactory.Project project =
					ChiosStraightProjectFactory.createProject(spec);
			project.getNetworkAdjustment().estimateModel();
			ChiosAdjustmentResult result = ChiosResultWriteBackService.collect(
					project, org.applied_geodesy.adjustment.EstimationStateType.ERROR_FREE_ESTIMATION);
			serialised = ChiosResultPersistenceService.serialise(result);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("exception thrown: no alignment", threw);
		checkTrue("no partial result: no alignment", serialised == null);
	}

	// -----------------------------------------------------------------------
	// Scenario C: adapter rejects dynamic point whose alignment is not in map
	// -----------------------------------------------------------------------
	private static void testScenarioC_wrongAlignmentName() {
		System.out.println("\n=== Scenario C: dynamic point with wrong alignment name ===");

		NetworkAdjustment network = minimalDynamicNetwork("VPW300(4,N,589)");
		// Alignment map has "VPW301" but dynamic point needs "VPW300" — mixed data
		ChiosStraightProjectSpec.AlignmentParameters wrongAlignment =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW301",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		String serialised = null;
		boolean threw = false;
		try {
			ChiosStraightProjectSpec spec = ChiosReadOnlyNetworkAdapter.inspect(
					network, wrongAlignment);
			ChiosStraightProjectFactory.Project project =
					ChiosStraightProjectFactory.createProject(spec);
			project.getNetworkAdjustment().estimateModel();
			ChiosAdjustmentResult result = ChiosResultWriteBackService.collect(
					project, org.applied_geodesy.adjustment.EstimationStateType.ERROR_FREE_ESTIMATION);
			serialised = ChiosResultPersistenceService.serialise(result);
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("exception thrown: wrong alignment name", threw);
		checkTrue("no partial result: wrong alignment name", serialised == null);
	}

	// -----------------------------------------------------------------------
	// Scenario D: adapter constructor rejects duplicate alignment names
	// -----------------------------------------------------------------------
	private static void testScenarioD_duplicateAlignmentName() {
		System.out.println("\n=== Scenario D: duplicate alignment name in adapter constructor ===");

		ChiosStraightProjectSpec.AlignmentParameters a1 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		ChiosStraightProjectSpec.AlignmentParameters a2 =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL + 0.01,
						ChiosStraightProjectFactory.VPW300_B_HAT + 1.0);
		List<ChiosStraightProjectSpec.AlignmentParameters> dups = new ArrayList<>();
		dups.add(a1);
		dups.add(a2);

		String serialised = null;
		boolean threw = false;
		try {
			new ChiosReadOnlyNetworkAdapter(dups);
			// If constructor succeeds (it should not), try to proceed
			serialised = "WOULD_NOT_REACH";
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("exception thrown: duplicate alignment name", threw);
		checkTrue("no partial result: duplicate alignment name", serialised == null);
	}

	// -----------------------------------------------------------------------
	// Scenario E: AlignmentParameters rejects empty alignment name
	// -----------------------------------------------------------------------
	private static void testScenarioE_emptyAlignmentName() {
		System.out.println("\n=== Scenario E: AlignmentParameters rejects empty alignment name ===");

		String serialised = null;
		boolean threw = false;
		try {
			new ChiosStraightProjectSpec.AlignmentParameters(
					"",
					ChiosStraightProjectFactory.VPW300_M_AL,
					ChiosStraightProjectFactory.VPW300_B_HAT);
			serialised = "WOULD_NOT_REACH";
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("exception thrown: empty alignment name", threw);
		checkTrue("no partial result: empty alignment name", serialised == null);

		boolean threwNull = false;
		try {
			new ChiosStraightProjectSpec.AlignmentParameters(
					null,
					ChiosStraightProjectFactory.VPW300_M_AL,
					ChiosStraightProjectFactory.VPW300_B_HAT);
		} catch (IllegalArgumentException | NullPointerException e) {
			threwNull = true;
		}
		checkTrue("exception thrown: null alignment name", threwNull);
	}

	// -----------------------------------------------------------------------
	// Scenario F: AlignmentParameters rejects zero expansion gap
	// -----------------------------------------------------------------------
	private static void testScenarioF_zeroExpansionGap() {
		System.out.println("\n=== Scenario F: AlignmentParameters rejects zero expansion gap ===");

		String serialised = null;
		boolean threw = false;
		try {
			new ChiosStraightProjectSpec.AlignmentParameters(
					"VPW300",
					ChiosStraightProjectFactory.VPW300_M_AL,
					ChiosStraightProjectFactory.VPW300_B_HAT,
					0.0,  // fixedPierNum
					0.0); // expansionGap = 0 → must be rejected
			serialised = "WOULD_NOT_REACH";
		} catch (IllegalArgumentException e) {
			threw = true;
		}
		checkTrue("exception thrown: zero expansion gap", threw);
		checkTrue("no partial result: zero expansion gap", serialised == null);
	}

	// -----------------------------------------------------------------------
	// Helper: build a minimal 2-point network (1 stable + 1 dynamic) that is
	// sufficient for the adapter to encounter the dynamic point.
	// Observations: 1 direction + 1 distance (stable → dynamic).
	// Both points have exactly 2 observations → addNewPoint succeeds.
	// -----------------------------------------------------------------------
	private static NetworkAdjustment minimalDynamicNetwork(String dynamicPointName) {
		NetworkAdjustment network = new NetworkAdjustment();
		Point2D stable = new Point2D("VPW300-A",
				ChiosStraightProjectFactory.VPW300_NA,
				ChiosStraightProjectFactory.VPW300_EA);
		Point2D dynamic = new Point2D(dynamicPointName,
				ChiosStraightProjectFactory.northing(266198.000),
				266198.000);
		new Direction(1, stable, dynamic, 0, 0, 0, 0.003, 0);
		new HorizontalDistance(2, stable, dynamic, 0, 0, 0, 0.003, 0);
		network.addNewPoint(stable, null);
		network.addNewPoint(dynamic, null);
		return network;
	}

	private static void checkTrue(String what, boolean value) {
		if (!value) failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}
}
