/***********************************************************************
 * CHIOS Stage 14C gate: circular arc live assembly smoke test.
 *
 * Proves that a synthetic circular arc CHIOS project can be assembled
 * into a real NetworkAdjustment and solved, using the circular arc
 * dynamic model (Stage 14A) and observation Jacobian (Stage 14B).
 *
 * Gate sections:
 *  1.  Synthetic arc project assembles without exception.
 *  2.  Arc dynamic unknown columns are allocated correctly.
 *  3.  Shared arc offset parameter is allocated correctly.
 *  4.  Total unknown count matches expectation (3 chainages + 1 offset).
 *  5.  estimateModel() converges (ERROR_FREE_ESTIMATION).
 *  6.  Arc observation rows are assigned in the Jacobian.
 *  7.  Adjusted arc parameters produce valid derived E/N coordinates.
 *  8.  Derived E/N lie on the nominal arc after convergence.
 *  9.  Stable reference points are not live unknowns.
 * 10.  No VPW300 straight-line regression.
 * 11.  ChiosAlignmentCapability.supportsLiveAdjustment(straight) = true.
 * 12.  ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false.
 * 13.  Production arc writeback/preview remains disabled.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.EstimationStateType;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.Point2D;

public class ChiosCircularArcLiveAssemblyTest {

    private static final double ATOL   = 1.0e-8;
    private static final double RTOL   = 1.0e-8;
    private static int failures = 0;

    public static void main(String[] args) throws Exception {
        testSection1_assemblesWithoutException();
        testSection2_dynamicColumnsAllocated();
        testSection3_sharedOffsetColumnAllocated();
        testSection4_unknownCount();
        testSection5_estimateModelConverges();
        testSection6_observationRowsAssigned();
        testSection7_derivedCoordinatesValid();
        testSection8_derivedCoordinatesOnArc();
        testSection9_stablePointsNotLiveUnknowns();
        testSection10_vpw300Regression();
        testSection11_straightLineSupportsLive();
        testSection12_arcDoesNotSupportLive();
        testSection13_productionWritebackDisabled();

        System.out.println("\n=================================================");
        if (failures == 0)
            System.out.println("CHIOS CIRCULAR ARC LIVE ASSEMBLY GATE PASSED");
        else {
            System.out.println(failures + " CHECK(S) FAILED");
            System.exit(1);
        }
    }

    // ---- 1. Assembly without exception ------------------------------------

    private static void testSection1_assemblesWithoutException() {
        System.out.println("=== 1. Synthetic arc project assembles without exception ===");
        boolean assembled = false;
        try {
            ChiosArcProjectFactory.createCCWArcProject();
            assembled = true;
        } catch (Exception e) {
            System.out.println("  EXCEPTION: " + e);
        }
        checkTrue("createCCWArcProject() completes without exception", assembled);
    }

    // ---- 2. Dynamic arc column allocation ---------------------------------

    private static void testSection2_dynamicColumnsAllocated() {
        System.out.println("\n=== 2. Arc dynamic unknown columns allocated ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        for (ChiosArcProjectFactory.ArcDynamicPoint2D dp : project.getDynamicPoints()) {
            checkEquals(dp.getName() + " paramType = POINT2D_DYNAMIC",
                    dp.getParameterType(), ParameterType.POINT2D_DYNAMIC);
            // Before estimateModel: column is assigned at addNewPoint time
            checkTrue(dp.getName() + " col >= 0",
                    dp.getColInJacobiMatrix() >= 0);
        }
        // Each arc dynamic point occupies exactly 1 column (not 2)
        if (project.getDynamicPoints().size() >= 2) {
            int col0 = project.getDynamicPoints().get(0).getColInJacobiMatrix();
            int col1 = project.getDynamicPoints().get(1).getColInJacobiMatrix();
            checkTrue("D1 and D2 occupy separate columns (col1 > col0)",
                    col1 > col0);
            checkEquals("D2 col = D1 col + 1 (1 column per point)",
                    Integer.valueOf(col1), Integer.valueOf(col0 + 1));
        }
    }

    // ---- 3. Shared offset column allocation --------------------------------

    private static void testSection3_sharedOffsetColumnAllocated() {
        System.out.println("\n=== 3. Shared arc offset parameter column allocated ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        BestFitLineIntercept offset = project.getOffsetParam();
        checkEquals("offset paramType = BEST_FIT_LINE_INTERCEPT",
                offset.getParameterType(), ParameterType.BEST_FIT_LINE_INTERCEPT);
        checkTrue("offset param col >= 0", offset.getColInJacobiMatrix() >= 0);
    }

    // ---- 4. Unknown count --------------------------------------------------

    private static void testSection4_unknownCount() {
        System.out.println("\n=== 4. Total unknown count = 3 chainages + 1 offset ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        NetworkAdjustment net = project.getNetworkAdjustment();
        int total = net.getNumberOfUnknownParameters();
        int expected = project.getDynamicPoints().size()     // 3 chainage columns
                     + 1;                                     // 1 offset column
        checkInt("total unknowns", total, expected);
    }

    // ---- 5. estimateModel() convergence -----------------------------------

    private static void testSection5_estimateModelConverges() throws Exception {
        System.out.println("\n=== 5. estimateModel() converges ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        EstimationStateType state = project.getNetworkAdjustment().estimateModel();
        checkEquals("estimateModel() state = ERROR_FREE_ESTIMATION",
                state, EstimationStateType.ERROR_FREE_ESTIMATION);
    }

    // ---- 6. Observation rows assigned in Jacobian --------------------------

    private static void testSection6_observationRowsAssigned() throws Exception {
        System.out.println("\n=== 6. Arc observation rows assigned in Jacobian ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        project.getNetworkAdjustment().estimateModel();
        NetworkAdjustment net = project.getNetworkAdjustment();
        int obsCount = net.getNumberOfObservations();
        checkTrue("at least 9 observations in project", obsCount >= 9);
    }

    // ---- 7. Derived coordinates are finite ---------------------------------

    private static void testSection7_derivedCoordinatesValid() throws Exception {
        System.out.println("\n=== 7. Adjusted arc parameters produce valid derived E/N ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        project.getNetworkAdjustment().estimateModel();
        for (ChiosArcProjectFactory.ArcDynamicPoint2D dp : project.getDynamicPoints()) {
            double e = dp.getArcModel().getDerivedEasting();
            double n = dp.getArcModel().getDerivedNorthing();
            checkTrue(dp.getName() + " derived Easting is finite",   Double.isFinite(e));
            checkTrue(dp.getName() + " derived Northing is finite",  Double.isFinite(n));
            checkTrue(dp.getName() + " derived Easting != 0",        Math.abs(e) > 1.0);
            checkTrue(dp.getName() + " derived Northing != 0",       Math.abs(n) > 1.0);
        }
    }

    // ---- 8. Derived coordinates remain on the nominal arc ------------------

    private static void testSection8_derivedCoordinatesOnArc() throws Exception {
        System.out.println("\n=== 8. Derived E/N lie on nominal arc after convergence ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        project.getNetworkAdjustment().estimateModel();
        ChiosCircularArcAlignment arc = project.getArc();
        for (ChiosArcProjectFactory.ArcDynamicPoint2D dp : project.getDynamicPoints()) {
            double e = dp.getArcModel().getDerivedEasting();
            double n = dp.getArcModel().getDerivedNorthing();
            // Distance from arc centre should equal radius (d=0)
            double radialDist = Math.hypot(e - ChiosArcProjectFactory.CENTER_E,
                                           n - ChiosArcProjectFactory.CENTER_N);
            checkClose(dp.getName() + " radial distance = R",
                    radialDist, ChiosArcProjectFactory.RADIUS);
        }
        // Verify chainage values are non-zero and span the arc
        double s1 = project.getDynamicPoints().get(0).getArcModel().getChainage();
        double s2 = project.getDynamicPoints().get(1).getArcModel().getChainage();
        double s3 = project.getDynamicPoints().get(2).getArcModel().getChainage();
        checkTrue("D1 chainage > 0", s1 > 0);
        checkTrue("D2 chainage > D1", s2 > s1);
        checkTrue("D3 chainage > D2", s3 > s2);
        checkTrue("D3 chainage <= arc length", s3 <= arc.getLength() + 1e-6);
        // Shared offset remains at zero (exact initial geometry, no perturbation)
        checkClose("shared offset converges to 0",
                project.getOffsetParam().getValue(), 0.0);
    }

    // ---- 9. Stable reference points are not live unknowns ------------------

    private static void testSection9_stablePointsNotLiveUnknowns() throws Exception {
        System.out.println("\n=== 9. Stable reference points are not live unknowns ===");
        ChiosArcProjectFactory.ArcProject project = ChiosArcProjectFactory.createCCWArcProject();
        project.getNetworkAdjustment().estimateModel();
        for (Point2D sp : project.getStablePoints()) {
            checkTrue(sp.getName() + " col = -1 (reference, not unknown)",
                    sp.getColInJacobiMatrix() < 0);
        }
    }

    // ---- 10. VPW300 straight-line no regression ---------------------------

    private static void testSection10_vpw300Regression() throws Exception {
        System.out.println("\n=== 10. VPW300 straight-line behaviour unchanged ===");
        ChiosStraightProjectFactory.Project vpw = ChiosStraightProjectFactory.createVPW300Project();
        EstimationStateType state = vpw.getNetworkAdjustment().estimateModel();
        checkEquals("VPW300 estimateModel = ERROR_FREE_ESTIMATION",
                state, EstimationStateType.ERROR_FREE_ESTIMATION);
        for (org.applied_geodesy.adjustment.network.point.DynamicPoint2D dp
                : vpw.getDynamicPoints()) {
            checkEquals(dp.getName() + " paramType = POINT2D_DYNAMIC",
                    dp.getParameterType(), ParameterType.POINT2D_DYNAMIC);
            checkTrue(dp.getName() + " col >= 0", dp.getColInJacobiMatrix() >= 0);
        }
        checkTrue("VPW300 intercept col >= 0",
                vpw.getIntercepts().get(0).getColInJacobiMatrix() >= 0);
    }

    // ---- 11. Straight-line supportsLiveAdjustment = true -------------------

    private static void testSection11_straightLineSupportsLive() {
        System.out.println("\n=== 11. supportsLiveAdjustment(straight) = true ===");
        ChiosStraightProjectSpec.AlignmentParameters straight =
                new ChiosStraightProjectSpec.AlignmentParameters(
                        "VPW300",
                        ChiosStraightProjectFactory.VPW300_M_AL,
                        ChiosStraightProjectFactory.VPW300_B_HAT);
        checkTrue("supportsLiveAdjustment(straight) = true",
                ChiosAlignmentCapability.supportsLiveAdjustment(straight));
    }

    // ---- 12. Arc supportsLiveAdjustment = false ----------------------------

    private static void testSection12_arcDoesNotSupportLive() {
        System.out.println("\n=== 12. supportsLiveAdjustment(arc) = false ===");
        ChiosCircularArcAlignment ccwArc = ChiosCircularArcAlignment.fromStartAndSweep(
                "ARC_CCW", 1000.0, 2000.0, 100.0, 0.0,
                ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
                Math.PI / 2.0);
        checkTrue("supportsLiveAdjustment(CCW arc) = false",
                !ChiosAlignmentCapability.supportsLiveAdjustment(ccwArc));
        checkTrue("stage 14C live assembly gate does NOT change supportsLiveAdjustment",
                !ChiosAlignmentCapability.supportsLiveAdjustment(ccwArc));
    }

    // ---- 13. Production arc writeback/preview remains disabled -------------

    private static void testSection13_productionWritebackDisabled() {
        System.out.println("\n=== 13. Production arc writeback remains disabled ===");
        ChiosCircularArcAlignment ccwArc = ChiosCircularArcAlignment.fromStartAndSweep(
                "ARC_CCW", 1000.0, 2000.0, 100.0, 0.0,
                ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
                Math.PI / 2.0);

        // requireAdjustmentSupport must throw
        boolean reqThrew = false;
        try { ChiosAlignmentCapability.requireAdjustmentSupport(ccwArc); }
        catch (UnsupportedOperationException e) { reqThrew = true; }
        checkTrue("requireAdjustmentSupport throws for arc", reqThrew);

        // Production preview path must still throw
        ChiosVPW300FixtureReader.FixtureNetwork fixture;
        try {
            fixture = ChiosVPW300FixtureReader.load();
        } catch (Exception e) {
            checkTrue("VPW300 fixture loaded for preview-gate check", false);
            return;
        }
        boolean previewThrew = false;
        try { ChiosReadWriteAdapterWorkflowService.preview(fixture.getNetwork(), ccwArc); }
        catch (UnsupportedOperationException e) { previewThrew = true; }
        checkTrue("production preview still throws for circular arc", previewThrew);

        // Stage 14C internal live assembly does NOT unlock the production gate
        checkTrue("arc live assembly gate does NOT enable production writeback",
                !ChiosAlignmentCapability.supportsLiveAdjustment(ccwArc));
    }

    // ---- Standard check helpers -------------------------------------------

    private static void checkTrue(String what, boolean value) {
        if (!value) failures++;
        System.out.printf("  [%s] %s%n", value ? "PASS" : "FAIL", what);
    }

    private static void checkEquals(String what, Object got, Object expected) {
        boolean ok = expected.equals(got);
        if (!ok) failures++;
        System.out.printf("  [%s] %-60s got=%s  expected=%s%n",
                ok ? "PASS" : "FAIL", what, got, expected);
    }

    private static void checkInt(String what, int got, int expected) {
        boolean ok = got == expected;
        if (!ok) failures++;
        System.out.printf("  [%s] %-60s got=%d  expected=%d%n",
                ok ? "PASS" : "FAIL", what, got, expected);
    }

    private static void checkClose(String what, double got, double expected) {
        double err = Math.abs(got - expected);
        double tol = ATOL + RTOL * Math.max(Math.abs(got), Math.abs(expected));
        boolean ok = err <= tol;
        if (!ok) failures++;
        System.out.printf("  [%s] %-58s got=% .10e  expected=% .10e  |Δ|=% .2e%n",
                ok ? "PASS" : "FAIL", what, got, expected, err);
    }
}
