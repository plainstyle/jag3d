/***********************************************************************
 * CHIOS Stage 14B: circular arc observation Jacobian via chain rule.
 *
 * Computes partial derivatives of geodetic observations (Direction,
 * HorizontalDistance) with respect to the circular arc dynamic unknowns:
 *   - per-epoch chainage s_k  (ChiosCircularArcDynamicModel.getChainage())
 *   - shared radial offset d  (ChiosArcRadialOffset.getValue())
 *
 * Chain rule for observation f and dynamic arc point p:
 *   ∂f/∂s_k = (∂f/∂E_p)·(∂E_p/∂s_k) + (∂f/∂N_p)·(∂N_p/∂s_k)
 *   ∂f/∂d   = (∂f/∂E_p)·(∂E_p/∂d)   + (∂f/∂N_p)·(∂N_p/∂d)
 *
 * The coordinate partials (∂E/∂s, ∂N/∂s, ∂E/∂d, ∂N/∂d) come directly from
 * ChiosCircularArcDynamicModel.  The observation-level partials (∂f/∂E, ∂f/∂N)
 * are the standard geodetic expressions:
 *
 *   Direction θ = atan2(ΔE, ΔN)  [clockwise-from-north azimuth; A=start, B=end]:
 *     ΔE=E_B−E_A, ΔN=N_B−N_A, D²=ΔE²+ΔN²
 *     ∂θ/∂E_A = −ΔN/D²,   ∂θ/∂N_A = ΔE/D²
 *     ∂θ/∂E_B =  ΔN/D²,   ∂θ/∂N_B = −ΔE/D²
 *
 *   HorizontalDistance dist = hypot(ΔE, ΔN):
 *     ∂dist/∂E_A = −ΔE/dist,  ∂dist/∂N_A = −ΔN/dist
 *     ∂dist/∂E_B =  ΔE/dist,  ∂dist/∂N_B =  ΔN/dist
 *
 * For dynamic-to-dynamic observations (both endpoints on the same arc group),
 * the shared offset partial accumulates contributions from BOTH endpoints:
 *   ∂f/∂d = [start contribution] + [end contribution]
 *
 * A key geometric result: for direction observations between two points on
 * the SAME circular arc with a shared radial offset, ∂θ/∂d = 0 exactly.
 * Direction is scale-invariant: perturbing d rescales both position vectors
 * from the arc centre identically, leaving the direction between them unchanged.
 * Distance observations do NOT share this property — ∂dist/∂d ≠ 0 in general.
 *
 * PRODUCTION SAFETY: Stage 14B mathematical validation only.
 * NOT wired into the JAG3D adjustment solver or production workflow.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosArcObservationJacobian {

    private ChiosArcObservationJacobian() {}

    // ---- Observation value functions --------------------------------------

    /** Direction (clockwise-from-north azimuth) from A=(eA,nA) to B=(eB,nB). */
    public static double direction(double eA, double nA, double eB, double nB) {
        return Math.atan2(eB - eA, nB - nA);
    }

    /** Horizontal distance from A=(eA,nA) to B=(eB,nB). */
    public static double horizontalDistance(double eA, double nA, double eB, double nB) {
        return Math.hypot(eB - eA, nB - nA);
    }

    // ---- Result types ----------------------------------------------------

    /** Jacobian row for one dynamic endpoint: [∂obs/∂s_k, ∂obs/∂d]. */
    public static final class OneDynamic {
        public final double wrtChainage;
        public final double wrtOffset;

        private OneDynamic(double wrtChainage, double wrtOffset) {
            this.wrtChainage = wrtChainage;
            this.wrtOffset   = wrtOffset;
        }
    }

    /**
     * Jacobian row for dynamic-to-dynamic (same arc group):
     * [∂obs/∂s_start, ∂obs/∂s_end, ∂obs/∂d_shared].
     */
    public static final class TwoDynamic {
        public final double wrtStartChainage;
        public final double wrtEndChainage;
        /** Combined offset partial: start contribution + end contribution. */
        public final double wrtSharedOffset;

        private TwoDynamic(double wrtStartChainage, double wrtEndChainage, double wrtSharedOffset) {
            this.wrtStartChainage = wrtStartChainage;
            this.wrtEndChainage   = wrtEndChainage;
            this.wrtSharedOffset  = wrtSharedOffset;
        }
    }

    // ---- Direction: stable → dynamic ------------------------------------

    /**
     * Partials of direction(stableStart → arcEnd) w.r.t. (s_end, d_end).
     * ΔE=E_end−stableE, ΔN=N_end−stableN
     * ∂θ/∂E_end = ΔN/D², ∂θ/∂N_end = −ΔE/D²
     */
    public static OneDynamic directionStableToDynamic(
            double stableE, double stableN,
            ChiosCircularArcDynamicModel endModel) {
        double e2 = endModel.getDerivedEasting(), n2 = endModel.getDerivedNorthing();
        double dE = e2 - stableE, dN = n2 - stableN;
        double d2 = dE * dE + dN * dN;
        return computeOneDynamic(dN / d2, -dE / d2, endModel);
    }

    // ---- Direction: dynamic → stable ------------------------------------

    /**
     * Partials of direction(arcStart → stableEnd) w.r.t. (s_start, d_start).
     * ΔE=stableE−E_start, ΔN=stableN−N_start
     * ∂θ/∂E_start = −ΔN/D², ∂θ/∂N_start = ΔE/D²
     */
    public static OneDynamic directionDynamicToStable(
            ChiosCircularArcDynamicModel startModel,
            double stableE, double stableN) {
        double e1 = startModel.getDerivedEasting(), n1 = startModel.getDerivedNorthing();
        double dE = stableE - e1, dN = stableN - n1;
        double d2 = dE * dE + dN * dN;
        return computeOneDynamic(-dN / d2, dE / d2, startModel);
    }

    // ---- Direction: dynamic → dynamic (same arc group) ------------------

    /**
     * Partials of direction(arcStart → arcEnd) w.r.t. (s_start, s_end, d_shared).
     * Both models must share the same ChiosArcRadialOffset instance (same group).
     * Note: wrtSharedOffset is always exactly zero (direction is scale-invariant).
     */
    public static TwoDynamic directionDynamicToDynamic(
            ChiosCircularArcDynamicModel startModel,
            ChiosCircularArcDynamicModel endModel) {
        requireSameGroup(startModel, endModel);
        double e1 = startModel.getDerivedEasting(), n1 = startModel.getDerivedNorthing();
        double e2 = endModel.getDerivedEasting(),   n2 = endModel.getDerivedNorthing();
        double dE = e2 - e1, dN = n2 - n1;
        double d2 = dE * dE + dN * dN;
        return computeTwoDynamic(-dN / d2, dE / d2, startModel, dN / d2, -dE / d2, endModel);
    }

    // ---- HorizontalDistance: stable → dynamic ---------------------------

    /**
     * Partials of dist(stableStart → arcEnd) w.r.t. (s_end, d_end).
     * ∂dist/∂E_end = ΔE/dist, ∂dist/∂N_end = ΔN/dist
     */
    public static OneDynamic distanceStableToDynamic(
            double stableE, double stableN,
            ChiosCircularArcDynamicModel endModel) {
        double e2 = endModel.getDerivedEasting(), n2 = endModel.getDerivedNorthing();
        double dE = e2 - stableE, dN = n2 - stableN;
        double dist = Math.hypot(dE, dN);
        return computeOneDynamic(dE / dist, dN / dist, endModel);
    }

    // ---- HorizontalDistance: dynamic → stable ---------------------------

    /**
     * Partials of dist(arcStart → stableEnd) w.r.t. (s_start, d_start).
     * ∂dist/∂E_start = −ΔE/dist, ∂dist/∂N_start = −ΔN/dist
     */
    public static OneDynamic distanceDynamicToStable(
            ChiosCircularArcDynamicModel startModel,
            double stableE, double stableN) {
        double e1 = startModel.getDerivedEasting(), n1 = startModel.getDerivedNorthing();
        double dE = stableE - e1, dN = stableN - n1;
        double dist = Math.hypot(dE, dN);
        return computeOneDynamic(-dE / dist, -dN / dist, startModel);
    }

    // ---- HorizontalDistance: dynamic → dynamic (same arc group) ---------

    /**
     * Partials of dist(arcStart → arcEnd) w.r.t. (s_start, s_end, d_shared).
     * Both models must share the same ChiosArcRadialOffset instance (same group).
     */
    public static TwoDynamic distanceDynamicToDynamic(
            ChiosCircularArcDynamicModel startModel,
            ChiosCircularArcDynamicModel endModel) {
        requireSameGroup(startModel, endModel);
        double e1 = startModel.getDerivedEasting(), n1 = startModel.getDerivedNorthing();
        double e2 = endModel.getDerivedEasting(),   n2 = endModel.getDerivedNorthing();
        double dE = e2 - e1, dN = n2 - n1;
        double dist = Math.hypot(dE, dN);
        return computeTwoDynamic(-dE / dist, -dN / dist, startModel, dE / dist, dN / dist, endModel);
    }

    // ---- Private helpers ------------------------------------------------

    private static OneDynamic computeOneDynamic(
            double dObs_dE, double dObs_dN, ChiosCircularArcDynamicModel model) {
        double wrtS = dObs_dE * model.dEastingDChainage() + dObs_dN * model.dNorthingDChainage();
        double wrtD = dObs_dE * model.dEastingDOffset()   + dObs_dN * model.dNorthingDOffset();
        return new OneDynamic(wrtS, wrtD);
    }

    private static TwoDynamic computeTwoDynamic(
            double dObs_dE1, double dObs_dN1, ChiosCircularArcDynamicModel start,
            double dObs_dE2, double dObs_dN2, ChiosCircularArcDynamicModel end) {
        double wrtS1 = dObs_dE1 * start.dEastingDChainage() + dObs_dN1 * start.dNorthingDChainage();
        double wrtS2 = dObs_dE2 * end.dEastingDChainage()   + dObs_dN2 * end.dNorthingDChainage();
        double wrtD  = (dObs_dE1 * start.dEastingDOffset() + dObs_dN1 * start.dNorthingDOffset())
                     + (dObs_dE2 * end.dEastingDOffset()   + dObs_dN2 * end.dNorthingDOffset());
        return new TwoDynamic(wrtS1, wrtS2, wrtD);
    }

    private static void requireSameGroup(
            ChiosCircularArcDynamicModel a, ChiosCircularArcDynamicModel b) {
        if (a.getRadialOffset() != b.getRadialOffset())
            throw new IllegalArgumentException(
                    "Dynamic-to-dynamic Jacobian requires models sharing the same "
                    + "ChiosArcRadialOffset instance (same arc group)");
    }
}
