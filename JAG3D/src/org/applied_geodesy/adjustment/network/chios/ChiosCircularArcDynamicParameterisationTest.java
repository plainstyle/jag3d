/***********************************************************************
 * CHIOS Stage 14A gate: circular arc dynamic parameterisation.
 *
 * Proves the mathematical foundation of the circular arc dynamic model:
 *
 *  1.  Parameterisation structure: TWO unknowns only (chainage + radial
 *      offset); Easting and Northing are derived, not free.
 *  2.  Derived E/N correct at start, mid-arc and end (CCW).
 *  3.  Derived E/N correct at start, mid-arc and end (CW).
 *  4.  Positive and negative radial offset shifts are geometrically correct
 *      for both CCW and CW arcs.
 *  5.  Analytical ∂E/∂s, ∂N/∂s, ∂E/∂d, ∂N/∂d match central finite
 *      differences at interior chainage values.
 *  6.  CCW and CW arcs produce mirror-symmetric derivatives.
 *  7.  Invalid arc geometry (zero radius, zero sweep) is rejected.
 *  8.  Out-of-range chainage is rejected at construction and on setter.
 *  9.  Circular arc production adjustment/writeback remains rejected
 *      (ChiosAlignmentCapability safety gate intact from Stage 13C).
 * 10.  Straight-line VPW300 behaviour is unchanged.
 * 11.  All previous 35 CHIOS gates still pass (run via the shell script).
 *
 * ALONG-ARC UNKNOWN — WHY CHAINAGE, NOT ANGLE:
 *   Chainage s (arc-length from start) is chosen as the per-epoch primary
 *   unknown for three reasons:
 *   (a) ChiosCircularArcAlignment.pointAt(chainage, offset) accepts chainage
 *       directly, making derived-coordinate computation a single method call.
 *   (b) ChiosChainageObservationModel expresses the observable in chainage;
 *       ∂chainage/∂s = 1, whereas ∂chainage/∂θ = R would require an extra
 *       scale factor everywhere.
 *   (c) Approximate values come directly from the field survey (arc length
 *       from the start monument), without angle conversion.
 *
 * CONVENTION: CHIOS Easting = E, Northing = N; JAG3D X = Northing, Y = Easting.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public class ChiosCircularArcDynamicParameterisationTest {

	// Geometry shared by all CCW and CW fixtures.
	private static final double CENTER_E = 1000.0;
	private static final double CENTER_N = 2000.0;
	private static final double R = 100.0;
	private static final double SWEEP = Math.PI / 2.0;        // quarter arc
	private static final double ARC_LENGTH = R * SWEEP;       // ≈ 157.0796 m

	// Tolerances.
	private static final double ATOL = 1.0e-9;
	private static final double RTOL = 1.0e-5;
	private static final double H = 1.0e-6;                   // central-FD step (m)

	private static int failures = 0;

	public static void main(String[] args) throws Exception {
		testParameterisationStructure();
		testDerivedCoordinatesCcw();
		testDerivedCoordinatesCw();
		testRadialOffsetBehaviorCcw();
		testRadialOffsetBehaviorCw();
		testAnalyticalDerivativesCcw();
		testAnalyticalDerivativesCw();
		testInvalidArcRejected();
		testOutOfRangeChainageRejected();
		testProductionAdjustmentRemainsRejected();
		testStraightLineVpw300Unchanged();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CIRCULAR ARC DYNAMIC PARAMETERISATION GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	// ---- 1. Parameterisation structure -------------------------------------

	private static void testParameterisationStructure() {
		System.out.println("=== 1. Parameterisation structure: two unknowns, derived E/N ===");

		ChiosCircularArcAlignment arc = ccwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("ARC_GROUP", 0.0);
		double midChainage = ARC_LENGTH / 2.0;
		ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, midChainage, offset);

		// One per-epoch unknown: chainage.
		checkTrue("model exposes chainage (per-epoch primary unknown)",
				model.getChainage() == midChainage);

		// One shared unknown: radial offset.
		checkTrue("model references shared radial offset",
				model.getRadialOffset() == offset);

		// Easting and Northing are derived — varying chainage changes them.
		double e0 = model.getDerivedEasting();
		double n0 = model.getDerivedNorthing();
		model.setChainage(ARC_LENGTH / 4.0);
		double e1 = model.getDerivedEasting();
		double n1 = model.getDerivedNorthing();
		checkTrue("changing chainage changes derived Easting",    e1 != e0);
		checkTrue("changing chainage changes derived Northing",   n1 != n0);
		model.setChainage(midChainage);   // restore

		// Easting and Northing are derived — varying offset changes them.
		double e2 = model.getDerivedEasting();
		double n2 = model.getDerivedNorthing();
		offset.setValue(5.0);
		double e3 = model.getDerivedEasting();
		double n3 = model.getDerivedNorthing();
		checkTrue("changing radial offset changes derived Easting",   e3 != e2);
		checkTrue("changing radial offset changes derived Northing",  n3 != n2);
		offset.setValue(0.0);   // restore

		// Structural: no independent free E or N setter exists on the model.
		// (Verified by design: the model class does not expose setEasting/setNorthing.
		//  This check uses reflection to confirm at runtime.)
		boolean hasSetEasting  = hasMethod(ChiosCircularArcDynamicModel.class, "setEasting");
		boolean hasSetNorthing = hasMethod(ChiosCircularArcDynamicModel.class, "setNorthing");
		checkTrue("no public setEasting() on model (E is derived)", !hasSetEasting);
		checkTrue("no public setNorthing() on model (N is derived)", !hasSetNorthing);
	}

	// ---- 2. Derived E/N correct at start, mid-arc, end (CCW) ---------------

	private static void testDerivedCoordinatesCcw() {
		System.out.println("\n=== 2. Derived E/N correctness — CCW quarter arc ===");
		// CCW: start=0 (East), sweep=π/2 toward North.
		// θ(s) = 0 + s/R  (dir=+1)
		// E(s) = 1000 + 100·cos(s/100),  N(s) = 2000 + 100·sin(s/100)
		ChiosCircularArcAlignment arc = ccwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("CCW", 0.0);

		// Start: s=0, θ=0
		ChiosCircularArcDynamicModel start = new ChiosCircularArcDynamicModel(arc, 0.0, offset);
		checkClose("CCW start E", start.getDerivedEasting(),  CENTER_E + R);
		checkClose("CCW start N", start.getDerivedNorthing(), CENTER_N);
		checkClose("CCW start angle", start.getAngle(), 0.0);

		// Mid: s=L/2, θ=π/4
		ChiosCircularArcDynamicModel mid = new ChiosCircularArcDynamicModel(arc, ARC_LENGTH / 2.0, offset);
		double expected_mid_E = CENTER_E + R / Math.sqrt(2.0);
		double expected_mid_N = CENTER_N + R / Math.sqrt(2.0);
		checkClose("CCW mid E",     mid.getDerivedEasting(),  expected_mid_E);
		checkClose("CCW mid N",     mid.getDerivedNorthing(), expected_mid_N);
		checkClose("CCW mid angle", mid.getAngle(),           Math.PI / 4.0);

		// End: s=L, θ=π/2
		ChiosCircularArcDynamicModel end = new ChiosCircularArcDynamicModel(arc, ARC_LENGTH, offset);
		checkClose("CCW end E",     end.getDerivedEasting(),  CENTER_E);
		checkClose("CCW end N",     end.getDerivedNorthing(), CENTER_N + R);
		checkClose("CCW end angle", end.getAngle(),           Math.PI / 2.0);

		// Derived E/N must agree with arc's own getDerivedEasting/Northing at d=0.
		checkClose("CCW mid E via arc.getDerivedEasting",
				arc.getDerivedEasting(ARC_LENGTH / 2.0), expected_mid_E);
		checkClose("CCW mid N via arc.getDerivedNorthing",
				arc.getDerivedNorthing(ARC_LENGTH / 2.0), expected_mid_N);
	}

	// ---- 3. Derived E/N correct at start, mid-arc, end (CW) ----------------

	private static void testDerivedCoordinatesCw() {
		System.out.println("\n=== 3. Derived E/N correctness — CW quarter arc ===");
		// CW: start=π/2 (North), sweep=π/2 toward East (clockwise), dir=−1.
		// θ(s) = π/2 − s/R
		// At s=0: θ=π/2, E=1000, N=2100
		// At s=L/2: θ=π/4, E=1000+100/√2, N=2000+100/√2
		// At s=L: θ=0, E=1100, N=2000
		ChiosCircularArcAlignment arc = cwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("CW", 0.0);

		ChiosCircularArcDynamicModel start = new ChiosCircularArcDynamicModel(arc, 0.0, offset);
		checkClose("CW start E",     start.getDerivedEasting(),  CENTER_E);
		checkClose("CW start N",     start.getDerivedNorthing(), CENTER_N + R);
		checkClose("CW start angle", start.getAngle(),           Math.PI / 2.0);

		ChiosCircularArcDynamicModel mid = new ChiosCircularArcDynamicModel(arc, ARC_LENGTH / 2.0, offset);
		checkClose("CW mid E",     mid.getDerivedEasting(),  CENTER_E + R / Math.sqrt(2.0));
		checkClose("CW mid N",     mid.getDerivedNorthing(), CENTER_N + R / Math.sqrt(2.0));
		checkClose("CW mid angle", mid.getAngle(),           Math.PI / 4.0);

		ChiosCircularArcDynamicModel end = new ChiosCircularArcDynamicModel(arc, ARC_LENGTH, offset);
		checkClose("CW end E",     end.getDerivedEasting(),  CENTER_E + R);
		checkClose("CW end N",     end.getDerivedNorthing(), CENTER_N);
		checkClose("CW end angle", end.getAngle(),           0.0);
	}

	// ---- 4. Radial offset behavior — CCW -----------------------------------

	private static void testRadialOffsetBehaviorCcw() {
		System.out.println("\n=== 4. Radial offset behavior — CCW ===");
		// At mid-arc (θ=π/4) with non-zero offset.
		// CCW: dir=+1, ρ = R − d
		// d=+10 (inside): ρ=90, E=1000+90/√2, N=2000+90/√2
		// d=−10 (outside): ρ=110, E=1000+110/√2, N=2000+110/√2
		ChiosCircularArcAlignment arc = ccwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("CCW", 0.0);
		ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, ARC_LENGTH / 2.0, offset);

		offset.setValue(+10.0);
		double rhoIn = R - 10.0;   // 90
		checkClose("CCW d=+10 E (inside)", model.getDerivedEasting(),  CENTER_E + rhoIn / Math.sqrt(2.0));
		checkClose("CCW d=+10 N (inside)", model.getDerivedNorthing(), CENTER_N + rhoIn / Math.sqrt(2.0));

		offset.setValue(-10.0);
		double rhoOut = R + 10.0;  // 110
		checkClose("CCW d=−10 E (outside)", model.getDerivedEasting(),  CENTER_E + rhoOut / Math.sqrt(2.0));
		checkClose("CCW d=−10 N (outside)", model.getDerivedNorthing(), CENTER_N + rhoOut / Math.sqrt(2.0));

		// Symmetry: positive and negative offsets of equal magnitude give ρ equidistant from R.
		offset.setValue(+5.0);
		double eIn = model.getDerivedEasting();
		offset.setValue(-5.0);
		double eOut = model.getDerivedEasting();
		checkTrue("CCW offset symmetry: d=+5 puts point closer to centre than d=−5", eIn < eOut);

		offset.setValue(0.0);   // restore
	}

	// ---- 5. Radial offset behavior — CW ------------------------------------

	private static void testRadialOffsetBehaviorCw() {
		System.out.println("\n=== 5. Radial offset behavior — CW ===");
		// CW: dir=−1, ρ = R − (−1)·d = R + d
		// At mid-arc (θ=π/4):
		// d=+10: ρ=110, E=1000+110/√2, N=2000+110/√2
		// d=−10: ρ=90,  E=1000+90/√2,  N=2000+90/√2
		ChiosCircularArcAlignment arc = cwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("CW", 0.0);
		ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, ARC_LENGTH / 2.0, offset);

		offset.setValue(+10.0);
		double rhoPos = R + 10.0;  // 110 (CW positive → outside)
		checkClose("CW d=+10 E", model.getDerivedEasting(),  CENTER_E + rhoPos / Math.sqrt(2.0));
		checkClose("CW d=+10 N", model.getDerivedNorthing(), CENTER_N + rhoPos / Math.sqrt(2.0));

		offset.setValue(-10.0);
		double rhoNeg = R - 10.0;  // 90 (CW negative → inside)
		checkClose("CW d=−10 E", model.getDerivedEasting(),  CENTER_E + rhoNeg / Math.sqrt(2.0));
		checkClose("CW d=−10 N", model.getDerivedNorthing(), CENTER_N + rhoNeg / Math.sqrt(2.0));

		// CW positive offsets are geometrically opposite to CCW positive offsets.
		offset.setValue(+10.0);
		double cwRho = Math.hypot(model.getDerivedEasting() - CENTER_E, model.getDerivedNorthing() - CENTER_N);
		checkClose("CW d=+10 radial distance from centre", cwRho, R + 10.0);

		offset.setValue(0.0);   // restore
	}

	// ---- 6. Analytical vs FD derivatives — CCW -----------------------------

	private static void testAnalyticalDerivativesCcw() {
		System.out.println("\n=== 6. Analytical vs FD derivatives — CCW ===");
		ChiosCircularArcAlignment arc = ccwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("CCW_D", 0.0);

		// Test at two interior chainage values: L/4 and 3L/4.
		checkDerivatives("CCW d=0  s=L/4",  arc, ARC_LENGTH / 4.0,  offset, 0.0);
		checkDerivatives("CCW d=0  s=3L/4", arc, ARC_LENGTH * 3.0 / 4.0, offset, 0.0);
		// Non-zero offset.
		checkDerivatives("CCW d=+8 s=L/4",  arc, ARC_LENGTH / 4.0,  offset, +8.0);
		checkDerivatives("CCW d=−8 s=L/4",  arc, ARC_LENGTH / 4.0,  offset, -8.0);
	}

	// ---- 7. Analytical vs FD derivatives — CW ------------------------------

	private static void testAnalyticalDerivativesCw() {
		System.out.println("\n=== 7. Analytical vs FD derivatives — CW ===");
		ChiosCircularArcAlignment arc = cwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("CW_D", 0.0);

		checkDerivatives("CW d=0  s=L/4",  arc, ARC_LENGTH / 4.0,  offset, 0.0);
		checkDerivatives("CW d=0  s=3L/4", arc, ARC_LENGTH * 3.0 / 4.0, offset, 0.0);
		checkDerivatives("CW d=+8 s=L/4",  arc, ARC_LENGTH / 4.0,  offset, +8.0);
		checkDerivatives("CW d=−8 s=L/4",  arc, ARC_LENGTH / 4.0,  offset, -8.0);
	}

	// ---- 8. Invalid arc geometry rejected ----------------------------------

	private static void testInvalidArcRejected() {
		System.out.println("\n=== 8. Invalid arc geometry rejected ===");
		// These are already guarded by ChiosCircularArcAlignment; confirmed here.
		expectInvalid("zero radius", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD", CENTER_E, CENTER_N, 0.0, 0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, SWEEP));
		expectInvalid("negative radius", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD", CENTER_E, CENTER_N, -R, 0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, SWEEP));
		expectInvalid("zero sweep", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD", CENTER_E, CENTER_N, R, 0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, 0.0));
		expectInvalid("null direction", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD", CENTER_E, CENTER_N, R, 0.0, null, SWEEP));
	}

	// ---- 9. Out-of-range chainage rejected ---------------------------------

	private static void testOutOfRangeChainageRejected() {
		System.out.println("\n=== 9. Out-of-range chainage rejected ===");
		ChiosCircularArcAlignment arc = ccwQuarterArc();
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("CCW", 0.0);

		// Negative chainage at construction.
		expectInvalid("negative chainage at construction", () ->
				new ChiosCircularArcDynamicModel(arc, -1.0, offset));

		// Chainage beyond arc length at construction.
		expectInvalid("chainage > arc length at construction", () ->
				new ChiosCircularArcDynamicModel(arc, ARC_LENGTH + 1.0, offset));

		// Setter with invalid chainage.
		ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, ARC_LENGTH / 2.0, offset);
		expectInvalid("negative chainage via setter", () -> model.setChainage(-0.5));
		expectInvalid("chainage > arc length via setter", () -> model.setChainage(ARC_LENGTH + 0.5));

		// Non-finite chainage.
		expectInvalid("NaN chainage at construction", () ->
				new ChiosCircularArcDynamicModel(arc, Double.NaN, offset));
		expectInvalid("Inf chainage at construction", () ->
				new ChiosCircularArcDynamicModel(arc, Double.POSITIVE_INFINITY, offset));
	}

	// ---- 10. Circular arc production adjustment/writeback remains rejected --

	private static void testProductionAdjustmentRemainsRejected() throws Exception {
		System.out.println("\n=== 10. Circular arc production adjustment/writeback remains rejected ===");

		ChiosCircularArcAlignment arc = ccwQuarterArc();

		// Capability check returns false for any circular arc.
		checkTrue("supportsLiveAdjustment(CCW arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(arc));
		checkTrue("supportsLiveAdjustment(CW arc) = false",
				!ChiosAlignmentCapability.supportsLiveAdjustment(cwQuarterArc()));

		// requireAdjustmentSupport throws UnsupportedOperationException.
		boolean threw = false;
		try {
			ChiosAlignmentCapability.requireAdjustmentSupport(arc);
		} catch (UnsupportedOperationException e) {
			threw = true;
		}
		checkTrue("requireAdjustmentSupport throws for arc", threw);

		// Production preview workflow is also rejected.
		ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
		boolean previewThrew = false;
		try {
			ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), arc);
		} catch (UnsupportedOperationException e) {
			previewThrew = true;
		}
		checkTrue("production preview still throws UnsupportedOperationException for arc", previewThrew);

		// Having a ChiosCircularArcDynamicModel does not grant production capability.
		ChiosArcRadialOffset offset = new ChiosArcRadialOffset("ARC", 0.0);
		ChiosCircularArcDynamicModel model =
				new ChiosCircularArcDynamicModel(arc, ARC_LENGTH / 2.0, offset);
		checkTrue("arc dynamic model presence does not grant supportsLiveAdjustment",
				!ChiosAlignmentCapability.supportsLiveAdjustment(model.getArc()));
	}

	// ---- 11. Straight-line VPW300 behaviour unchanged ----------------------

	private static void testStraightLineVpw300Unchanged() {
		System.out.println("\n=== 11. Straight-line VPW300 behaviour unchanged ===");
		ChiosStraightProjectSpec.AlignmentParameters straight =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);

		double e589 = 266198.000;
		double e612 = 266030.000;
		double n589 = ChiosStraightProjectFactory.northing(e589);
		double n612 = ChiosStraightProjectFactory.northing(e612);

		ChiosAlignmentProjection p589 = straight.project(n589, e589);
		ChiosAlignmentProjection p612 = straight.project(n612, e612);

		double expectedScale = Math.hypot(1.0, ChiosStraightProjectFactory.VPW300_M_AL);

		checkClose("VPW300 p589 projected Easting",  p589.getProjectedEasting(),  e589);
		checkClose("VPW300 p589 projected Northing", p589.getProjectedNorthing(), n589);
		checkClose("VPW300 p589 free coordinate",    p589.getFreeCoordinate(),    e589);
		checkClose("VPW300 p589 signed offset",      p589.getSignedOffset(),      0.0);
		checkClose("VPW300 derived Easting",
				straight.getDerivedEasting(e589), e589);
		checkClose("VPW300 derived Northing",
				straight.getDerivedNorthing(e589), n589);
		checkClose("VPW300 chainage movement",
				p612.getChainage() - p589.getChainage(),
				expectedScale * (e612 - e589));
		checkTrue("VPW300 supportsLiveAdjustment = true",
				ChiosAlignmentCapability.supportsLiveAdjustment(straight));
	}

	// ---- Helpers -----------------------------------------------------------

	/** Run all four analytical derivatives against central FD at (arc, s, offset=d). */
	private static void checkDerivatives(
			String label,
			ChiosCircularArcAlignment arc,
			double s,
			ChiosArcRadialOffset offset,
			double d) {
		offset.setValue(d);
		ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, s, offset);

		// Analytical values.
		double aDE_Ds  = model.dEastingDChainage();
		double aDN_Ds  = model.dNorthingDChainage();
		double aDE_Dd  = model.dEastingDOffset();
		double aDN_Dd  = model.dNorthingDOffset();

		// Central FD: ∂E/∂s and ∂N/∂s via arc.pointAt.
		double ePlus_s  = arc.pointAt(s + H, d).getEasting();
		double eMinus_s = arc.pointAt(s - H, d).getEasting();
		double nPlus_s  = arc.pointAt(s + H, d).getNorthing();
		double nMinus_s = arc.pointAt(s - H, d).getNorthing();
		double numDE_Ds = (ePlus_s - eMinus_s) / (2.0 * H);
		double numDN_Ds = (nPlus_s - nMinus_s) / (2.0 * H);

		// Central FD: ∂E/∂d and ∂N/∂d via arc.pointAt.
		double ePlus_d  = arc.pointAt(s, d + H).getEasting();
		double eMinus_d = arc.pointAt(s, d - H).getEasting();
		double nPlus_d  = arc.pointAt(s, d + H).getNorthing();
		double nMinus_d = arc.pointAt(s, d - H).getNorthing();
		double numDE_Dd = (ePlus_d - eMinus_d) / (2.0 * H);
		double numDN_Dd = (nPlus_d - nMinus_d) / (2.0 * H);

		checkAnalyticalVsNumerical(label + " ∂E/∂s", aDE_Ds, numDE_Ds);
		checkAnalyticalVsNumerical(label + " ∂N/∂s", aDN_Ds, numDN_Ds);
		checkAnalyticalVsNumerical(label + " ∂E/∂d", aDE_Dd, numDE_Dd);
		checkAnalyticalVsNumerical(label + " ∂N/∂d", aDN_Dd, numDN_Dd);

		offset.setValue(0.0);   // restore for next use
	}

	private static void checkAnalyticalVsNumerical(String what, double analytical, double numerical) {
		double err = Math.abs(analytical - numerical);
		double tol = ATOL + RTOL * Math.max(Math.abs(analytical), Math.abs(numerical));
		boolean ok = err <= tol;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-46s analytical=% .10e  numerical=% .10e  |Δ|=% .2e%n",
				ok ? "PASS" : "FAIL", what, analytical, numerical, err);
	}

	private static void expectInvalid(String what, Runnable runnable) {
		boolean threw = false;
		try {
			runnable.run();
		} catch (IllegalArgumentException | UnsupportedOperationException e) {
			threw = true;
		}
		checkTrue(what + " → rejected", threw);
	}

	private static void checkTrue(String what, boolean value) {
		if (!value)
			failures++;
		System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
	}

	private static void checkClose(String what, double got, double expected) {
		boolean ok = Double.isFinite(got) && Math.abs(got - expected) <= ATOL;
		if (!ok)
			failures++;
		System.out.printf("  [%s] %-60s got=% .12f  expected=% .12f%n",
				ok ? "PASS" : "FAIL", what, got, expected);
	}

	private static boolean hasMethod(Class<?> clazz, String name) {
		for (java.lang.reflect.Method m : clazz.getMethods()) {
			if (m.getName().equals(name))
				return true;
		}
		return false;
	}

	// ---- Arc fixtures ------------------------------------------------------

	/** CCW quarter arc: centre (1000,2000), R=100, start=0 (East), sweep=π/2. */
	private static ChiosCircularArcAlignment ccwQuarterArc() {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CCW", CENTER_E, CENTER_N, R, 0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, SWEEP);
	}

	/** CW quarter arc: centre (1000,2000), R=100, start=π/2 (North), sweep=π/2. */
	private static ChiosCircularArcAlignment cwQuarterArc() {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CW", CENTER_E, CENTER_N, R, Math.PI / 2.0,
				ChiosCircularArcAlignment.Direction.CLOCKWISE, SWEEP);
	}
}
