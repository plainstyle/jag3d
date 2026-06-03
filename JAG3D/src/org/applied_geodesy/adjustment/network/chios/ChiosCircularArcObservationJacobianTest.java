/***********************************************************************
 * CHIOS Stage 14B gate: circular arc observation Jacobian.
 *
 * Validates ChiosArcObservationJacobian: partial derivatives of Direction
 * and HorizontalDistance observations with respect to circular arc dynamic
 * unknowns (chainage s_k, shared radial offset d) in all dynamic cases.
 *
 * Test geometry (matches Stage 14A):
 *   Arc centre: (1000, 2000),  R = 100 m,  sweep = π/2 (quarter arc)
 *   CCW: start = 0 (East)    → end at θ = π/2 (North)
 *   CW:  start = π/2 (North) → end at θ = 0   (East)
 *   Stable reference point: (1500, 2000)
 *
 * Gate sections:
 *  1.  Direction stable → dynamic: CCW and CW, analytical vs FD.
 *  2.  Direction dynamic → stable: CCW and CW, analytical vs FD.
 *  3.  Direction dynamic → dynamic: CCW and CW, same group, analytical vs FD.
 *  4.  HorizontalDistance stable → dynamic: CCW and CW, analytical vs FD.
 *  5.  HorizontalDistance dynamic → stable: CCW and CW, analytical vs FD.
 *  6.  HorizontalDistance dynamic → dynamic: CCW and CW, same group, analytical vs FD.
 *  7.  Shared offset structural: same-group accepted, different-group rejected.
 *  8.  Cancels vs combines: direction ∂d=0 (always, geometric), distance ∂d≠0.
 *  9.  No free E/N pair: no setEasting/setNorthing, no wrtEasting/wrtNorthing.
 * 10.  Circular arc production adjustment/writeback remains rejected.
 * 11.  Straight-line VPW300 behaviour unchanged.
 * 12.  All previous 36 CHIOS gates still pass (via the shell script).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public class ChiosCircularArcObservationJacobianTest {

    private static final double CENTER_E = 1000.0;
    private static final double CENTER_N = 2000.0;
    private static final double R        = 100.0;
    private static final double SWEEP    = Math.PI / 2.0;
    private static final double L        = R * SWEEP;        // arc length ≈ 157.08 m

    private static final double STABLE_E = 1500.0;           // far east, non-degenerate
    private static final double STABLE_N = 2000.0;

    private static final double ATOL = 1.0e-9;
    private static final double RTOL = 1.0e-5;
    private static final double H    = 1.0e-6;               // central-FD step (m)

    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        testSection1_directionStableToDynamic();
        testSection2_directionDynamicToStable();
        testSection3_directionDynamicToDynamic();
        testSection4_distanceStableToDynamic();
        testSection5_distanceDynamicToStable();
        testSection6_distanceDynamicToDynamic();
        testSection7_sharedOffsetStructural();
        testSection8_cancelsCombines();
        testSection9_noFreeENPair();
        testSection10_productionAdjustmentRejected();
        testSection11_straightLineVpw300Unchanged();

        System.out.println("\n=================================================");
        if (failures == 0)
            System.out.println("CHIOS CIRCULAR ARC OBSERVATION JACOBIAN GATE PASSED");
        else {
            System.out.println(failures + " CHECK(S) FAILED");
            System.exit(1);
        }
    }

    // ---- 1. Direction: stable → dynamic -----------------------------------

    private static void testSection1_directionStableToDynamic() {
        System.out.println("=== 1. Direction stable → dynamic ===");
        checkDirS2D("CCW s=L/4   d= 0", ccwArc(), L / 4.0,       0.0);
        checkDirS2D("CCW s=3L/4  d=+5", ccwArc(), 3.0 * L / 4.0, +5.0);
        checkDirS2D("CCW s=L/4   d=-3", ccwArc(), L / 4.0,       -3.0);
        checkDirS2D("CW  s=L/4   d= 0", cwArc(),  L / 4.0,        0.0);
        checkDirS2D("CW  s=3L/4  d=+5", cwArc(),  3.0 * L / 4.0, +5.0);
        checkDirS2D("CW  s=L/4   d=-3", cwArc(),  L / 4.0,       -3.0);
    }

    // ---- 2. Direction: dynamic → stable -----------------------------------

    private static void testSection2_directionDynamicToStable() {
        System.out.println("\n=== 2. Direction dynamic → stable ===");
        checkDirD2S("CCW s=L/4   d= 0", ccwArc(), L / 4.0,       0.0);
        checkDirD2S("CCW s=3L/4  d=+5", ccwArc(), 3.0 * L / 4.0, +5.0);
        checkDirD2S("CCW s=L/4   d=-3", ccwArc(), L / 4.0,       -3.0);
        checkDirD2S("CW  s=L/4   d= 0", cwArc(),  L / 4.0,        0.0);
        checkDirD2S("CW  s=3L/4  d=+5", cwArc(),  3.0 * L / 4.0, +5.0);
        checkDirD2S("CW  s=L/4   d=-3", cwArc(),  L / 4.0,       -3.0);
    }

    // ---- 3. Direction: dynamic → dynamic (same group) ----------------------

    private static void testSection3_directionDynamicToDynamic() {
        System.out.println("\n=== 3. Direction dynamic → dynamic (same group) ===");
        // Asymmetric pairs (s1+s2 ≠ L) and symmetric pairs to exercise both regimes.
        checkDirD2D("CCW s1=L/4  s2=L/2  d= 0", ccwArc(), L / 4.0, L / 2.0,       0.0);
        checkDirD2D("CCW s1=L/4  s2=L/2  d=+5", ccwArc(), L / 4.0, L / 2.0,      +5.0);
        checkDirD2D("CCW s1=L/4  s2=3L/4 d= 0", ccwArc(), L / 4.0, 3.0 * L / 4.0, 0.0);
        checkDirD2D("CCW s1=L/4  s2=3L/4 d=-3", ccwArc(), L / 4.0, 3.0 * L / 4.0,-3.0);
        checkDirD2D("CW  s1=L/4  s2=L/2  d= 0", cwArc(),  L / 4.0, L / 2.0,       0.0);
        checkDirD2D("CW  s1=L/4  s2=3L/4 d=+5", cwArc(),  L / 4.0, 3.0 * L / 4.0,+5.0);
    }

    // ---- 4. HorizontalDistance: stable → dynamic --------------------------

    private static void testSection4_distanceStableToDynamic() {
        System.out.println("\n=== 4. HorizontalDistance stable → dynamic ===");
        checkDistS2D("CCW s=L/4   d= 0", ccwArc(), L / 4.0,       0.0);
        checkDistS2D("CCW s=3L/4  d=+5", ccwArc(), 3.0 * L / 4.0, +5.0);
        checkDistS2D("CCW s=L/4   d=-3", ccwArc(), L / 4.0,       -3.0);
        checkDistS2D("CW  s=L/4   d= 0", cwArc(),  L / 4.0,        0.0);
        checkDistS2D("CW  s=3L/4  d=+5", cwArc(),  3.0 * L / 4.0, +5.0);
        checkDistS2D("CW  s=L/4   d=-3", cwArc(),  L / 4.0,       -3.0);
    }

    // ---- 5. HorizontalDistance: dynamic → stable --------------------------

    private static void testSection5_distanceDynamicToStable() {
        System.out.println("\n=== 5. HorizontalDistance dynamic → stable ===");
        checkDistD2S("CCW s=L/4   d= 0", ccwArc(), L / 4.0,       0.0);
        checkDistD2S("CCW s=3L/4  d=+5", ccwArc(), 3.0 * L / 4.0, +5.0);
        checkDistD2S("CCW s=L/4   d=-3", ccwArc(), L / 4.0,       -3.0);
        checkDistD2S("CW  s=L/4   d= 0", cwArc(),  L / 4.0,        0.0);
        checkDistD2S("CW  s=3L/4  d=+5", cwArc(),  3.0 * L / 4.0, +5.0);
        checkDistD2S("CW  s=L/4   d=-3", cwArc(),  L / 4.0,       -3.0);
    }

    // ---- 6. HorizontalDistance: dynamic → dynamic (same group) ------------

    private static void testSection6_distanceDynamicToDynamic() {
        System.out.println("\n=== 6. HorizontalDistance dynamic → dynamic (same group) ===");
        checkDistD2D("CCW s1=L/4  s2=L/2  d= 0", ccwArc(), L / 4.0, L / 2.0,       0.0);
        checkDistD2D("CCW s1=L/4  s2=L/2  d=+5", ccwArc(), L / 4.0, L / 2.0,      +5.0);
        checkDistD2D("CCW s1=L/4  s2=3L/4 d= 0", ccwArc(), L / 4.0, 3.0 * L / 4.0, 0.0);
        checkDistD2D("CCW s1=L/4  s2=3L/4 d=-3", ccwArc(), L / 4.0, 3.0 * L / 4.0,-3.0);
        checkDistD2D("CW  s1=L/4  s2=L/2  d= 0", cwArc(),  L / 4.0, L / 2.0,       0.0);
        checkDistD2D("CW  s1=L/4  s2=3L/4 d=+5", cwArc(),  L / 4.0, 3.0 * L / 4.0,+5.0);
    }

    // ---- 7. Shared offset structural --------------------------------------

    private static void testSection7_sharedOffsetStructural() {
        System.out.println("\n=== 7. Shared offset structural checks ===");
        ChiosCircularArcAlignment arc = ccwArc();
        ChiosArcRadialOffset shared = new ChiosArcRadialOffset("GROUP_A", 0.0);
        ChiosArcRadialOffset other  = new ChiosArcRadialOffset("GROUP_B", 0.0);
        ChiosCircularArcDynamicModel m1 = new ChiosCircularArcDynamicModel(arc, L / 4.0, shared);
        ChiosCircularArcDynamicModel m2 = new ChiosCircularArcDynamicModel(arc, 3.0 * L / 4.0, shared);
        ChiosCircularArcDynamicModel m3 = new ChiosCircularArcDynamicModel(arc, L / 4.0, other);

        // Same group: accepted.
        boolean dirSameOk = false;
        try { ChiosArcObservationJacobian.directionDynamicToDynamic(m1, m2); dirSameOk = true; }
        catch (IllegalArgumentException e) { /* unexpected */ }
        checkTrue("same-group: directionDynamicToDynamic succeeds",   dirSameOk);

        boolean distSameOk = false;
        try { ChiosArcObservationJacobian.distanceDynamicToDynamic(m1, m2); distSameOk = true; }
        catch (IllegalArgumentException e) { /* unexpected */ }
        checkTrue("same-group: distanceDynamicToDynamic succeeds",    distSameOk);

        // Different group: rejected.
        boolean dirDiffThrew = false;
        try { ChiosArcObservationJacobian.directionDynamicToDynamic(m1, m3); }
        catch (IllegalArgumentException e) { dirDiffThrew = true; }
        checkTrue("different-group: directionDynamicToDynamic throws", dirDiffThrew);

        boolean distDiffThrew = false;
        try { ChiosArcObservationJacobian.distanceDynamicToDynamic(m1, m3); }
        catch (IllegalArgumentException e) { distDiffThrew = true; }
        checkTrue("different-group: distanceDynamicToDynamic throws",  distDiffThrew);
    }

    // ---- 8. Cancels vs combines: direction ∂d=0, distance ∂d≠0 -----------

    private static void testSection8_cancelsCombines() {
        System.out.println("\n=== 8. Shared offset partial: direction cancels, distance combines ===");
        // Geometric fact: for two arc points with a shared radial offset, the
        // direction between them is independent of d (scale-invariant → ∂dir/∂d = 0).
        // Distance is not scale-invariant, so ∂dist/∂d ≠ 0 in general.
        // We verify both the analytical value and its FD match for:
        //   (a) CCW symmetric pair  (L/4, 3L/4), d=0
        //   (b) CCW asymmetric pair (L/4, L/2),  d=+3
        //   (c) CW  symmetric pair  (L/4, 3L/4), d=0
        runCancelsCombines("CCW sym  d=0",  ccwArc(), L / 4.0, 3.0 * L / 4.0, 0.0);
        runCancelsCombines("CCW asym d=+3", ccwArc(), L / 4.0, L / 2.0,       +3.0);
        runCancelsCombines("CW  sym  d=0",  cwArc(),  L / 4.0, 3.0 * L / 4.0, 0.0);
    }

    private static void runCancelsCombines(String tag,
            ChiosCircularArcAlignment arc, double s1, double s2, double d) {
        ChiosArcRadialOffset off = new ChiosArcRadialOffset("CC", d);
        ChiosCircularArcDynamicModel m1 = new ChiosCircularArcDynamicModel(arc, s1, off);
        ChiosCircularArcDynamicModel m2 = new ChiosCircularArcDynamicModel(arc, s2, off);

        ChiosArcObservationJacobian.TwoDynamic dirJ  = ChiosArcObservationJacobian.directionDynamicToDynamic(m1, m2);
        ChiosArcObservationJacobian.TwoDynamic distJ = ChiosArcObservationJacobian.distanceDynamicToDynamic(m1, m2);

        // FD for shared d (BOTH points perturbed by the same δ).
        ChiosCircularArcAlignment.ArcPoint q1p = arc.pointAt(s1, d + H), q1m = arc.pointAt(s1, d - H);
        ChiosCircularArcAlignment.ArcPoint q2p = arc.pointAt(s2, d + H), q2m = arc.pointAt(s2, d - H);
        double fdDirDd  = (dirEN(q1p, q2p) - dirEN(q1m, q2m)) / (2.0 * H);
        double fdDistDd = (distEN(q1p, q2p) - distEN(q1m, q2m)) / (2.0 * H);

        // ∂dir/∂d_shr = 0 analytically (scale-invariant); FD shows ~2e-9 noise.
        checkTrue(tag + " ∂dir/∂d_shr: analytical=0 (scale-invariant, cancels)",
                Math.abs(dirJ.wrtSharedOffset) < 1.0e-14);
        checkTrue(tag + " ∂dir/∂d_shr: FD within rounding noise (<5e-9)",
                Math.abs(fdDirDd) < 5.0e-9);
        // ∂dist/∂d_shr: non-zero, verified by FD.
        checkAnalyticalVsNumerical(tag + " ∂dist/∂d_shared (≠0)", distJ.wrtSharedOffset, fdDistDd);
        checkTrue(tag + ": ∂dist/∂d ≠ 0 (combines)",
                Math.abs(distJ.wrtSharedOffset) > 1.0e-6);
    }

    // ---- 9. No free E/N pair ----------------------------------------------

    private static void testSection9_noFreeENPair() {
        System.out.println("\n=== 9. No free E/N pair ===");
        // ChiosCircularArcDynamicModel must not expose setEasting/setNorthing.
        checkTrue("no public setEasting()  on dynamic model (E is derived)",
                !hasMethod(ChiosCircularArcDynamicModel.class, "setEasting"));
        checkTrue("no public setNorthing() on dynamic model (N is derived)",
                !hasMethod(ChiosCircularArcDynamicModel.class, "setNorthing"));

        // OneDynamic exposes chainage and offset only; no E or N field.
        checkTrue("OneDynamic: no wrtEasting  field",  !hasField(ChiosArcObservationJacobian.OneDynamic.class, "wrtEasting"));
        checkTrue("OneDynamic: no wrtNorthing field",  !hasField(ChiosArcObservationJacobian.OneDynamic.class, "wrtNorthing"));
        checkTrue("OneDynamic: wrtChainage is finite", Double.isFinite(
                ChiosArcObservationJacobian.directionStableToDynamic(STABLE_E, STABLE_N,
                        new ChiosCircularArcDynamicModel(ccwArc(), L / 2.0,
                                new ChiosArcRadialOffset("G", 0.0))).wrtChainage));

        // TwoDynamic exposes two chainages and one shared offset; no E or N fields.
        checkTrue("TwoDynamic: no wrtStartEasting  field", !hasField(ChiosArcObservationJacobian.TwoDynamic.class, "wrtStartEasting"));
        checkTrue("TwoDynamic: no wrtStartNorthing field", !hasField(ChiosArcObservationJacobian.TwoDynamic.class, "wrtStartNorthing"));
        checkTrue("TwoDynamic: no wrtEndEasting    field", !hasField(ChiosArcObservationJacobian.TwoDynamic.class, "wrtEndEasting"));
        checkTrue("TwoDynamic: no wrtEndNorthing   field", !hasField(ChiosArcObservationJacobian.TwoDynamic.class, "wrtEndNorthing"));
    }

    // ---- 10. Production adjustment/writeback remains rejected --------------

    private static void testSection10_productionAdjustmentRejected() throws Exception {
        System.out.println("\n=== 10. Circular arc production adjustment/writeback remains rejected ===");
        ChiosCircularArcAlignment ccw = ccwArc();

        checkTrue("supportsLiveAdjustment(CCW arc) = false",
                !ChiosAlignmentCapability.supportsLiveAdjustment(ccw));
        checkTrue("supportsLiveAdjustment(CW arc) = false",
                !ChiosAlignmentCapability.supportsLiveAdjustment(cwArc()));

        boolean reqThrew = false;
        try { ChiosAlignmentCapability.requireAdjustmentSupport(ccw); }
        catch (UnsupportedOperationException e) { reqThrew = true; }
        checkTrue("requireAdjustmentSupport throws for arc", reqThrew);

        ChiosVPW300FixtureReader.FixtureNetwork fixture = ChiosVPW300FixtureReader.load();
        boolean previewThrew = false;
        try { ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), ccw); }
        catch (UnsupportedOperationException e) { previewThrew = true; }
        checkTrue("production preview still throws for arc", previewThrew);

        // Having a Jacobian class for arc does not grant production capability.
        checkTrue("arc Jacobian presence does not grant supportsLiveAdjustment",
                !ChiosAlignmentCapability.supportsLiveAdjustment(ccw));
    }

    // ---- 11. Straight-line VPW300 behaviour unchanged ----------------------

    private static void testSection11_straightLineVpw300Unchanged() {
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
        checkClose("VPW300 getDerivedEasting",        straight.getDerivedEasting(e589), e589);
        checkClose("VPW300 getDerivedNorthing",       straight.getDerivedNorthing(e589), n589);
        checkClose("VPW300 chainage movement",
                p612.getChainage() - p589.getChainage(),
                expectedScale * (e612 - e589));
        checkTrue("VPW300 supportsLiveAdjustment = true",
                ChiosAlignmentCapability.supportsLiveAdjustment(straight));
    }

    // ---- FD-check helpers for each observation case -----------------------

    /** stable → dynamic: direction. */
    private static void checkDirS2D(String label, ChiosCircularArcAlignment arc, double s, double d) {
        ChiosArcRadialOffset off = new ChiosArcRadialOffset("X", d);
        ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, s, off);
        ChiosArcObservationJacobian.OneDynamic jac =
                ChiosArcObservationJacobian.directionStableToDynamic(STABLE_E, STABLE_N, model);

        ChiosCircularArcAlignment.ArcPoint sp = arc.pointAt(s + H, d), sm = arc.pointAt(s - H, d);
        double fdDs = (dirFromStable(sp) - dirFromStable(sm)) / (2.0 * H);

        ChiosCircularArcAlignment.ArcPoint dp = arc.pointAt(s, d + H), dm = arc.pointAt(s, d - H);
        double fdDd = (dirFromStable(dp) - dirFromStable(dm)) / (2.0 * H);

        checkAnalyticalVsNumerical(label + " s2d dir ∂/∂s", jac.wrtChainage, fdDs);
        checkAnalyticalVsNumerical(label + " s2d dir ∂/∂d", jac.wrtOffset,   fdDd);
    }

    /** dynamic → stable: direction. */
    private static void checkDirD2S(String label, ChiosCircularArcAlignment arc, double s, double d) {
        ChiosArcRadialOffset off = new ChiosArcRadialOffset("X", d);
        ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, s, off);
        ChiosArcObservationJacobian.OneDynamic jac =
                ChiosArcObservationJacobian.directionDynamicToStable(model, STABLE_E, STABLE_N);

        ChiosCircularArcAlignment.ArcPoint sp = arc.pointAt(s + H, d), sm = arc.pointAt(s - H, d);
        double fdDs = (dirToStable(sp) - dirToStable(sm)) / (2.0 * H);

        ChiosCircularArcAlignment.ArcPoint dp = arc.pointAt(s, d + H), dm = arc.pointAt(s, d - H);
        double fdDd = (dirToStable(dp) - dirToStable(dm)) / (2.0 * H);

        checkAnalyticalVsNumerical(label + " d2s dir ∂/∂s", jac.wrtChainage, fdDs);
        checkAnalyticalVsNumerical(label + " d2s dir ∂/∂d", jac.wrtOffset,   fdDd);
    }

    /** dynamic → dynamic (same group): direction. */
    private static void checkDirD2D(String label, ChiosCircularArcAlignment arc,
            double s1, double s2, double d) {
        ChiosArcRadialOffset off = new ChiosArcRadialOffset("X", d);
        ChiosCircularArcDynamicModel m1 = new ChiosCircularArcDynamicModel(arc, s1, off);
        ChiosCircularArcDynamicModel m2 = new ChiosCircularArcDynamicModel(arc, s2, off);
        ChiosArcObservationJacobian.TwoDynamic jac =
                ChiosArcObservationJacobian.directionDynamicToDynamic(m1, m2);

        ChiosCircularArcAlignment.ArcPoint p2 = arc.pointAt(s2, d);
        ChiosCircularArcAlignment.ArcPoint s1p = arc.pointAt(s1 + H, d), s1m = arc.pointAt(s1 - H, d);
        double fdDs1 = (dirEN(s1p, p2) - dirEN(s1m, p2)) / (2.0 * H);

        ChiosCircularArcAlignment.ArcPoint p1 = arc.pointAt(s1, d);
        ChiosCircularArcAlignment.ArcPoint s2p = arc.pointAt(s2 + H, d), s2m = arc.pointAt(s2 - H, d);
        double fdDs2 = (dirEN(p1, s2p) - dirEN(p1, s2m)) / (2.0 * H);

        // Shared d: BOTH points move.
        ChiosCircularArcAlignment.ArcPoint q1p = arc.pointAt(s1, d + H), q1m = arc.pointAt(s1, d - H);
        ChiosCircularArcAlignment.ArcPoint q2p = arc.pointAt(s2, d + H), q2m = arc.pointAt(s2, d - H);
        double fdDd = (dirEN(q1p, q2p) - dirEN(q1m, q2m)) / (2.0 * H);

        checkAnalyticalVsNumerical(label + " d2d dir ∂/∂s1",  jac.wrtStartChainage, fdDs1);
        checkAnalyticalVsNumerical(label + " d2d dir ∂/∂s2",  jac.wrtEndChainage,   fdDs2);
        // ∂dir/∂d_shr is always exactly zero (scale-invariant: direction is unchanged
        // when both arc points scale identically relative to the arc centre).
        // FD shows ~O(2e-9) rounding noise from cancellation in E2−E1 with O(1000)
        // coordinates; standard checkAnalyticalVsNumerical would fail on the noise.
        checkTrue(label + " d2d dir ∂/∂d_shr: analytical=0 (scale-invariant)",
                Math.abs(jac.wrtSharedOffset) < 1.0e-14);
        checkTrue(label + " d2d dir ∂/∂d_shr: FD within rounding noise (<5e-9)",
                Math.abs(fdDd) < 5.0e-9);
    }

    /** stable → dynamic: horizontal distance. */
    private static void checkDistS2D(String label, ChiosCircularArcAlignment arc, double s, double d) {
        ChiosArcRadialOffset off = new ChiosArcRadialOffset("X", d);
        ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, s, off);
        ChiosArcObservationJacobian.OneDynamic jac =
                ChiosArcObservationJacobian.distanceStableToDynamic(STABLE_E, STABLE_N, model);

        ChiosCircularArcAlignment.ArcPoint sp = arc.pointAt(s + H, d), sm = arc.pointAt(s - H, d);
        double fdDs = (distFromStable(sp) - distFromStable(sm)) / (2.0 * H);

        ChiosCircularArcAlignment.ArcPoint dp = arc.pointAt(s, d + H), dm = arc.pointAt(s, d - H);
        double fdDd = (distFromStable(dp) - distFromStable(dm)) / (2.0 * H);

        checkAnalyticalVsNumerical(label + " s2d dist ∂/∂s", jac.wrtChainage, fdDs);
        checkAnalyticalVsNumerical(label + " s2d dist ∂/∂d", jac.wrtOffset,   fdDd);
    }

    /** dynamic → stable: horizontal distance. */
    private static void checkDistD2S(String label, ChiosCircularArcAlignment arc, double s, double d) {
        ChiosArcRadialOffset off = new ChiosArcRadialOffset("X", d);
        ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(arc, s, off);
        ChiosArcObservationJacobian.OneDynamic jac =
                ChiosArcObservationJacobian.distanceDynamicToStable(model, STABLE_E, STABLE_N);

        ChiosCircularArcAlignment.ArcPoint sp = arc.pointAt(s + H, d), sm = arc.pointAt(s - H, d);
        double fdDs = (distToStable(sp) - distToStable(sm)) / (2.0 * H);

        ChiosCircularArcAlignment.ArcPoint dp = arc.pointAt(s, d + H), dm = arc.pointAt(s, d - H);
        double fdDd = (distToStable(dp) - distToStable(dm)) / (2.0 * H);

        checkAnalyticalVsNumerical(label + " d2s dist ∂/∂s", jac.wrtChainage, fdDs);
        checkAnalyticalVsNumerical(label + " d2s dist ∂/∂d", jac.wrtOffset,   fdDd);
    }

    /** dynamic → dynamic (same group): horizontal distance. */
    private static void checkDistD2D(String label, ChiosCircularArcAlignment arc,
            double s1, double s2, double d) {
        ChiosArcRadialOffset off = new ChiosArcRadialOffset("X", d);
        ChiosCircularArcDynamicModel m1 = new ChiosCircularArcDynamicModel(arc, s1, off);
        ChiosCircularArcDynamicModel m2 = new ChiosCircularArcDynamicModel(arc, s2, off);
        ChiosArcObservationJacobian.TwoDynamic jac =
                ChiosArcObservationJacobian.distanceDynamicToDynamic(m1, m2);

        ChiosCircularArcAlignment.ArcPoint p2 = arc.pointAt(s2, d);
        ChiosCircularArcAlignment.ArcPoint s1p = arc.pointAt(s1 + H, d), s1m = arc.pointAt(s1 - H, d);
        double fdDs1 = (distEN(s1p, p2) - distEN(s1m, p2)) / (2.0 * H);

        ChiosCircularArcAlignment.ArcPoint p1 = arc.pointAt(s1, d);
        ChiosCircularArcAlignment.ArcPoint s2p = arc.pointAt(s2 + H, d), s2m = arc.pointAt(s2 - H, d);
        double fdDs2 = (distEN(p1, s2p) - distEN(p1, s2m)) / (2.0 * H);

        // Shared d: BOTH points move.
        ChiosCircularArcAlignment.ArcPoint q1p = arc.pointAt(s1, d + H), q1m = arc.pointAt(s1, d - H);
        ChiosCircularArcAlignment.ArcPoint q2p = arc.pointAt(s2, d + H), q2m = arc.pointAt(s2, d - H);
        double fdDd = (distEN(q1p, q2p) - distEN(q1m, q2m)) / (2.0 * H);

        checkAnalyticalVsNumerical(label + " d2d dist ∂/∂s1",    jac.wrtStartChainage, fdDs1);
        checkAnalyticalVsNumerical(label + " d2d dist ∂/∂s2",    jac.wrtEndChainage,   fdDs2);
        checkAnalyticalVsNumerical(label + " d2d dist ∂/∂d_shr", jac.wrtSharedOffset,  fdDd);
    }

    // ---- Observation wrappers (point → scalar) ----------------------------

    private static double dirFromStable(ChiosCircularArcAlignment.ArcPoint p) {
        return ChiosArcObservationJacobian.direction(STABLE_E, STABLE_N, p.getEasting(), p.getNorthing());
    }

    private static double dirToStable(ChiosCircularArcAlignment.ArcPoint p) {
        return ChiosArcObservationJacobian.direction(p.getEasting(), p.getNorthing(), STABLE_E, STABLE_N);
    }

    private static double distFromStable(ChiosCircularArcAlignment.ArcPoint p) {
        return ChiosArcObservationJacobian.horizontalDistance(STABLE_E, STABLE_N, p.getEasting(), p.getNorthing());
    }

    private static double distToStable(ChiosCircularArcAlignment.ArcPoint p) {
        return ChiosArcObservationJacobian.horizontalDistance(p.getEasting(), p.getNorthing(), STABLE_E, STABLE_N);
    }

    private static double dirEN(ChiosCircularArcAlignment.ArcPoint a, ChiosCircularArcAlignment.ArcPoint b) {
        return ChiosArcObservationJacobian.direction(a.getEasting(), a.getNorthing(), b.getEasting(), b.getNorthing());
    }

    private static double distEN(ChiosCircularArcAlignment.ArcPoint a, ChiosCircularArcAlignment.ArcPoint b) {
        return ChiosArcObservationJacobian.horizontalDistance(a.getEasting(), a.getNorthing(), b.getEasting(), b.getNorthing());
    }

    // ---- Standard checks --------------------------------------------------

    private static void checkAnalyticalVsNumerical(String what, double analytical, double numerical) {
        double err = Math.abs(analytical - numerical);
        double tol = ATOL + RTOL * Math.max(Math.abs(analytical), Math.abs(numerical));
        boolean ok = err <= tol;
        if (!ok) failures++;
        System.out.printf("  [%s] %-54s analytical=% .10e  numerical=% .10e  |Δ|=% .2e%n",
                ok ? "PASS" : "FAIL", what, analytical, numerical, err);
    }

    private static void checkTrue(String what, boolean value) {
        if (!value) failures++;
        System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
    }

    private static void checkClose(String what, double got, double expected) {
        boolean ok = Double.isFinite(got) && Math.abs(got - expected) <= ATOL;
        if (!ok) failures++;
        System.out.printf("  [%s] %-60s got=% .12f  expected=% .12f%n",
                ok ? "PASS" : "FAIL", what, got, expected);
    }

    private static boolean hasMethod(Class<?> clazz, String name) {
        for (java.lang.reflect.Method m : clazz.getMethods())
            if (m.getName().equals(name)) return true;
        return false;
    }

    private static boolean hasField(Class<?> clazz, String name) {
        for (java.lang.reflect.Field f : clazz.getFields())
            if (f.getName().equals(name)) return true;
        return false;
    }

    // ---- Arc fixtures -----------------------------------------------------

    private static ChiosCircularArcAlignment ccwArc() {
        return ChiosCircularArcAlignment.fromStartAndSweep(
                "ARC_CCW", CENTER_E, CENTER_N, R, 0.0,
                ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, SWEEP);
    }

    private static ChiosCircularArcAlignment cwArc() {
        return ChiosCircularArcAlignment.fromStartAndSweep(
                "ARC_CW", CENTER_E, CENTER_N, R, Math.PI / 2.0,
                ChiosCircularArcAlignment.Direction.CLOCKWISE, SWEEP);
    }
}
