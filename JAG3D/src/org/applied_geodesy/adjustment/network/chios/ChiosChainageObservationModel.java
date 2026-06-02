/***********************************************************************
 * CHIOS Stage 10A: isolated straight-line chainage observation model.
 *
 * Straight-line group relation:
 *   N_ref = m_al * E_ref + bHat
 *   N_k   = m_al * E_k   + bHat
 *   movement = sigma * signedDistance((E_ref,N_ref), (E_k,N_k))
 *   predicted chainage/num = movement / dynamicConstantPerMillimeter
 *
 * bHat is part of the endpoint construction but cancels in the same-line
 * difference, so the analytical bHat partial is exactly zero.
 *
 * Stage 12: the ChiosAlignment overload uses getDerivedNorthing() and
 * getChainage() from the interface so that the model is no longer coupled
 * to the straight-line AlignmentParameters fields directly.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosChainageObservationModel {
	private ChiosChainageObservationModel() {
	}

	public static Evaluation evaluate(
			double alignmentSlope,
			double bHat,
			double referenceEasting,
			double targetEasting,
			double observedChainageValue,
			double dynamicConstantPerMillimeter,
			int sideSign) {
		validate(alignmentSlope, "alignmentSlope");
		validate(bHat, "bHat");
		validate(referenceEasting, "referenceEasting");
		validate(targetEasting, "targetEasting");
		validate(observedChainageValue, "observedChainageValue");
		validate(dynamicConstantPerMillimeter, "dynamicConstantPerMillimeter");
		if (dynamicConstantPerMillimeter == 0.0)
			throw new IllegalArgumentException("Dynamic constant must not be zero");
		if (sideSign != -1 && sideSign != +1)
			throw new IllegalArgumentException("Side sign must be -1 or +1");

		double referenceNorthing = alignmentSlope * referenceEasting + bHat;
		double targetNorthing = alignmentSlope * targetEasting + bHat;
		double deltaEasting = targetEasting - referenceEasting;
		double deltaNorthing = targetNorthing - referenceNorthing;
		double alignmentScale = Math.hypot(1.0, alignmentSlope);
		double predictedMovement = sideSign * signedDistance(deltaEasting, deltaNorthing);
		double predictedChainageValue = predictedMovement / dynamicConstantPerMillimeter;
		double observedMovement = observedChainageValue * dynamicConstantPerMillimeter;
		double residual = predictedChainageValue - observedChainageValue;
		double movementResidual = predictedMovement - observedMovement;

		double dChainageDEref = -sideSign * alignmentScale / dynamicConstantPerMillimeter;
		double dChainageDEk = sideSign * alignmentScale / dynamicConstantPerMillimeter;
		Partials partials = new Partials(
				dChainageDEref,
				dChainageDEk,
				0.0,
				-sideSign * alignmentScale,
				sideSign * alignmentScale,
				0.0);

		return new Evaluation(
				referenceNorthing,
				targetNorthing,
				predictedMovement,
				observedMovement,
				predictedChainageValue,
				observedChainageValue,
				residual,
				movementResidual,
				partials);
	}

	/**
	 * Evaluates the chainage observation model through the ChiosAlignment
	 * interface.  Uses getDerivedNorthing() and getChainage() so that the
	 * model is not coupled to straight-line AlignmentParameters fields.
	 *
	 * For any straight-line alignment the results are numerically equivalent
	 * to evaluate(alignmentSlope, bHat, ...).  The alignment scale for the
	 * Jacobian partials is derived as |ΔChainage / ΔEasting|, which equals
	 * hypot(1, malSlope) for a straight-line alignment.
	 *
	 * @param alignment                    the alignment geometry (must not be null)
	 * @param referenceEasting             JAG3D Y of the reference dynamic point
	 * @param targetEasting                JAG3D Y of the target dynamic point
	 * @param observedChainageValue        observed Δnum reading
	 * @param dynamicConstantPerMillimeter mm of movement per unit of num
	 * @param sideSign                     +1 north side, -1 south side
	 */
	public static Evaluation evaluate(
			ChiosAlignment alignment,
			double referenceEasting,
			double targetEasting,
			double observedChainageValue,
			double dynamicConstantPerMillimeter,
			int sideSign) {
		if (alignment == null)
			throw new IllegalArgumentException("alignment must not be null");
		validate(referenceEasting, "referenceEasting");
		validate(targetEasting, "targetEasting");
		validate(observedChainageValue, "observedChainageValue");
		validate(dynamicConstantPerMillimeter, "dynamicConstantPerMillimeter");
		if (dynamicConstantPerMillimeter == 0.0)
			throw new IllegalArgumentException("Dynamic constant must not be zero");
		if (sideSign != -1 && sideSign != +1)
			throw new IllegalArgumentException("Side sign must be -1 or +1");

		double referenceNorthing = alignment.getDerivedNorthing(referenceEasting);
		double targetNorthing = alignment.getDerivedNorthing(targetEasting);
		double referenceChainage = alignment.getChainage(referenceNorthing, referenceEasting);
		double targetChainage = alignment.getChainage(targetNorthing, targetEasting);

		double deltaChainage = targetChainage - referenceChainage;
		double deltaEasting = targetEasting - referenceEasting;
		// Arc-length rate w.r.t. the free coordinate; equals hypot(1, malSlope)
		// for a straight-line alignment.
		double alignmentScale = Math.abs(deltaChainage / deltaEasting);

		double predictedMovement = sideSign * deltaChainage;
		double predictedChainageValue = predictedMovement / dynamicConstantPerMillimeter;
		double observedMovement = observedChainageValue * dynamicConstantPerMillimeter;
		double residual = predictedChainageValue - observedChainageValue;
		double movementResidual = predictedMovement - observedMovement;
		Partials partials = new Partials(
				-sideSign * alignmentScale / dynamicConstantPerMillimeter,
				 sideSign * alignmentScale / dynamicConstantPerMillimeter,
				 0.0,
				-sideSign * alignmentScale,
				 sideSign * alignmentScale,
				 0.0);
		return new Evaluation(
				referenceNorthing,
				targetNorthing,
				predictedMovement,
				observedMovement,
				predictedChainageValue,
				observedChainageValue,
				residual,
				movementResidual,
				partials);
	}

	private static void validate(double value, String name) {
		if (!Double.isFinite(value))
			throw new IllegalArgumentException(name + " must be finite");
	}

	private static double signedDistance(double deltaEasting, double deltaNorthing) {
		return Math.copySign(Math.hypot(deltaEasting, deltaNorthing), deltaEasting);
	}

	public static final class Evaluation {
		private final double referenceNorthing;
		private final double targetNorthing;
		private final double predictedMovement;
		private final double observedMovement;
		private final double predictedChainageValue;
		private final double observedChainageValue;
		private final double residual;
		private final double movementResidual;
		private final Partials partials;

		private Evaluation(
				double referenceNorthing,
				double targetNorthing,
				double predictedMovement,
				double observedMovement,
				double predictedChainageValue,
				double observedChainageValue,
				double residual,
				double movementResidual,
				Partials partials) {
			this.referenceNorthing = referenceNorthing;
			this.targetNorthing = targetNorthing;
			this.predictedMovement = predictedMovement;
			this.observedMovement = observedMovement;
			this.predictedChainageValue = predictedChainageValue;
			this.observedChainageValue = observedChainageValue;
			this.residual = residual;
			this.movementResidual = movementResidual;
			this.partials = partials;
		}

		public double getReferenceNorthing() {
			return this.referenceNorthing;
		}

		public double getTargetNorthing() {
			return this.targetNorthing;
		}

		public double getPredictedMovement() {
			return this.predictedMovement;
		}

		public double getObservedMovement() {
			return this.observedMovement;
		}

		public double getPredictedChainageValue() {
			return this.predictedChainageValue;
		}

		public double getObservedChainageValue() {
			return this.observedChainageValue;
		}

		public double getResidual() {
			return this.residual;
		}

		public double getMovementResidual() {
			return this.movementResidual;
		}

		public Partials getPartials() {
			return this.partials;
		}
	}

	public static final class Partials {
		private final double residualWrtReferenceEasting;
		private final double residualWrtTargetEasting;
		private final double residualWrtBHat;
		private final double movementResidualWrtReferenceEasting;
		private final double movementResidualWrtTargetEasting;
		private final double movementResidualWrtBHat;

		private Partials(
				double residualWrtReferenceEasting,
				double residualWrtTargetEasting,
				double residualWrtBHat,
				double movementResidualWrtReferenceEasting,
				double movementResidualWrtTargetEasting,
				double movementResidualWrtBHat) {
			this.residualWrtReferenceEasting = residualWrtReferenceEasting;
			this.residualWrtTargetEasting = residualWrtTargetEasting;
			this.residualWrtBHat = residualWrtBHat;
			this.movementResidualWrtReferenceEasting = movementResidualWrtReferenceEasting;
			this.movementResidualWrtTargetEasting = movementResidualWrtTargetEasting;
			this.movementResidualWrtBHat = movementResidualWrtBHat;
		}

		public double getResidualWrtReferenceEasting() {
			return this.residualWrtReferenceEasting;
		}

		public double getResidualWrtTargetEasting() {
			return this.residualWrtTargetEasting;
		}

		public double getResidualWrtBHat() {
			return this.residualWrtBHat;
		}

		public double getMovementResidualWrtReferenceEasting() {
			return this.movementResidualWrtReferenceEasting;
		}

		public double getMovementResidualWrtTargetEasting() {
			return this.movementResidualWrtTargetEasting;
		}

		public double getMovementResidualWrtBHat() {
			return this.movementResidualWrtBHat;
		}
	}
}
