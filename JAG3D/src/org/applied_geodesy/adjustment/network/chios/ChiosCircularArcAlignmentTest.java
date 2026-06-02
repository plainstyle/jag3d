/***********************************************************************
 * CHIOS Stage 13A: circular arc alignment foundation gate.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public class ChiosCircularArcAlignmentTest {
	private static final double ATOL = 1.0e-9;
	private static final double E589 = 266198.000;
	private static final double E612 = 266030.000;
	private static final double CENTER_E = 1000.0;
	private static final double CENTER_N = 2000.0;
	private static final double RADIUS = 100.0;
	private static int failures = 0;

	public static void main(String[] args) {
		testCounterClockwiseQuarterCircleExactProjections();
		testStartAndEndGeometryFactories();
		testPointAtProjectionRoundTripAndSignedOffset();
		testClockwiseArcChainage();
		testOutsideArcProjectionsRejected();
		testInvalidArcDefinitionsRejected();
		testStraightLineAlignmentUnaffected();

		System.out.println("\n=================================================");
		if (failures == 0)
			System.out.println("CHIOS CIRCULAR ARC ALIGNMENT GATE PASSED");
		else {
			System.out.println(failures + " CHECK(S) FAILED");
			System.exit(1);
		}
	}

	private static void testCounterClockwiseQuarterCircleExactProjections() {
		System.out.println("=== Counter-clockwise quarter-circle exact projections ===");
		ChiosCircularArcAlignment arc = ccwQuarterArc();
		double midEasting = CENTER_E + RADIUS / Math.sqrt(2.0);
		double midNorthing = CENTER_N + RADIUS / Math.sqrt(2.0);

		ChiosAlignmentProjection start = arc.project(CENTER_N, CENTER_E + RADIUS);
		ChiosAlignmentProjection mid = arc.project(midNorthing, midEasting);
		ChiosAlignmentProjection end = arc.project(CENTER_N + RADIUS, CENTER_E);

		checkEquals("alignment name", start.getAlignmentName(), "ARC_CCW");
		checkClose("start projected Easting", start.getProjectedEasting(), CENTER_E + RADIUS);
		checkClose("start projected Northing", start.getProjectedNorthing(), CENTER_N);
		checkClose("start chainage", start.getChainage(), 0.0);
		checkClose("start free coordinate is chainage", start.getFreeCoordinate(), 0.0);
		checkClose("start offset", start.getSignedOffset(), 0.0);

		checkClose("mid projected Easting", mid.getProjectedEasting(), midEasting);
		checkClose("mid projected Northing", mid.getProjectedNorthing(), midNorthing);
		checkClose("mid chainage", mid.getChainage(), RADIUS * Math.PI / 4.0);
		checkClose("mid free coordinate is chainage", mid.getFreeCoordinate(), RADIUS * Math.PI / 4.0);
		checkClose("mid offset", mid.getSignedOffset(), 0.0);

		checkClose("end projected Easting", end.getProjectedEasting(), CENTER_E);
		checkClose("end projected Northing", end.getProjectedNorthing(), CENTER_N + RADIUS);
		checkClose("end chainage", end.getChainage(), RADIUS * Math.PI / 2.0);
		checkClose("arc length", arc.getLength(), RADIUS * Math.PI / 2.0);
		checkClose("derived Easting at mid chainage",
				arc.getDerivedEasting(RADIUS * Math.PI / 4.0), midEasting);
		checkClose("derived Northing at mid chainage",
				arc.getDerivedNorthing(RADIUS * Math.PI / 4.0), midNorthing);
	}

	private static void testStartAndEndGeometryFactories() {
		System.out.println("\n=== Start point and end geometry factories ===");
		ChiosCircularArcAlignment byStartPointAndEndAngle =
				ChiosCircularArcAlignment.fromStartPointAndEndAngle(
						"ARC_START_POINT",
						CENTER_E,
						CENTER_N,
						RADIUS,
						CENTER_E + RADIUS,
						CENTER_N,
						Math.PI / 2.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);
		checkClose("start-point/end-angle length",
				byStartPointAndEndAngle.getLength(), RADIUS * Math.PI / 2.0);

		ChiosCircularArcAlignment byStartAndEndPoints =
				ChiosCircularArcAlignment.fromStartAndEndPoints(
						"ARC_END_POINT",
						CENTER_E,
						CENTER_N,
						RADIUS,
						CENTER_E + RADIUS,
						CENTER_N,
						CENTER_E,
						CENTER_N + RADIUS,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);
		checkClose("start/end points length",
				byStartAndEndPoints.getLength(), RADIUS * Math.PI / 2.0);
		checkClose("start/end points end chainage",
				byStartAndEndPoints.project(CENTER_N + RADIUS, CENTER_E).getChainage(),
				RADIUS * Math.PI / 2.0);

		ChiosCircularArcAlignment byAngles =
				ChiosCircularArcAlignment.fromAngles(
						"ARC_ANGLES",
						CENTER_E,
						CENTER_N,
						RADIUS,
						0.0,
						Math.PI / 2.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE);
		checkClose("angle factory length", byAngles.getLength(), RADIUS * Math.PI / 2.0);
	}

	private static void testPointAtProjectionRoundTripAndSignedOffset() {
		System.out.println("\n=== pointAt(chainage, offset) round-trip and signed offset ===");
		ChiosCircularArcAlignment arc = ccwQuarterArc();
		double midChainage = RADIUS * Math.PI / 4.0;

		// For this CHIOS arc, signed offset is positive to the left of increasing
		// chainage.  On a counter-clockwise arc that left side is radially inward.
		assertPointRoundTrip(arc, 0.0, 0.0);
		assertPointRoundTrip(arc, midChainage, 0.0);
		assertPointRoundTrip(arc, arc.getLength(), 0.0);
		assertPointRoundTrip(arc, midChainage, +5.0);
		assertPointRoundTrip(arc, midChainage, -7.5);

		ChiosCircularArcAlignment.ArcPoint inward = arc.pointAt(midChainage, +5.0);
		double inwardRadius = Math.hypot(inward.getEasting() - CENTER_E, inward.getNorthing() - CENTER_N);
		checkClose("CCW positive offset is inward", inwardRadius, RADIUS - 5.0);
		checkClose("CCW positive offset survives projection",
				arc.project(inward.getNorthing(), inward.getEasting()).getSignedOffset(), +5.0);

		ChiosCircularArcAlignment.ArcPoint outward = arc.pointAt(midChainage, -7.5);
		double outwardRadius = Math.hypot(outward.getEasting() - CENTER_E, outward.getNorthing() - CENTER_N);
		checkClose("CCW negative offset is outward", outwardRadius, RADIUS + 7.5);
		checkClose("CCW negative offset survives projection",
				arc.project(outward.getNorthing(), outward.getEasting()).getSignedOffset(), -7.5);
	}

	private static void testClockwiseArcChainage() {
		System.out.println("\n=== Clockwise arc chainage ===");
		ChiosCircularArcAlignment arc =
				ChiosCircularArcAlignment.fromStartAndSweep(
						"ARC_CW",
						CENTER_E,
						CENTER_N,
						RADIUS,
						Math.PI / 2.0,
						ChiosCircularArcAlignment.Direction.CLOCKWISE,
						Math.PI / 2.0);
		double midEasting = CENTER_E + RADIUS / Math.sqrt(2.0);
		double midNorthing = CENTER_N + RADIUS / Math.sqrt(2.0);

		checkClose("clockwise start chainage",
				arc.project(CENTER_N + RADIUS, CENTER_E).getChainage(), 0.0);
		checkClose("clockwise mid chainage",
				arc.project(midNorthing, midEasting).getChainage(), RADIUS * Math.PI / 4.0);
		checkClose("clockwise end chainage",
				arc.project(CENTER_N, CENTER_E + RADIUS).getChainage(), RADIUS * Math.PI / 2.0);

		ChiosCircularArcAlignment.ArcPoint outwardLeft =
				arc.pointAt(RADIUS * Math.PI / 4.0, +6.0);
		double radialDistance = Math.hypot(
				outwardLeft.getEasting() - CENTER_E,
				outwardLeft.getNorthing() - CENTER_N);
		checkClose("CW positive offset is outward-left", radialDistance, RADIUS + 6.0);
		checkClose("CW positive offset survives projection",
				arc.project(outwardLeft.getNorthing(), outwardLeft.getEasting()).getSignedOffset(), +6.0);
	}

	private static void testOutsideArcProjectionsRejected() {
		System.out.println("\n=== Outside finite arc projections are rejected ===");
		ChiosCircularArcAlignment arc = ccwQuarterArc();

		expectInvalid("west point outside CCW quarter arc", () -> arc.project(CENTER_N, CENTER_E - RADIUS));
		expectInvalid("south-east point outside CCW quarter arc",
				() -> arc.project(CENTER_N - RADIUS / Math.sqrt(2.0),
						CENTER_E + RADIUS / Math.sqrt(2.0)));
		expectInvalid("projection of centre is undefined", () -> arc.project(CENTER_N, CENTER_E));
		expectInvalid("negative chainage pointAt rejected", () -> arc.pointAt(-1.0, 0.0));
		expectInvalid("post-end chainage pointAt rejected", () -> arc.pointAt(arc.getLength() + 1.0, 0.0));
	}

	private static void testInvalidArcDefinitionsRejected() {
		System.out.println("\n=== Invalid circular arc definitions are rejected ===");

		expectInvalid("empty alignment name", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						" ",
						CENTER_E,
						CENTER_N,
						RADIUS,
						0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
						Math.PI / 2.0));
		expectInvalid("non-finite centre Easting", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD",
						Double.NaN,
						CENTER_N,
						RADIUS,
						0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
						Math.PI / 2.0));
		expectInvalid("zero radius", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD",
						CENTER_E,
						CENTER_N,
						0.0,
						0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
						Math.PI / 2.0));
		expectInvalid("negative radius", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD",
						CENTER_E,
						CENTER_N,
						-RADIUS,
						0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
						Math.PI / 2.0));
		expectInvalid("zero sweep", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD",
						CENTER_E,
						CENTER_N,
						RADIUS,
						0.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
						0.0));
		expectInvalid("null direction", () ->
				ChiosCircularArcAlignment.fromStartAndSweep(
						"BAD",
						CENTER_E,
						CENTER_N,
						RADIUS,
						0.0,
						null,
						Math.PI / 2.0));
		expectInvalid("start point not on radius", () ->
				ChiosCircularArcAlignment.fromStartPointAndSweep(
						"BAD",
						CENTER_E,
						CENTER_N,
						RADIUS,
						CENTER_E + RADIUS + 1.0,
						CENTER_N,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
						Math.PI / 2.0));
		expectInvalid("end point not on radius", () ->
				ChiosCircularArcAlignment.fromStartAndEndPoints(
						"BAD",
						CENTER_E,
						CENTER_N,
						RADIUS,
						CENTER_E + RADIUS,
						CENTER_N,
						CENTER_E,
						CENTER_N + RADIUS + 1.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));
		expectInvalid("same start and end angles produce zero sweep", () ->
				ChiosCircularArcAlignment.fromAngles(
						"BAD",
						CENTER_E,
						CENTER_N,
						RADIUS,
						Math.PI / 3.0,
						Math.PI / 3.0,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE));
		expectInvalid("non-finite start point geometry", () ->
				ChiosCircularArcAlignment.fromStartPointAndSweep(
						"BAD",
						CENTER_E,
						CENTER_N,
						RADIUS,
						Double.NaN,
						CENTER_N,
						ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
						Math.PI / 2.0));
	}

	private static void testStraightLineAlignmentUnaffected() {
		System.out.println("\n=== Straight-line alignment behaviour is unaffected ===");
		ChiosStraightProjectSpec.AlignmentParameters straight =
				new ChiosStraightProjectSpec.AlignmentParameters(
						"VPW300",
						ChiosStraightProjectFactory.VPW300_M_AL,
						ChiosStraightProjectFactory.VPW300_B_HAT);
		double n589 = ChiosStraightProjectFactory.northing(E589);
		double n612 = ChiosStraightProjectFactory.northing(E612);

		ChiosAlignmentProjection p589 = straight.project(n589, E589);
		ChiosAlignmentProjection p612 = straight.project(n612, E612);
		double expectedScale = Math.hypot(1.0, ChiosStraightProjectFactory.VPW300_M_AL);

		checkClose("straight 589 projected Easting", p589.getProjectedEasting(), E589);
		checkClose("straight 589 projected Northing", p589.getProjectedNorthing(), n589);
		checkClose("straight 589 free coordinate", p589.getFreeCoordinate(), E589);
		checkClose("straight 589 signed offset", p589.getSignedOffset(), 0.0);
		checkClose("straight derived Easting", straight.getDerivedEasting(E589), E589);
		checkClose("straight derived Northing", straight.getDerivedNorthing(E589), n589);
		checkClose("straight chainage movement",
				p612.getChainage() - p589.getChainage(),
				expectedScale * (E612 - E589));
	}

	private static ChiosCircularArcAlignment ccwQuarterArc() {
		return ChiosCircularArcAlignment.fromStartAndSweep(
				"ARC_CCW",
				CENTER_E,
				CENTER_N,
				RADIUS,
				0.0,
				ChiosCircularArcAlignment.Direction.COUNTER_CLOCKWISE,
				Math.PI / 2.0);
	}

	private static void assertPointRoundTrip(
			ChiosCircularArcAlignment arc,
			double chainage,
			double signedOffset) {
		ChiosCircularArcAlignment.ArcPoint point = arc.pointAt(chainage, signedOffset);
		ChiosAlignmentProjection projection = arc.project(point.getNorthing(), point.getEasting());
		checkClose("round-trip chainage " + chainage + " offset " + signedOffset,
				projection.getChainage(), chainage);
		checkClose("round-trip signed offset " + chainage + " offset " + signedOffset,
				projection.getSignedOffset(), signedOffset);
	}

	private static void expectInvalid(String what, ThrowingRunnable runnable) {
		boolean threw = false;
		try {
			runnable.run();
		}
		catch (IllegalArgumentException | IllegalStateException e) {
			threw = true;
		}
		checkTrue(what, threw);
	}

	private static void checkEquals(String what, Object got, Object expected) {
		if (expected == null ? got == null : expected.equals(got))
			System.out.println("  PASS " + what);
		else {
			failures++;
			System.out.println("  FAIL " + what + " got=" + got + " expected=" + expected);
		}
	}

	private static void checkClose(String what, double got, double expected) {
		if (Double.isFinite(got) && Math.abs(got - expected) <= ATOL)
			System.out.println("  PASS " + what + " = " + got);
		else {
			failures++;
			System.out.println("  FAIL " + what + " got=" + got + " expected=" + expected);
		}
	}

	private static void checkTrue(String what, boolean value) {
		if (value)
			System.out.println("  PASS " + what);
		else {
			failures++;
			System.out.println("  FAIL " + what);
		}
	}

	private interface ThrowingRunnable {
		void run();
	}
}
