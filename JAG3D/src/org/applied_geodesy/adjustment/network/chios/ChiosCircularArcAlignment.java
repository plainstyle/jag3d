/***********************************************************************
 * Immutable CHIOS circular arc alignment geometry.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public final class ChiosCircularArcAlignment implements ChiosAlignment {
	private static final double TWO_PI = 2.0 * Math.PI;
	private static final double ANGLE_TOL = 1.0e-12;
	private static final double POINT_RADIUS_ATOL = 1.0e-9;
	private static final double POINT_RADIUS_RTOL = 1.0e-10;

	public enum Direction {
		COUNTER_CLOCKWISE(+1),
		CLOCKWISE(-1);

		private final int sign;

		private Direction(int sign) {
			this.sign = sign;
		}
	}

	private final String alignmentName;
	private final double centerEasting;
	private final double centerNorthing;
	private final double radius;
	private final double startAngle;
	private final double sweepAngle;
	private final double endAngle;
	private final double length;
	private final Direction direction;

	public ChiosCircularArcAlignment(
			String alignmentName,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startAngleRadians,
			Direction direction,
			double sweepRadians) {
		this.alignmentName = validateAlignmentName(alignmentName);
		validateFinite(centerEasting, "centerEasting");
		validateFinite(centerNorthing, "centerNorthing");
		validateFinite(radius, "radius");
		validateFinite(startAngleRadians, "startAngleRadians");
		validateFinite(sweepRadians, "sweepRadians");
		if (radius <= 0.0)
			throw new IllegalArgumentException("Radius must be positive");
		if (direction == null)
			throw new IllegalArgumentException("Direction must not be null");
		if (sweepRadians <= 0.0 || sweepRadians >= TWO_PI)
			throw new IllegalArgumentException("Sweep angle must be greater than zero and less than 2*pi");

		this.centerEasting = centerEasting;
		this.centerNorthing = centerNorthing;
		this.radius = radius;
		this.startAngle = normalizeAngle(startAngleRadians);
		this.sweepAngle = sweepRadians;
		this.direction = direction;
		this.length = radius * sweepRadians;
		this.endAngle = normalizeAngle(this.startAngle + this.direction.sign * this.sweepAngle);
	}

	public static ChiosCircularArcAlignment fromStartAndSweep(
			String alignmentName,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startAngleRadians,
			Direction direction,
			double sweepRadians) {
		return new ChiosCircularArcAlignment(
				alignmentName,
				centerEasting,
				centerNorthing,
				radius,
				startAngleRadians,
				direction,
				sweepRadians);
	}

	public static ChiosCircularArcAlignment fromAngles(
			String alignmentName,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startAngleRadians,
			double endAngleRadians,
			Direction direction) {
		validateFinite(endAngleRadians, "endAngleRadians");
		return new ChiosCircularArcAlignment(
				alignmentName,
				centerEasting,
				centerNorthing,
				radius,
				startAngleRadians,
				direction,
				directedSweep(startAngleRadians, endAngleRadians, direction));
	}

	public static ChiosCircularArcAlignment fromStartPointAndSweep(
			String alignmentName,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startEasting,
			double startNorthing,
			Direction direction,
			double sweepRadians) {
		validateFinite(centerEasting, "centerEasting");
		validateFinite(centerNorthing, "centerNorthing");
		validateFinite(radius, "radius");
		if (radius <= 0.0)
			throw new IllegalArgumentException("Radius must be positive");
		double startAngle = angleFromPoint(
				centerEasting,
				centerNorthing,
				radius,
				startEasting,
				startNorthing,
				"start");
		return new ChiosCircularArcAlignment(
				alignmentName,
				centerEasting,
				centerNorthing,
				radius,
				startAngle,
				direction,
				sweepRadians);
	}

	public static ChiosCircularArcAlignment fromStartPointAndEndAngle(
			String alignmentName,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startEasting,
			double startNorthing,
			double endAngleRadians,
			Direction direction) {
		validateFinite(endAngleRadians, "endAngleRadians");
		validateFinite(centerEasting, "centerEasting");
		validateFinite(centerNorthing, "centerNorthing");
		validateFinite(radius, "radius");
		if (radius <= 0.0)
			throw new IllegalArgumentException("Radius must be positive");
		double startAngle = angleFromPoint(
				centerEasting,
				centerNorthing,
				radius,
				startEasting,
				startNorthing,
				"start");
		return fromAngles(
				alignmentName,
				centerEasting,
				centerNorthing,
				radius,
				startAngle,
				endAngleRadians,
				direction);
	}

	public static ChiosCircularArcAlignment fromStartAndEndPoints(
			String alignmentName,
			double centerEasting,
			double centerNorthing,
			double radius,
			double startEasting,
			double startNorthing,
			double endEasting,
			double endNorthing,
			Direction direction) {
		validateFinite(centerEasting, "centerEasting");
		validateFinite(centerNorthing, "centerNorthing");
		validateFinite(radius, "radius");
		if (radius <= 0.0)
			throw new IllegalArgumentException("Radius must be positive");
		double startAngle = angleFromPoint(
				centerEasting,
				centerNorthing,
				radius,
				startEasting,
				startNorthing,
				"start");
		double endAngle = angleFromPoint(
				centerEasting,
				centerNorthing,
				radius,
				endEasting,
				endNorthing,
				"end");
		return fromAngles(
				alignmentName,
				centerEasting,
				centerNorthing,
				radius,
				startAngle,
				endAngle,
				direction);
	}

	@Override
	public String getAlignmentName() {
		return this.alignmentName;
	}

	public double getCenterEasting() {
		return this.centerEasting;
	}

	public double getCenterNorthing() {
		return this.centerNorthing;
	}

	public double getRadius() {
		return this.radius;
	}

	public double getStartAngle() {
		return this.startAngle;
	}

	public double getEndAngle() {
		return this.endAngle;
	}

	public double getSweepAngle() {
		return this.sweepAngle;
	}

	public double getLength() {
		return this.length;
	}

	public Direction getDirection() {
		return this.direction;
	}

	@Override
	public ChiosAlignmentProjection project(double northing, double easting) {
		validateFinite(northing, "northing");
		validateFinite(easting, "easting");

		double deltaEasting = easting - this.centerEasting;
		double deltaNorthing = northing - this.centerNorthing;
		double distance = Math.hypot(deltaEasting, deltaNorthing);
		if (distance == 0.0)
			throw new IllegalArgumentException("Cannot project the arc centre onto a circular arc");

		double projectedAngle = Math.atan2(deltaNorthing, deltaEasting);
		double directedAngle = directedAngleWithinLimits(projectedAngle);
		double chainage = this.radius * directedAngle;
		double projectedEasting = this.centerEasting + this.radius * Math.cos(projectedAngle);
		double projectedNorthing = this.centerNorthing + this.radius * Math.sin(projectedAngle);
		double signedOffset = -this.direction.sign * (distance - this.radius);

		return new ChiosAlignmentProjection(
				this.alignmentName,
				northing,
				easting,
				projectedNorthing,
				projectedEasting,
				chainage,
				chainage,
				signedOffset);
	}

	@Override
	public double getChainage(double northing, double easting) {
		return this.project(northing, easting).getChainage();
	}

	@Override
	public double getDerivedNorthing(double freeCoordinate) {
		return this.pointAt(freeCoordinate, 0.0).getNorthing();
	}

	@Override
	public double getDerivedEasting(double freeCoordinate) {
		return this.pointAt(freeCoordinate, 0.0).getEasting();
	}

	public ArcPoint pointAt(double chainage, double signedOffset) {
		validateFinite(signedOffset, "signedOffset");
		double limitedChainage = chainageWithinLimits(chainage);
		double directedAngle = limitedChainage / this.radius;
		double angle = normalizeAngle(this.startAngle + this.direction.sign * directedAngle);
		double radialDistance = this.radius - this.direction.sign * signedOffset;
		if (!(radialDistance > 0.0) || !Double.isFinite(radialDistance))
			throw new IllegalArgumentException("Signed offset places the point at or through the arc centre");
		return new ArcPoint(
				this.centerNorthing + radialDistance * Math.sin(angle),
				this.centerEasting + radialDistance * Math.cos(angle));
	}

	@Override
	public boolean isDynamicPointOnAlignment(ChiosDynamicPointId id) {
		return id != null && this.alignmentName.equals(id.getAlignmentName());
	}

	private double directedAngleWithinLimits(double angle) {
		double directedAngle = this.direction == Direction.COUNTER_CLOCKWISE ?
				normalizeAngle(angle - this.startAngle) :
				normalizeAngle(this.startAngle - angle);

		if (directedAngle <= ANGLE_TOL || Math.abs(directedAngle - TWO_PI) <= ANGLE_TOL)
			return 0.0;
		if (Math.abs(directedAngle - this.sweepAngle) <= ANGLE_TOL)
			return this.sweepAngle;
		if (directedAngle > this.sweepAngle)
			throw new IllegalArgumentException("Projection lies outside finite circular arc limits");
		return directedAngle;
	}

	private double chainageWithinLimits(double chainage) {
		validateFinite(chainage, "chainage");
		double tolerance = Math.max(POINT_RADIUS_ATOL, this.radius * ANGLE_TOL);
		if (chainage < 0.0) {
			if (chainage >= -tolerance)
				return 0.0;
			throw new IllegalArgumentException("Chainage lies before the circular arc start");
		}
		if (chainage > this.length) {
			if (chainage <= this.length + tolerance)
				return this.length;
			throw new IllegalArgumentException("Chainage lies after the circular arc end");
		}
		return chainage;
	}

	private static double directedSweep(double startAngle, double endAngle, Direction direction) {
		if (direction == null)
			throw new IllegalArgumentException("Direction must not be null");
		validateFinite(startAngle, "startAngleRadians");
		validateFinite(endAngle, "endAngleRadians");
		double sweep = direction == Direction.COUNTER_CLOCKWISE ?
				normalizeAngle(endAngle - startAngle) :
				normalizeAngle(startAngle - endAngle);
		if (sweep <= ANGLE_TOL)
			throw new IllegalArgumentException("Sweep angle must not be zero");
		return sweep;
	}

	private static double angleFromPoint(
			double centerEasting,
			double centerNorthing,
			double radius,
			double easting,
			double northing,
			String label) {
		validateFinite(easting, label + "Easting");
		validateFinite(northing, label + "Northing");
		double deltaEasting = easting - centerEasting;
		double deltaNorthing = northing - centerNorthing;
		double distance = Math.hypot(deltaEasting, deltaNorthing);
		if (distance == 0.0)
			throw new IllegalArgumentException(label + " point must not equal the arc centre");
		double tolerance = Math.max(POINT_RADIUS_ATOL, POINT_RADIUS_RTOL * Math.max(1.0, radius));
		if (Math.abs(distance - radius) > tolerance)
			throw new IllegalArgumentException(label + " point is not on the circular arc radius");
		return Math.atan2(deltaNorthing, deltaEasting);
	}

	private static String validateAlignmentName(String alignmentName) {
		if (alignmentName == null || alignmentName.trim().isEmpty())
			throw new IllegalArgumentException("Alignment name must not be empty");
		return alignmentName.trim();
	}

	private static void validateFinite(double value, String name) {
		if (!Double.isFinite(value))
			throw new IllegalArgumentException(name + " must be finite");
	}

	private static double normalizeAngle(double angle) {
		double normalized = angle % TWO_PI;
		if (normalized < 0.0)
			normalized += TWO_PI;
		if (normalized >= TWO_PI)
			normalized -= TWO_PI;
		return normalized;
	}

	public static final class ArcPoint {
		private final double northing;
		private final double easting;

		private ArcPoint(double northing, double easting) {
			this.northing = northing;
			this.easting = easting;
		}

		public double getNorthing() {
			return this.northing;
		}

		public double getEasting() {
			return this.easting;
		}
	}
}
