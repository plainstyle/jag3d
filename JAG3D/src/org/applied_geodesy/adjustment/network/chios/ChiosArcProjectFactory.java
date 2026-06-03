/***********************************************************************
 * CHIOS Stage 14C: synthetic circular arc live project factory.
 *
 * Builds a minimal NetworkAdjustment for a CCW circular arc with three
 * dynamic points (D1, D2, D3) and two stable reference points (S1, S2).
 * Wires arc chainage and shared radial offset as live JAG3D unknowns.
 *
 * DESIGN — two-unknown structure mirrors the straight-line model:
 *   Per-epoch free unknown : chainage  s_k  → ArcDynamicPoint2D (Y slot)
 *   Shared group unknown   : radial offset d → BestFitLineIntercept (m_al=0)
 *
 * T-CHAIN with m_al = 0 (see DynamicScatter):
 *   Per-epoch col: diffYs/diffYe = ∂obs/∂s   (wrtChainage)
 *   Shared col:    diffXs/diffXe = ∂obs/∂d   (wrtOffset)
 *
 * PRODUCTION SAFETY: ChiosAlignmentCapability.supportsLiveAdjustment()
 *   still returns false for ChiosCircularArcAlignment.
 *   Stage 14C proves the live assembly mathematics ONLY; it does NOT
 *   enable production arc writeback/preview.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.MathExtension;
import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ParameterType;
import org.applied_geodesy.adjustment.network.ObservationType;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.group.DirectionGroup;
import org.applied_geodesy.adjustment.network.observation.group.HorizontalDistanceGroup;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point2D;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChiosArcProjectFactory {

    // ---- Arc geometry constants -----------------------------------------

    static final double CENTER_E  = 1000.0;
    static final double CENTER_N  = 2000.0;
    static final double RADIUS    = 100.0;
    static final double SWEEP     = Math.PI / 2.0;
    static final double ARC_LEN   = RADIUS * SWEEP;   // ≈ 157.08 m

    // Three dynamic chainage positions (quarter, half, three-quarter arc)
    static final double S1_CHAINAGE = ARC_LEN / 4.0;
    static final double S2_CHAINAGE = ARC_LEN / 2.0;
    static final double S3_CHAINAGE = 3.0 * ARC_LEN / 4.0;

    // Stable reference points — far from arc, non-degenerate geometry
    static final double STABLE1_E = 1500.0;
    static final double STABLE1_N = 2000.0;
    static final double STABLE2_E = 1000.0;
    static final double STABLE2_N = 2300.0;

    // Initial radial offset: on the nominal arc
    static final double INITIAL_OFFSET = 0.0;

    private ChiosArcProjectFactory() {}

    // ====================================================================
    // ArcDynamicPoint2D
    // ====================================================================

    /**
     * Arc dynamic point: wraps a ChiosCircularArcDynamicModel as a DynamicPoint2D.
     *
     * Y (Easting slot) stores the per-epoch chainage.
     * m_al = 0 so DynamicScatter's T-chain is identity:
     *   per-epoch col  ← diffYs/diffYe = wrtChainage
     *   shared col     ← diffXs/diffXe = wrtOffset
     *
     * updateDerivedNorthing() synchronises the arc model from Y (chainage)
     * and the shared BestFitLineIntercept (radial offset) after each JAG3D
     * parameter update, keeping getDerivedEasting()/getNorthing() current.
     */
    static final class ArcDynamicPoint2D extends DynamicPoint2D {

        private final ChiosCircularArcDynamicModel arcModel;

        ArcDynamicPoint2D(String id,
                           ChiosCircularArcDynamicModel arcModel,
                           BestFitLineIntercept offsetParam) {
            // x=0 (unused; JAG3D X slot not meaningful for arc obs)
            // y=chainage (the free per-epoch unknown in JAG3D Y slot)
            // m_al=0 via BestFitLineIntercept("ARC_OFFSET", 0.0, initialOffset)
            super(id, 0.0, arcModel.getChainage(), offsetParam,
                  arcModel.getChainage(), +1, 0, false);
            this.arcModel = arcModel;
        }

        ChiosCircularArcDynamicModel getArcModel() {
            return this.arcModel;
        }

        /**
         * Called by NetworkAdjustment after each correction step.
         * Syncs the arc model's chainage from Y (updated by JAG3D) and
         * propagates the shared offset from BestFitLineIntercept.getValue().
         */
        @Override
        public void updateDerivedNorthing() {
            this.arcModel.setChainage(this.getY());
            this.arcModel.getRadialOffset().setValue(this.getIntercept().getValue());
        }
    }

    // ====================================================================
    // ArcDirectionObservation
    // ====================================================================

    /**
     * Direction observation with one or two arc dynamic endpoints.
     *
     * Overrides diff methods to return arc Jacobian partials (wrtChainage,
     * wrtOffset) rather than plain E/N coordinate partials.  With m_al=0
     * in DynamicScatter, the T-chain maps:
     *   diffYs/diffYe → per-epoch chainage column
     *   diffXs/diffXe → shared offset column
     *
     * getValueAposteriori() computes the predicted direction from arc model
     * derived E/N coordinates, bypassing the base Direction formula which
     * reads getX()/getY() of the arc point (chainage, not easting).
     */
    static final class ArcDirectionObservation extends Direction {

        private final ChiosCircularArcDynamicModel startArcModel; // null if start stable
        private final ChiosCircularArcDynamicModel endArcModel;   // null if end stable
        private final double stableStartE, stableStartN;
        private final double stableEndE, stableEndN;

        /** stable → dynamic */
        ArcDirectionObservation(int id, Point2D stableStart, ArcDynamicPoint2D dynEnd,
                                 double sigma) {
            super(id, stableStart, dynEnd, 0.0, 0.0, 0.0, sigma, 0.0);
            this.startArcModel = null;
            this.endArcModel   = dynEnd.getArcModel();
            this.stableStartE  = stableStart.getY();   // JAG3D Y = Easting
            this.stableStartN  = stableStart.getX();   // JAG3D X = Northing
            this.stableEndE    = 0.0;
            this.stableEndN    = 0.0;
        }

        /** dynamic → stable */
        ArcDirectionObservation(int id, ArcDynamicPoint2D dynStart, Point2D stableEnd,
                                 double sigma) {
            super(id, dynStart, stableEnd, 0.0, 0.0, 0.0, sigma, 0.0);
            this.startArcModel = dynStart.getArcModel();
            this.endArcModel   = null;
            this.stableEndE    = stableEnd.getY();
            this.stableEndN    = stableEnd.getX();
            this.stableStartE  = 0.0;
            this.stableStartN  = 0.0;
        }

        /** dynamic → dynamic (same arc group) */
        ArcDirectionObservation(int id, ArcDynamicPoint2D dynStart, ArcDynamicPoint2D dynEnd,
                                 double sigma) {
            super(id, dynStart, dynEnd, 0.0, 0.0, 0.0, sigma, 0.0);
            this.startArcModel = dynStart.getArcModel();
            this.endArcModel   = dynEnd.getArcModel();
            this.stableStartE  = 0.0;
            this.stableStartN  = 0.0;
            this.stableEndE    = 0.0;
            this.stableEndN    = 0.0;
        }

        @Override
        public double getValueAposteriori() {
            double eA = startArcModel != null
                    ? startArcModel.getDerivedEasting() : stableStartE;
            double nA = startArcModel != null
                    ? startArcModel.getDerivedNorthing() : stableStartN;
            double eB = endArcModel != null
                    ? endArcModel.getDerivedEasting() : stableEndE;
            double nB = endArcModel != null
                    ? endArcModel.getDerivedNorthing() : stableEndN;
            double geom = Math.atan2(eB - eA, nB - nA);
            double ori  = this.getOrientation().getValue();
            return MathExtension.MOD(geom - ori, 2.0 * Math.PI);
        }

        // ---- Jacobian: start arc endpoint --------------------------------

        @Override
        public double diffYs() {
            if (startArcModel == null) return 0.0;   // start is stable
            if (endArcModel == null) {
                // D → S
                return ChiosArcObservationJacobian
                        .directionDynamicToStable(startArcModel, stableEndE, stableEndN)
                        .wrtChainage;
            }
            // D → D: start chainage contribution
            return dirPartialChainage(startArcModel, endArcModel, true);
        }

        @Override
        public double diffXs() {
            if (startArcModel == null) return 0.0;   // start is stable
            if (endArcModel == null) {
                // D → S
                return ChiosArcObservationJacobian
                        .directionDynamicToStable(startArcModel, stableEndE, stableEndN)
                        .wrtOffset;
            }
            // D → D: start offset contribution (does NOT equal wrtSharedOffset alone)
            return dirOffsetPartialStart(startArcModel, endArcModel);
        }

        @Override
        public double diffZs() {
            return 0.0;
        }

        // ---- Jacobian: end arc endpoint ----------------------------------

        @Override
        public double diffYe() {
            if (endArcModel == null) return 0.0;     // end is stable
            if (startArcModel == null) {
                // S → D
                return ChiosArcObservationJacobian
                        .directionStableToDynamic(stableStartE, stableStartN, endArcModel)
                        .wrtChainage;
            }
            // D → D: end chainage contribution
            return dirPartialChainage(startArcModel, endArcModel, false);
        }

        @Override
        public double diffXe() {
            if (endArcModel == null) return 0.0;     // end is stable
            if (startArcModel == null) {
                // S → D
                return ChiosArcObservationJacobian
                        .directionStableToDynamic(stableStartE, stableStartN, endArcModel)
                        .wrtOffset;
            }
            // D → D: end offset contribution
            return dirOffsetPartialEnd(startArcModel, endArcModel);
        }

        @Override
        public double diffZe() {
            return 0.0;
        }

        @Override
        public double diffVerticalDeflectionXs() { return 0.0; }

        @Override
        public double diffVerticalDeflectionYs() { return 0.0; }

        @Override
        public double diffVerticalDeflectionXe() { return 0.0; }

        @Override
        public double diffVerticalDeflectionYe() { return 0.0; }

        // ---- D→D direction helpers (individual endpoint contributions) ----

        private static double dirPartialChainage(
                ChiosCircularArcDynamicModel start,
                ChiosCircularArcDynamicModel end,
                boolean forStart) {
            double e1 = start.getDerivedEasting(), n1 = start.getDerivedNorthing();
            double e2 = end.getDerivedEasting(),   n2 = end.getDerivedNorthing();
            double dE = e2 - e1, dN = n2 - n1;
            double d2 = dE * dE + dN * dN;
            if (forStart) {
                // ∂dir/∂E_start = -dN/d2, ∂dir/∂N_start = dE/d2
                return (-dN / d2) * start.dEastingDChainage()
                     + ( dE / d2) * start.dNorthingDChainage();
            } else {
                // ∂dir/∂E_end = dN/d2, ∂dir/∂N_end = -dE/d2
                return ( dN / d2) * end.dEastingDChainage()
                     + (-dE / d2) * end.dNorthingDChainage();
            }
        }

        private static double dirOffsetPartialStart(
                ChiosCircularArcDynamicModel start,
                ChiosCircularArcDynamicModel end) {
            double e1 = start.getDerivedEasting(), n1 = start.getDerivedNorthing();
            double e2 = end.getDerivedEasting(),   n2 = end.getDerivedNorthing();
            double dE = e2 - e1, dN = n2 - n1;
            double d2 = dE * dE + dN * dN;
            // Start: ∂dir/∂E_start = -dN/d2, ∂dir/∂N_start = dE/d2
            return (-dN / d2) * start.dEastingDOffset()
                 + ( dE / d2) * start.dNorthingDOffset();
        }

        private static double dirOffsetPartialEnd(
                ChiosCircularArcDynamicModel start,
                ChiosCircularArcDynamicModel end) {
            double e1 = start.getDerivedEasting(), n1 = start.getDerivedNorthing();
            double e2 = end.getDerivedEasting(),   n2 = end.getDerivedNorthing();
            double dE = e2 - e1, dN = n2 - n1;
            double d2 = dE * dE + dN * dN;
            // End: ∂dir/∂E_end = dN/d2, ∂dir/∂N_end = -dE/d2
            return ( dN / d2) * end.dEastingDOffset()
                 + (-dE / d2) * end.dNorthingDOffset();
        }
    }

    // ====================================================================
    // ArcDistanceObservation
    // ====================================================================

    /**
     * HorizontalDistance observation with one or two arc dynamic endpoints.
     * Mirrors ArcDirectionObservation but for horizontal distance.
     */
    static final class ArcDistanceObservation extends HorizontalDistance {

        private final ChiosCircularArcDynamicModel startArcModel;
        private final ChiosCircularArcDynamicModel endArcModel;
        private final double stableStartE, stableStartN;
        private final double stableEndE, stableEndN;

        /** stable → dynamic */
        ArcDistanceObservation(int id, Point2D stableStart, ArcDynamicPoint2D dynEnd,
                                double sigma) {
            super(id, stableStart, dynEnd, 0.0, 0.0, 0.0, sigma, 0.0);
            this.startArcModel = null;
            this.endArcModel   = dynEnd.getArcModel();
            this.stableStartE  = stableStart.getY();
            this.stableStartN  = stableStart.getX();
            this.stableEndE    = 0.0;
            this.stableEndN    = 0.0;
        }

        /** dynamic → stable */
        ArcDistanceObservation(int id, ArcDynamicPoint2D dynStart, Point2D stableEnd,
                                double sigma) {
            super(id, dynStart, stableEnd, 0.0, 0.0, 0.0, sigma, 0.0);
            this.startArcModel = dynStart.getArcModel();
            this.endArcModel   = null;
            this.stableEndE    = stableEnd.getY();
            this.stableEndN    = stableEnd.getX();
            this.stableStartE  = 0.0;
            this.stableStartN  = 0.0;
        }

        /** dynamic → dynamic (same arc group) */
        ArcDistanceObservation(int id, ArcDynamicPoint2D dynStart, ArcDynamicPoint2D dynEnd,
                                double sigma) {
            super(id, dynStart, dynEnd, 0.0, 0.0, 0.0, sigma, 0.0);
            this.startArcModel = dynStart.getArcModel();
            this.endArcModel   = dynEnd.getArcModel();
            this.stableStartE  = 0.0;
            this.stableStartN  = 0.0;
            this.stableEndE    = 0.0;
            this.stableEndN    = 0.0;
        }

        @Override
        public double getValueAposteriori() {
            double eA = startArcModel != null
                    ? startArcModel.getDerivedEasting() : stableStartE;
            double nA = startArcModel != null
                    ? startArcModel.getDerivedNorthing() : stableStartN;
            double eB = endArcModel != null
                    ? endArcModel.getDerivedEasting() : stableEndE;
            double nB = endArcModel != null
                    ? endArcModel.getDerivedNorthing() : stableEndN;
            return ChiosArcObservationJacobian.horizontalDistance(eA, nA, eB, nB);
        }

        // ---- Jacobian: start arc endpoint --------------------------------

        @Override
        public double diffYs() {
            if (startArcModel == null) return 0.0;
            if (endArcModel == null) {
                return ChiosArcObservationJacobian
                        .distanceDynamicToStable(startArcModel, stableEndE, stableEndN)
                        .wrtChainage;
            }
            return distPartialChainage(startArcModel, endArcModel, true);
        }

        @Override
        public double diffXs() {
            if (startArcModel == null) return 0.0;
            if (endArcModel == null) {
                return ChiosArcObservationJacobian
                        .distanceDynamicToStable(startArcModel, stableEndE, stableEndN)
                        .wrtOffset;
            }
            return distOffsetPartialStart(startArcModel, endArcModel);
        }

        @Override
        public double diffZs() {
            return 0.0;
        }

        // ---- Jacobian: end arc endpoint ----------------------------------

        @Override
        public double diffYe() {
            if (endArcModel == null) return 0.0;
            if (startArcModel == null) {
                return ChiosArcObservationJacobian
                        .distanceStableToDynamic(stableStartE, stableStartN, endArcModel)
                        .wrtChainage;
            }
            return distPartialChainage(startArcModel, endArcModel, false);
        }

        @Override
        public double diffXe() {
            if (endArcModel == null) return 0.0;
            if (startArcModel == null) {
                return ChiosArcObservationJacobian
                        .distanceStableToDynamic(stableStartE, stableStartN, endArcModel)
                        .wrtOffset;
            }
            return distOffsetPartialEnd(startArcModel, endArcModel);
        }

        @Override
        public double diffZe() {
            return 0.0;
        }

        @Override
        public double diffVerticalDeflectionXs() { return 0.0; }

        @Override
        public double diffVerticalDeflectionYs() { return 0.0; }

        @Override
        public double diffVerticalDeflectionXe() { return 0.0; }

        @Override
        public double diffVerticalDeflectionYe() { return 0.0; }

        // ---- D→D distance helpers ----------------------------------------

        private static double distPartialChainage(
                ChiosCircularArcDynamicModel start,
                ChiosCircularArcDynamicModel end,
                boolean forStart) {
            double e1 = start.getDerivedEasting(), n1 = start.getDerivedNorthing();
            double e2 = end.getDerivedEasting(),   n2 = end.getDerivedNorthing();
            double dE = e2 - e1, dN = n2 - n1;
            double dist = Math.hypot(dE, dN);
            if (forStart) {
                // ∂dist/∂E_start = -dE/dist, ∂dist/∂N_start = -dN/dist
                return (-dE / dist) * start.dEastingDChainage()
                     + (-dN / dist) * start.dNorthingDChainage();
            } else {
                // ∂dist/∂E_end = dE/dist, ∂dist/∂N_end = dN/dist
                return ( dE / dist) * end.dEastingDChainage()
                     + ( dN / dist) * end.dNorthingDChainage();
            }
        }

        private static double distOffsetPartialStart(
                ChiosCircularArcDynamicModel start,
                ChiosCircularArcDynamicModel end) {
            double e1 = start.getDerivedEasting(), n1 = start.getDerivedNorthing();
            double e2 = end.getDerivedEasting(),   n2 = end.getDerivedNorthing();
            double dE = e2 - e1, dN = n2 - n1;
            double dist = Math.hypot(dE, dN);
            return (-dE / dist) * start.dEastingDOffset()
                 + (-dN / dist) * start.dNorthingDOffset();
        }

        private static double distOffsetPartialEnd(
                ChiosCircularArcDynamicModel start,
                ChiosCircularArcDynamicModel end) {
            double e1 = start.getDerivedEasting(), n1 = start.getDerivedNorthing();
            double e2 = end.getDerivedEasting(),   n2 = end.getDerivedNorthing();
            double dE = e2 - e1, dN = n2 - n1;
            double dist = Math.hypot(dE, dN);
            return ( dE / dist) * end.dEastingDOffset()
                 + ( dN / dist) * end.dNorthingDOffset();
        }
    }

    // ====================================================================
    // ArcProject holder
    // ====================================================================

    public static final class ArcProject {
        private final NetworkAdjustment networkAdjustment;
        private final List<Point2D> stablePoints;
        private final List<ArcDynamicPoint2D> dynamicPoints;
        private final BestFitLineIntercept offsetParam;
        private final ChiosCircularArcAlignment arc;

        private ArcProject(NetworkAdjustment networkAdjustment,
                            List<Point2D> stablePoints,
                            List<ArcDynamicPoint2D> dynamicPoints,
                            BestFitLineIntercept offsetParam,
                            ChiosCircularArcAlignment arc) {
            this.networkAdjustment = networkAdjustment;
            this.stablePoints      = Collections.unmodifiableList(stablePoints);
            this.dynamicPoints     = Collections.unmodifiableList(dynamicPoints);
            this.offsetParam       = offsetParam;
            this.arc               = arc;
        }

        public NetworkAdjustment getNetworkAdjustment() { return networkAdjustment; }
        public List<Point2D> getStablePoints()           { return stablePoints; }
        public List<ArcDynamicPoint2D> getDynamicPoints(){ return dynamicPoints; }
        public BestFitLineIntercept getOffsetParam()      { return offsetParam; }
        public ChiosCircularArcAlignment getArc()         { return arc; }
    }

    // ====================================================================
    // Factory method
    // ====================================================================

    /**
     * Creates a synthetic CCW circular arc project:
     *   Arc: centre (1000, 2000), R=100 m, CCW, start=0 (East), sweep=π/2
     *   Stable: S1=(1500,2000), S2=(1000,2300) — reference (datum) points
     *   Dynamic: D1 (s=L/4), D2 (s=L/2), D3 (s=3L/4) on the nominal arc (d=0)
     *   Observations (exact geometry → zero initial residuals):
     *     Direction:    S1→D1, S1→D2, S1→D3, D1→S2
     *     HorizDist:    S1→D1, S1→D2, S1→D3, D1→D2, D2→S1
     *
     * Unknowns: [s1, s2, s3, d] — 4 columns
     * Observations: 9 → redundancy = 5
     */
    public static ArcProject createCCWArcProject() {
        // Arc geometry
        ChiosCircularArcAlignment arc = ChiosCircularArcAlignment.fromStartAndSweep(
                "TEST_ARC", CENTER_E, CENTER_N, RADIUS, 0.0,
                ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE, SWEEP);

        // Shared radial offset: m_al=0 means T-chain is identity for diffXs→col_d
        ChiosArcRadialOffset sharedArcOffset = new ChiosArcRadialOffset("TEST_ARC", INITIAL_OFFSET);
        BestFitLineIntercept offsetParam =
                new BestFitLineIntercept("TEST_ARC", 0.0, INITIAL_OFFSET);

        // Arc dynamic models (one per epoch)
        ChiosCircularArcDynamicModel model1 =
                new ChiosCircularArcDynamicModel(arc, S1_CHAINAGE, sharedArcOffset);
        ChiosCircularArcDynamicModel model2 =
                new ChiosCircularArcDynamicModel(arc, S2_CHAINAGE, sharedArcOffset);
        ChiosCircularArcDynamicModel model3 =
                new ChiosCircularArcDynamicModel(arc, S3_CHAINAGE, sharedArcOffset);

        // Arc dynamic points (Y=chainage, shared offset via offsetParam)
        ArcDynamicPoint2D D1 = new ArcDynamicPoint2D("ARC_D1", model1, offsetParam);
        ArcDynamicPoint2D D2 = new ArcDynamicPoint2D("ARC_D2", model2, offsetParam);
        ArcDynamicPoint2D D3 = new ArcDynamicPoint2D("ARC_D3", model3, offsetParam);

        // Stable reference points (JAG3D: x=Northing, y=Easting)
        Point2D S1 = new Point2D("ARC_S1", STABLE1_N, STABLE1_E);
        Point2D S2 = new Point2D("ARC_S2", STABLE2_N, STABLE2_E);
        S1.setStdXApriori(0.001); S1.setStdYApriori(0.001);
        S2.setStdXApriori(0.001); S2.setStdYApriori(0.001);

        // Observation groups
        DirectionGroup dirGroup   = new DirectionGroup(1);
        HorizontalDistanceGroup distGroup = new HorizontalDistanceGroup(2);

        // Create observations (constructor links obs to start/end points)
        double sigma = 0.001;
        int obsId = 1;

        // Directions
        ArcDirectionObservation dirS1D1 = makeDir(dirGroup, obsId++, S1, D1, sigma);
        ArcDirectionObservation dirS1D2 = makeDir(dirGroup, obsId++, S1, D2, sigma);
        ArcDirectionObservation dirS1D3 = makeDir(dirGroup, obsId++, S1, D3, sigma);
        ArcDirectionObservation dirD1S2 = makeDir(dirGroup, obsId++, D1, S2, sigma);

        // Distances
        ArcDistanceObservation distS1D1 = makeDist(distGroup, obsId++, S1, D1, sigma);
        ArcDistanceObservation distS1D2 = makeDist(distGroup, obsId++, S1, D2, sigma);
        ArcDistanceObservation distS1D3 = makeDist(distGroup, obsId++, S1, D3, sigma);
        ArcDistanceObservation distD1D2 = makeDist(distGroup, obsId++, D1, D2, sigma);  // D→D
        ArcDistanceObservation distD2S1 = makeDist(distGroup, obsId++, D2, S1, sigma);

        // Link shared offset to each arc observation (so offsetParam.getObservations() is populated)
        linkOffset(offsetParam, dirS1D1, dirS1D2, dirS1D3, dirD1S2);
        linkOffset(offsetParam, distS1D1, distS1D2, distS1D3, distD1D2, distD2S1);

        // Build network
        NetworkAdjustment network = new NetworkAdjustment();

        // Reference points (datum; col=-1, not unknowns)
        if (!network.addReferencePoint(S1, null))
            throw new IllegalStateException("S1 not accepted as reference");
        if (!network.addReferencePoint(S2, null))
            throw new IllegalStateException("S2 not accepted as reference");

        // Arc dynamic points (each contributes 1 chainage column)
        if (!network.addNewPoint(D1, null))
            throw new IllegalStateException("D1 not accepted: need >= 2 observations");
        if (!network.addNewPoint(D2, null))
            throw new IllegalStateException("D2 not accepted: need >= 2 observations");
        if (!network.addNewPoint(D3, null))
            throw new IllegalStateException("D3 not accepted: need >= 2 observations");

        // Shared radial offset (1 column)
        if (!network.addAdditionalUnknownParameter(offsetParam))
            throw new IllegalStateException("offsetParam not accepted");

        // Build result
        List<Point2D> stableList = new ArrayList<Point2D>();
        stableList.add(S1);
        stableList.add(S2);

        List<ArcDynamicPoint2D> dynamicList = new ArrayList<ArcDynamicPoint2D>();
        dynamicList.add(D1);
        dynamicList.add(D2);
        dynamicList.add(D3);

        return new ArcProject(network, stableList, dynamicList, offsetParam, arc);
    }

    // ====================================================================
    // Private helpers
    // ====================================================================

    private static ArcDirectionObservation makeDir(
            DirectionGroup group, int id, Point2D start, ArcDynamicPoint2D end, double sigma) {
        ArcDirectionObservation obs = new ArcDirectionObservation(id, start, end, sigma);
        group.add(obs);
        obs.setValueApriori(obs.getValueAposteriori());
        return obs;
    }

    private static ArcDirectionObservation makeDir(
            DirectionGroup group, int id, ArcDynamicPoint2D start, Point2D end, double sigma) {
        ArcDirectionObservation obs = new ArcDirectionObservation(id, start, end, sigma);
        group.add(obs);
        obs.setValueApriori(obs.getValueAposteriori());
        return obs;
    }

    // Used for D→D direction if needed (not in current factory but left for completeness)
    @SuppressWarnings("unused")
    private static ArcDirectionObservation makeDir(
            DirectionGroup group, int id,
            ArcDynamicPoint2D start, ArcDynamicPoint2D end, double sigma) {
        ArcDirectionObservation obs = new ArcDirectionObservation(id, start, end, sigma);
        group.add(obs);
        obs.setValueApriori(obs.getValueAposteriori());
        return obs;
    }

    private static ArcDistanceObservation makeDist(
            HorizontalDistanceGroup group, int id, Point2D start, ArcDynamicPoint2D end, double sigma) {
        ArcDistanceObservation obs = new ArcDistanceObservation(id, start, end, sigma);
        group.add(obs);
        obs.setValueApriori(obs.getValueAposteriori());
        return obs;
    }

    private static ArcDistanceObservation makeDist(
            HorizontalDistanceGroup group, int id, ArcDynamicPoint2D start, Point2D end, double sigma) {
        ArcDistanceObservation obs = new ArcDistanceObservation(id, start, end, sigma);
        group.add(obs);
        obs.setValueApriori(obs.getValueAposteriori());
        return obs;
    }

    private static ArcDistanceObservation makeDist(
            HorizontalDistanceGroup group, int id,
            ArcDynamicPoint2D start, ArcDynamicPoint2D end, double sigma) {
        ArcDistanceObservation obs = new ArcDistanceObservation(id, start, end, sigma);
        group.add(obs);
        obs.setValueApriori(obs.getValueAposteriori());
        return obs;
    }

    private static void linkOffset(BestFitLineIntercept offsetParam,
                                    org.applied_geodesy.adjustment.network.observation.Observation... obs) {
        for (org.applied_geodesy.adjustment.network.observation.Observation o : obs) {
            // Link observation to offsetParam once (D2D: start & end share same param,
            // but one link per observation is sufficient for getJacobiMatrix scatter)
            offsetParam.setObservation(o);
        }
    }

    /**
     * Package-private factory entry point for the raw-network preview adapter.
     * Constructs an ArcProject from externally assembled components.
     * Only for use within the chios package.
     */
    static ArcProject buildFromComponents(
            ChiosCircularArcAlignment arc,
            List<Point2D> stablePoints,
            List<ArcDynamicPoint2D> dynamicPoints,
            BestFitLineIntercept offsetParam,
            NetworkAdjustment network) {
        return new ArcProject(network, stablePoints, dynamicPoints, offsetParam, arc);
    }
}
