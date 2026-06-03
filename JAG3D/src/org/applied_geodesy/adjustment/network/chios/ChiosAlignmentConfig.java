/***********************************************************************
 * CHIOS Stage 13B: typed alignment configuration descriptor.
 *
 * Immutable configuration model that can represent more than one kind of
 * CHIOS alignment geometry:
 *
 *   - STRAIGHT_LINE  (existing VPW300 best-fit-line model)
 *   - CIRCULAR_ARC   (Stage 13A circular arc geometry foundation)
 *
 * This descriptor is the single, explicit configuration carrier consumed
 * by {@link ChiosAlignmentRegistry} to build live {@link ChiosAlignment}
 * instances. It does not introduce a parallel configuration system: it
 * reuses the existing {@link ChiosAlignment} abstraction, the existing
 * straight-line {@link ChiosStraightProjectSpec.AlignmentParameters}
 * parameter set, and the existing circular arc geometry. There is no
 * implicit VPW300 default; every field must be supplied explicitly.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosAlignmentConfig {

	public enum Kind {
		STRAIGHT_LINE,
		CIRCULAR_ARC;

		/**
		 * Parses an alignment kind token.
		 *
		 * @throws IllegalArgumentException if the token is null/empty (missing
		 *         alignment type) or does not match a known alignment type.
		 */
		public static Kind fromToken(String token) {
			if (token == null || token.trim().isEmpty())
				throw new IllegalArgumentException("CHIOS alignment type must not be empty");
			try {
				return Kind.valueOf(token.trim());
			}
			catch (IllegalArgumentException e) {
				throw new IllegalArgumentException("Unknown CHIOS alignment type: " + token.trim());
			}
		}
	}

	private final Kind kind;
	private final String alignmentName;

	// Straight-line parameters.
	private final double malSlope;
	private final double intercept;
	private final double fixedPierNum;
	private final double expansionGap;

	// Circular arc parameters.
	private final double centerEasting;
	private final double centerNorthing;
	private final double radius;
	private final double startAngle;
	private final double sweepAngle;
	private final ChiosCircularArcAlignment.Direction direction;

	private ChiosAlignmentConfig(
			Kind kind,
			String alignmentName,
			double malSlope,
			double intercept,
			double fixedPierNum,
			double expansionGap,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startAngle,
			double sweepAngle,
			ChiosCircularArcAlignment.Direction direction) {
		this.kind = kind;
		this.alignmentName = alignmentName;
		this.malSlope = malSlope;
		this.intercept = intercept;
		this.fixedPierNum = fixedPierNum;
		this.expansionGap = expansionGap;
		this.centerEasting = centerEasting;
		this.centerNorthing = centerNorthing;
		this.radius = radius;
		this.startAngle = startAngle;
		this.sweepAngle = sweepAngle;
		this.direction = direction;
	}

	/**
	 * Builds a straight-line alignment configuration, mirroring the validation
	 * applied by {@link ChiosStraightProjectSpec.AlignmentParameters}.
	 */
	public static ChiosAlignmentConfig straightLine(
			String alignmentName,
			double malSlope,
			double intercept,
			double fixedPierNum,
			double expansionGap) {
		String name = validateName(alignmentName);
		validateFinite(malSlope, "malSlope");
		validateFinite(intercept, "intercept");
		validateFinite(fixedPierNum, "fixedPierNum");
		validateFinite(expansionGap, "expansionGap");
		if (expansionGap == 0.0)
			throw new IllegalArgumentException("Expansion gap must not be zero");
		return new ChiosAlignmentConfig(
				Kind.STRAIGHT_LINE,
				name,
				malSlope,
				intercept,
				fixedPierNum,
				expansionGap,
				0.0, 0.0, 0.0, 0.0, 0.0, null);
	}

	/**
	 * Builds a circular arc alignment configuration, mirroring the validation
	 * applied by {@link ChiosCircularArcAlignment} so that invalid circular arc
	 * definitions are rejected at configuration time.
	 */
	public static ChiosAlignmentConfig circularArc(
			String alignmentName,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startAngle,
			double sweepAngle,
			ChiosCircularArcAlignment.Direction direction) {
		String name = validateName(alignmentName);
		validateFinite(centerEasting, "centerEasting");
		validateFinite(centerNorthing, "centerNorthing");
		validateFinite(radius, "radius");
		validateFinite(startAngle, "startAngle");
		validateFinite(sweepAngle, "sweepAngle");
		if (radius <= 0.0)
			throw new IllegalArgumentException("Radius must be positive");
		if (direction == null)
			throw new IllegalArgumentException("Direction must not be null");
		if (sweepAngle <= 0.0 || sweepAngle >= 2.0 * Math.PI)
			throw new IllegalArgumentException("Sweep angle must be greater than zero and less than 2*pi");
		return new ChiosAlignmentConfig(
				Kind.CIRCULAR_ARC,
				name,
				0.0, 0.0, 0.0, 0.0,
				centerEasting,
				centerNorthing,
				radius,
				startAngle,
				sweepAngle,
				direction);
	}

	/** Bridges an existing straight-line alignment parameter set to a descriptor. */
	public static ChiosAlignmentConfig fromStraightAlignment(
			ChiosStraightProjectSpec.AlignmentParameters parameters) {
		if (parameters == null)
			throw new IllegalArgumentException("Straight-line alignment parameters must not be null");
		return straightLine(
				parameters.getAlignmentName(),
				parameters.getMalSlope(),
				parameters.getIntercept(),
				parameters.getFixedPierNum(),
				parameters.getExpansionGap());
	}

	public Kind getKind() {
		return this.kind;
	}

	public String getAlignmentName() {
		return this.alignmentName;
	}

	public double getMalSlope() {
		requireKind(Kind.STRAIGHT_LINE, "malSlope");
		return this.malSlope;
	}

	public double getIntercept() {
		requireKind(Kind.STRAIGHT_LINE, "intercept");
		return this.intercept;
	}

	public double getFixedPierNum() {
		requireKind(Kind.STRAIGHT_LINE, "fixedPierNum");
		return this.fixedPierNum;
	}

	public double getExpansionGap() {
		requireKind(Kind.STRAIGHT_LINE, "expansionGap");
		return this.expansionGap;
	}

	public double getCenterEasting() {
		requireKind(Kind.CIRCULAR_ARC, "centerEasting");
		return this.centerEasting;
	}

	public double getCenterNorthing() {
		requireKind(Kind.CIRCULAR_ARC, "centerNorthing");
		return this.centerNorthing;
	}

	public double getRadius() {
		requireKind(Kind.CIRCULAR_ARC, "radius");
		return this.radius;
	}

	public double getStartAngle() {
		requireKind(Kind.CIRCULAR_ARC, "startAngle");
		return this.startAngle;
	}

	public double getSweepAngle() {
		requireKind(Kind.CIRCULAR_ARC, "sweepAngle");
		return this.sweepAngle;
	}

	public ChiosCircularArcAlignment.Direction getDirection() {
		requireKind(Kind.CIRCULAR_ARC, "direction");
		return this.direction;
	}

	private void requireKind(Kind expected, String field) {
		if (this.kind != expected)
			throw new IllegalStateException(
					"CHIOS alignment field '" + field + "' is not available for alignment type " + this.kind);
	}

	private static String validateName(String alignmentName) {
		if (alignmentName == null || alignmentName.trim().isEmpty())
			throw new IllegalArgumentException("Alignment name must not be empty");
		return alignmentName.trim();
	}

	private static void validateFinite(double value, String name) {
		if (!Double.isFinite(value))
			throw new IllegalArgumentException(name + " must be finite");
	}
}
