/***********************************************************************
 * CHIOS Stage 10B: live chainage observation for the JAG3D adjustment.
 *
 * Encodes one chainage reading between two DynamicPoint2D endpoints on the
 * same straight-line group.  The predicted value follows the model in
 * ChiosChainageObservationModel:
 *
 *   predicted = sigma * hypot(1, m_al) * (E_target - E_ref) / deltaPerMm
 *
 * bHat cancels in the difference and carries a zero partial — the CHIOS
 * scatter places 0 in the shared intercept column automatically.
 *
 * CONVENTION (inherited from DynamicPoint2D):
 *   JAG3D X = Northing (derived),  JAG3D Y = Easting (free unknown)
 *   diffYs / diffYe → Easting partials
 *   diffXs / diffXe → 0  (Northing partial = 0 because bHat cancels)
 *
 * The default Observation implementations diffYe() = -diffYs() and
 * diffXe() = -diffXs() are mathematically correct here:
 *   dChainageDEk = +sigma*scale/deltaPerMm = -dChainageDEref ✓
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import org.applied_geodesy.adjustment.network.ObservationType;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;

public class ChiosChainageObservation extends Observation {

	private final double dynamicConstantPerMillimeter;
	private final int sideSign;

	/**
	 * @param id                          unique observation ID
	 * @param referencePoint              start / reference DynamicPoint2D
	 * @param targetPoint                 end / target DynamicPoint2D
	 * @param observedChainageValue       observed Δnum reading
	 * @param dynamicConstantPerMillimeter mm of movement per unit of num
	 * @param sideSign                    +1 north side, -1 south side
	 * @param sigma                       a-priori standard deviation
	 */
	public ChiosChainageObservation(
			int id,
			DynamicPoint2D referencePoint,
			DynamicPoint2D targetPoint,
			double observedChainageValue,
			double dynamicConstantPerMillimeter,
			int sideSign,
			double sigma) {
		super(id,
		      requireSameIntercept(referencePoint, targetPoint, dynamicConstantPerMillimeter, sideSign),
		      targetPoint,
		      0.0, 0.0,
		      observedChainageValue,
		      sigma,
		      0.0);
		this.dynamicConstantPerMillimeter = dynamicConstantPerMillimeter;
		this.sideSign = sideSign;
	}

	/**
	 * Pre-super validator: validates all inputs before the parent constructor
	 * links the observation to the points.  Returns refPoint on success so it
	 * can be forwarded as the startPoint argument to super().
	 */
	private static DynamicPoint2D requireSameIntercept(
			DynamicPoint2D refPoint,
			DynamicPoint2D tgtPoint,
			double dynamicConstantPerMillimeter,
			int sideSign) {
		if (dynamicConstantPerMillimeter == 0.0)
			throw new IllegalArgumentException(
				"ChiosChainageObservation: dynamicConstantPerMillimeter must not be zero");
		if (!Double.isFinite(dynamicConstantPerMillimeter))
			throw new IllegalArgumentException(
				"ChiosChainageObservation: dynamicConstantPerMillimeter must be finite");
		if (sideSign != -1 && sideSign != +1)
			throw new IllegalArgumentException(
				"ChiosChainageObservation: sideSign must be -1 or +1, got " + sideSign);
		if (refPoint.getIntercept() != tgtPoint.getIntercept())
			throw new IllegalArgumentException(
				"ChiosChainageObservation: reference point '" + refPoint.getName()
				+ "' (alignment '" + refPoint.getIntercept().getGroupId() + "')"
				+ " and target point '" + tgtPoint.getName()
				+ "' (alignment '" + tgtPoint.getIntercept().getGroupId() + "')"
				+ " must share the same BestFitLineIntercept");
		return refPoint;
	}

	/**
	 * Predicted chainage value from current Easting coordinates.
	 *
	 * Uses: sideSign * hypot(1, m_al) * (E_target - E_ref) / deltaPerMm
	 * bHat does not appear here — it cancels in the Easting difference.
	 */
	@Override
	public double getValueAposteriori() {
		DynamicPoint2D refPoint = (DynamicPoint2D)this.getStartPoint();
		DynamicPoint2D tgtPoint = (DynamicPoint2D)this.getEndPoint();
		double mal = refPoint.getMalSlope();
		double eRef    = refPoint.getY();   // JAG3D Y = Easting
		double eTarget = tgtPoint.getY();
		double alignmentScale = Math.hypot(1.0, mal);
		double predictedMovement = this.sideSign * alignmentScale * (eTarget - eRef);
		return predictedMovement / this.dynamicConstantPerMillimeter;
	}

	/** ∂chainage/∂E_ref = -sigma * hypot(1,m) / deltaPerMm */
	@Override
	public double diffYs() {
		DynamicPoint2D refPoint = (DynamicPoint2D)this.getStartPoint();
		double mal = refPoint.getMalSlope();
		return -this.sideSign * Math.hypot(1.0, mal) / this.dynamicConstantPerMillimeter;
	}

	/** ∂chainage/∂N_ref = 0  (bHat cancels in the difference) */
	@Override
	public double diffXs() {
		return 0.0;
	}

	/** Not a 3-D observation. */
	@Override
	public double diffZs() {
		return 0.0;
	}

	/** No vertical-deflection dependence. */
	@Override
	public double diffVerticalDeflectionXs() {
		return 0.0;
	}

	/** No vertical-deflection dependence. */
	@Override
	public double diffVerticalDeflectionYs() {
		return 0.0;
	}

	/** No vertical-deflection dependence. */
	@Override
	public double diffVerticalDeflectionXe() {
		return 0.0;
	}

	/** No vertical-deflection dependence. */
	@Override
	public double diffVerticalDeflectionYe() {
		return 0.0;
	}

	/**
	 * Reuse the HORIZONTAL_DISTANCE variance-component bucket.
	 * A new ObservationType enum constant would require changes to
	 * VarianceComponentType that are out of scope for Stage 10B.
	 */
	@Override
	public ObservationType getObservationType() {
		return ObservationType.HORIZONTAL_DISTANCE;
	}

	public double getDynamicConstantPerMillimeter() {
		return this.dynamicConstantPerMillimeter;
	}

	public int getSideSign() {
		return this.sideSign;
	}
}
