/***********************************************************************
 * CHIOS straight-line project factory.
 *
 * Minimal, non-GUI fixture builder for the straight-line VPW300-style
 * dynamic model. It creates a real NetworkAdjustment with ordinary 2D
 * stable reference points, dynamic 2D points, one shared intercept, and
 * terrestrial Direction/HorizontalDistance observations in proper groups.
 *
 * Stage 8: stable points are registered as reference points (not new
 * points), observations are added to DirectionGroup/HorizontalDistanceGroup,
 * and observed values are set from truth geometry so the project is
 * immediately solvable without artificial perturbation.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.observation.group.DirectionGroup;
import org.applied_geodesy.adjustment.network.observation.group.HorizontalDistanceGroup;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.DynamicPoint2D;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

public final class ChiosStraightProjectFactory {
	public static final double VPW300_EA = 266248.079;
	public static final double VPW300_NA = 295773.496;
	public static final double VPW300_EB = 265940.364;
	public static final double VPW300_NB = 296245.112;
	public static final double VPW300_M_AL = (VPW300_NA - VPW300_NB) / (VPW300_EA - VPW300_EB);
	public static final double VPW300_B_HAT = VPW300_NA - VPW300_M_AL * VPW300_EA;
	private static final ChiosStraightProjectSpec.AlignmentParameters VPW300_ALIGNMENT =
			new ChiosStraightProjectSpec.AlignmentParameters("VPW300", VPW300_M_AL, VPW300_B_HAT);

	private ChiosStraightProjectFactory() {
	}

	/**
	 * Builds the standard VPW300 project and adds one chainage observation
	 * between dynamic589 and dynamic612 using the exact truth geometry, so
	 * the initial residual is zero and the adjustment converges immediately.
	 */
	public static ProjectWithChainage createVPW300ProjectWithChainage() {
		NetworkAdjustment network = new NetworkAdjustment();
		Point2D stableA = stablePoint("VPW300-A", VPW300_EA, VPW300_NA);
		Point2D stableB = stablePoint("VPW300-B", VPW300_EB, VPW300_NB);

		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", VPW300_M_AL, VPW300_B_HAT);
		DynamicPoint2D dynamic589 = dynamicPoint("VPW300(4,N,589)", 266198.000, intercept, 589.0);
		DynamicPoint2D dynamic612 = dynamicPoint("VPW300(4,N,612)", 266030.000, intercept, 612.0);

		DirectionGroup dirGroup = new DirectionGroup(1);
		HorizontalDistanceGroup distGroup = new HorizontalDistanceGroup(2);

		Direction stableToStableDirection = observedDirection(dirGroup, 1, stableA, stableB);
		HorizontalDistance stableToStableDistance = observedDistance(distGroup, 2, stableA, stableB);
		Direction stableToDynamicDirection = observedDirection(dirGroup, 3, stableA, dynamic589);
		HorizontalDistance stableToDynamicDistance = observedDistance(distGroup, 4, stableA, dynamic589);
		Direction dynamicToStableDirection = observedDirection(dirGroup, 5, dynamic589, stableB);
		HorizontalDistance dynamicToStableDistance = observedDistance(distGroup, 6, dynamic589, stableB);
		Direction dynamicToDynamicDirection = observedDirection(dirGroup, 7, dynamic589, dynamic612);
		HorizontalDistance dynamicToDynamicDistance = observedDistance(distGroup, 8, dynamic589, dynamic612);

		// Chainage observation: truth geometry → zero initial residual.
		// The chainage obs must belong to some ObservationGroup so that
		// NetworkAdjustment.getCorrectionVector() does not encounter a null group.
		// A fresh HorizontalDistanceGroup with no Scale/ZeroPointOffset is used
		// so numberOfAdditionalUnknownParameter() == 0.
		double observedDelta = dynamic612.getNum() - dynamic589.getNum();
		double movement = +1.0 * Math.hypot(1.0, VPW300_M_AL) * (dynamic612.getY() - dynamic589.getY());
		double deltaPerMillimeter = movement / observedDelta;
		ChiosChainageObservationGroup chainageGroup = new ChiosChainageObservationGroup(9);
		ChiosChainageObservation chainageObs = new ChiosChainageObservation(
				9, dynamic589, dynamic612, observedDelta, deltaPerMillimeter, +1, 0.005);
		chainageGroup.add(chainageObs);
		chainageObs.setValueApriori(chainageObs.getValueAposteriori());

		link(intercept,
				stableToDynamicDirection,
				stableToDynamicDistance,
				dynamicToStableDirection,
				dynamicToStableDistance,
				dynamicToDynamicDirection,
				dynamicToDynamicDistance);

		addReferencePoint(network, stableA);
		addReferencePoint(network, stableB);
		addNewPoint(network, dynamic589);
		addNewPoint(network, dynamic612);
		if (!network.addAdditionalUnknownParameter(intercept))
			throw new IllegalStateException("BestFitLineIntercept was not accepted");

		List<Point2D> stablePoints = new ArrayList<Point2D>();
		stablePoints.add(stableA);
		stablePoints.add(stableB);

		List<DynamicPoint2D> dynamicPoints = new ArrayList<DynamicPoint2D>();
		dynamicPoints.add(dynamic589);
		dynamicPoints.add(dynamic612);

		List<BestFitLineIntercept> intercepts = new ArrayList<BestFitLineIntercept>();
		intercepts.add(intercept);

		List<Observation> observations = new ArrayList<Observation>();
		observations.add(stableToStableDirection);
		observations.add(stableToStableDistance);
		observations.add(stableToDynamicDirection);
		observations.add(stableToDynamicDistance);
		observations.add(dynamicToStableDirection);
		observations.add(dynamicToStableDistance);
		observations.add(dynamicToDynamicDirection);
		observations.add(dynamicToDynamicDistance);
		observations.add(chainageObs);

		Project project = new Project(
				network,
				stablePoints,
				dynamicPoints,
				intercepts,
				observations,
				stableToStableDirection,
				stableToStableDistance,
				stableToDynamicDirection,
				stableToDynamicDistance,
				dynamicToStableDirection,
				dynamicToStableDistance,
				dynamicToDynamicDirection,
				dynamicToDynamicDistance);

		return new ProjectWithChainage(project, chainageObs);
	}

	public static Project createVPW300Project() {
		NetworkAdjustment network = new NetworkAdjustment();
		Point2D stableA = stablePoint("VPW300-A", VPW300_EA, VPW300_NA);
		Point2D stableB = stablePoint("VPW300-B", VPW300_EB, VPW300_NB);

		BestFitLineIntercept intercept = new BestFitLineIntercept("VPW300", VPW300_M_AL, VPW300_B_HAT);
		DynamicPoint2D dynamic589 = dynamicPoint("VPW300(4,N,589)", 266198.000, intercept, 589.0);
		DynamicPoint2D dynamic612 = dynamicPoint("VPW300(4,N,612)", 266030.000, intercept, 612.0);

		DirectionGroup dirGroup = new DirectionGroup(1);
		HorizontalDistanceGroup distGroup = new HorizontalDistanceGroup(2);

		Direction stableToStableDirection = observedDirection(dirGroup, 1, stableA, stableB);
		HorizontalDistance stableToStableDistance = observedDistance(distGroup, 2, stableA, stableB);
		Direction stableToDynamicDirection = observedDirection(dirGroup, 3, stableA, dynamic589);
		HorizontalDistance stableToDynamicDistance = observedDistance(distGroup, 4, stableA, dynamic589);
		Direction dynamicToStableDirection = observedDirection(dirGroup, 5, dynamic589, stableB);
		HorizontalDistance dynamicToStableDistance = observedDistance(distGroup, 6, dynamic589, stableB);
		Direction dynamicToDynamicDirection = observedDirection(dirGroup, 7, dynamic589, dynamic612);
		HorizontalDistance dynamicToDynamicDistance = observedDistance(distGroup, 8, dynamic589, dynamic612);

		link(intercept,
				stableToDynamicDirection,
				stableToDynamicDistance,
				dynamicToStableDirection,
				dynamicToStableDistance,
				dynamicToDynamicDirection,
				dynamicToDynamicDistance);

		addReferencePoint(network, stableA);
		addReferencePoint(network, stableB);
		addNewPoint(network, dynamic589);
		addNewPoint(network, dynamic612);
		if (!network.addAdditionalUnknownParameter(intercept))
			throw new IllegalStateException("BestFitLineIntercept was not accepted into NetworkAdjustment");

		List<Point2D> stablePoints = new ArrayList<Point2D>();
		stablePoints.add(stableA);
		stablePoints.add(stableB);

		List<DynamicPoint2D> dynamicPoints = new ArrayList<DynamicPoint2D>();
		dynamicPoints.add(dynamic589);
		dynamicPoints.add(dynamic612);

		List<BestFitLineIntercept> intercepts = new ArrayList<BestFitLineIntercept>();
		intercepts.add(intercept);

		List<Observation> observations = new ArrayList<Observation>();
		observations.add(stableToStableDirection);
		observations.add(stableToStableDistance);
		observations.add(stableToDynamicDirection);
		observations.add(stableToDynamicDistance);
		observations.add(dynamicToStableDirection);
		observations.add(dynamicToStableDistance);
		observations.add(dynamicToDynamicDirection);
		observations.add(dynamicToDynamicDistance);

		return new Project(
				network,
				stablePoints,
				dynamicPoints,
				intercepts,
				observations,
				stableToStableDirection,
				stableToStableDistance,
				stableToDynamicDirection,
				stableToDynamicDistance,
				dynamicToStableDirection,
				dynamicToStableDistance,
				dynamicToDynamicDirection,
				dynamicToDynamicDistance);
	}

	public static Project createProject(ChiosStraightProjectSpec spec) {
		NetworkAdjustment network = new NetworkAdjustment();
		Map<Point, Point2D> pointMap = new LinkedHashMap<Point, Point2D>();
		Map<ChiosStraightProjectSpec.DynamicGroupKey, BestFitLineIntercept> interceptsByGroup =
				new LinkedHashMap<ChiosStraightProjectSpec.DynamicGroupKey, BestFitLineIntercept>();
		List<Point2D> stablePoints = new ArrayList<Point2D>();
		List<DynamicPoint2D> dynamicPoints = new ArrayList<DynamicPoint2D>();
		List<BestFitLineIntercept> intercepts = new ArrayList<BestFitLineIntercept>();

		for (ChiosStraightProjectSpec.DynamicGroupSpec group : spec.getDynamicGroups()) {
			BestFitLineIntercept intercept = new BestFitLineIntercept(
					group.getKey().getAlignmentName(),
					group.getAlignmentParameters().getMalSlope(),
					group.getAlignmentParameters().getIntercept());
			interceptsByGroup.put(group.getKey(), intercept);
			intercepts.add(intercept);
		}

		for (Point stablePoint : spec.getStablePoints()) {
			Point2D copy = copyStablePoint(stablePoint);
			pointMap.put(stablePoint, copy);
			stablePoints.add(copy);
		}

		for (ChiosStraightProjectSpec.DynamicPointSpec dynamicPointSpec : spec.getDynamicPoints()) {
			Point sourcePoint = dynamicPointSpec.getPoint();
			ChiosDynamicPointId id = dynamicPointSpec.getId();
			ChiosStraightProjectSpec.AlignmentParameters alignment = dynamicPointSpec.getAlignmentParameters();
			BestFitLineIntercept intercept = interceptsByGroup.get(dynamicPointSpec.getGroupKey());
			double freeCoordinate = sourcePoint.getY();
			double easting = alignment.getDerivedEasting(freeCoordinate);
			DynamicPoint2D copy = new DynamicPoint2D(
					sourcePoint.getName(),
					alignment.getDerivedNorthing(freeCoordinate),
					easting,
					intercept,
					id.getNum(),
					id.getCaseSign(),
					id.getModuleNumber(),
					id.isNorthSide());
			pointMap.put(sourcePoint, copy);
			dynamicPoints.add(copy);
		}

		DirectionGroup dirGroup = new DirectionGroup(1);
		HorizontalDistanceGroup distGroup = new HorizontalDistanceGroup(2);

		List<Observation> observations = new ArrayList<Observation>();
		for (Observation observation : spec.getObservations()) {
			Point2D startPoint = pointMap.get(observation.getStartPoint());
			Point2D endPoint = pointMap.get(observation.getEndPoint());
			if (startPoint == null || endPoint == null)
				continue;

			Observation copy = copyObservation(observation, startPoint, endPoint, dirGroup, distGroup);
			observations.add(copy);

			linkDynamicIntercept(copy);
		}

		for (Point2D point : stablePoints)
			addReferencePoint(network, point);
		for (DynamicPoint2D point : dynamicPoints)
			addNewPoint(network, point);
		for (BestFitLineIntercept intercept : intercepts) {
			if (!network.addAdditionalUnknownParameter(intercept))
				throw new IllegalStateException("BestFitLineIntercept was not accepted into NetworkAdjustment: " + intercept.getGroupId());
		}

		return new Project(
				network,
				stablePoints,
				dynamicPoints,
				intercepts,
				observations,
				findDirection(observations, false, false),
				findDistance(observations, false, false),
				findDirection(observations, false, true),
				findDistance(observations, false, true),
				findDirection(observations, true, false),
				findDistance(observations, true, false),
				findDirection(observations, true, true),
				findDistance(observations, true, true));
	}

	private static Point2D stablePoint(String name, double easting, double northing) {
		return new Point2D(name, northing, easting);
	}

	private static Point2D copyStablePoint(Point point) {
		if (point.getDimension() != 2)
			throw new IllegalArgumentException("CHIOS straight-line factory supports 2D points only: " + point.getName());
		return new Point2D(point.getName(), point.getX(), point.getY(), point.getZ());
	}

	private static DynamicPoint2D dynamicPoint(String name, double easting, BestFitLineIntercept intercept, double num) {
		return new DynamicPoint2D(name, VPW300_ALIGNMENT.getDerivedNorthing(easting), easting, intercept, num, +1, 4, true);
	}

	public static double northing(double easting) {
		return VPW300_ALIGNMENT.getDerivedNorthing(easting);
	}

	private static Direction observedDirection(DirectionGroup group, int id, Point2D start, Point2D end) {
		Direction d = new Direction(id, start, end, 0.0, 0.0, 0.0, 0.003, 0.0);
		group.add(d);
		d.setValueApriori(d.getValueAposteriori());
		return d;
	}

	private static HorizontalDistance observedDistance(HorizontalDistanceGroup group, int id, Point2D start, Point2D end) {
		HorizontalDistance h = new HorizontalDistance(id, start, end, 0.0, 0.0, 0.0, 0.003, 0.0);
		group.add(h);
		h.setValueApriori(h.getValueAposteriori());
		return h;
	}

	private static Observation copyObservation(Observation observation, Point2D startPoint, Point2D endPoint,
			DirectionGroup dirGroup, HorizontalDistanceGroup distGroup) {
		Observation copy;
		if (observation instanceof Direction) {
			copy = new Direction(
					observation.getId(),
					startPoint,
					endPoint,
					observation.getStartPointHeight(),
					observation.getEndPointHeight(),
					observation.getValueApriori(),
					observation.getStd(),
					observation.getDistanceForUncertaintyModel());
			dirGroup.add((Direction)copy);
		} else if (observation instanceof HorizontalDistance) {
			copy = new HorizontalDistance(
					observation.getId(),
					startPoint,
					endPoint,
					observation.getStartPointHeight(),
					observation.getEndPointHeight(),
					observation.getValueApriori(),
					observation.getStd(),
					observation.getDistanceForUncertaintyModel());
			distGroup.add((HorizontalDistance)copy);
		} else {
			throw new IllegalArgumentException("Unsupported CHIOS straight-line observation: " + observation.getClass().getName());
		}
		copy.setValueApriori(copy.getValueAposteriori());
		return copy;
	}

	private static void link(BestFitLineIntercept intercept, Observation... observations) {
		for (Observation observation : observations)
			intercept.setObservation(observation);
	}

	private static void linkDynamicIntercept(Observation observation) {
		if (observation.getStartPoint() instanceof DynamicPoint2D) {
			DynamicPoint2D dynamicPoint = (DynamicPoint2D)observation.getStartPoint();
			dynamicPoint.getIntercept().setObservation(observation);
		}
		if (observation.getEndPoint() instanceof DynamicPoint2D) {
			DynamicPoint2D dynamicPoint = (DynamicPoint2D)observation.getEndPoint();
			if (observation.getStartPoint() instanceof DynamicPoint2D &&
					((DynamicPoint2D)observation.getStartPoint()).getIntercept() == dynamicPoint.getIntercept())
				return;
			dynamicPoint.getIntercept().setObservation(observation);
		}
	}

	private static Direction findDirection(List<Observation> observations, boolean startDynamic, boolean endDynamic) {
		for (Observation observation : observations) {
			if (observation instanceof Direction &&
					(observation.getStartPoint() instanceof DynamicPoint2D) == startDynamic &&
					(observation.getEndPoint() instanceof DynamicPoint2D) == endDynamic)
				return (Direction)observation;
		}
		throw new IllegalStateException("Missing Direction observation for dynamic pattern");
	}

	private static HorizontalDistance findDistance(List<Observation> observations, boolean startDynamic, boolean endDynamic) {
		for (Observation observation : observations) {
			if (observation instanceof HorizontalDistance &&
					(observation.getStartPoint() instanceof DynamicPoint2D) == startDynamic &&
					(observation.getEndPoint() instanceof DynamicPoint2D) == endDynamic)
				return (HorizontalDistance)observation;
		}
		throw new IllegalStateException("Missing HorizontalDistance observation for dynamic pattern");
	}

	private static void addReferencePoint(NetworkAdjustment network, Point2D point) {
		if (!network.addReferencePoint(point, null))
			throw new IllegalStateException("Point was not accepted as reference: " + point.getName());
	}

	private static void addNewPoint(NetworkAdjustment network, Point2D point) {
		if (!network.addNewPoint(point, null))
			throw new IllegalStateException("Point was not accepted into NetworkAdjustment: " + point.getName());
	}

	public static final class Project {
		private final NetworkAdjustment network;
		private final List<Point2D> stablePoints;
		private final List<DynamicPoint2D> dynamicPoints;
		private final List<BestFitLineIntercept> intercepts;
		private final List<Observation> observations;
		private final Direction stableToStableDirection;
		private final HorizontalDistance stableToStableDistance;
		private final Direction stableToDynamicDirection;
		private final HorizontalDistance stableToDynamicDistance;
		private final Direction dynamicToStableDirection;
		private final HorizontalDistance dynamicToStableDistance;
		private final Direction dynamicToDynamicDirection;
		private final HorizontalDistance dynamicToDynamicDistance;

		private Project(
				NetworkAdjustment network,
				List<Point2D> stablePoints,
				List<DynamicPoint2D> dynamicPoints,
				List<BestFitLineIntercept> intercepts,
				List<Observation> observations,
				Direction stableToStableDirection,
				HorizontalDistance stableToStableDistance,
				Direction stableToDynamicDirection,
				HorizontalDistance stableToDynamicDistance,
				Direction dynamicToStableDirection,
				HorizontalDistance dynamicToStableDistance,
				Direction dynamicToDynamicDirection,
				HorizontalDistance dynamicToDynamicDistance) {
			this.network = network;
			this.stablePoints = Collections.unmodifiableList(new ArrayList<Point2D>(stablePoints));
			this.dynamicPoints = Collections.unmodifiableList(new ArrayList<DynamicPoint2D>(dynamicPoints));
			this.intercepts = Collections.unmodifiableList(new ArrayList<BestFitLineIntercept>(intercepts));
			this.observations = Collections.unmodifiableList(new ArrayList<Observation>(observations));
			this.stableToStableDirection = stableToStableDirection;
			this.stableToStableDistance = stableToStableDistance;
			this.stableToDynamicDirection = stableToDynamicDirection;
			this.stableToDynamicDistance = stableToDynamicDistance;
			this.dynamicToStableDirection = dynamicToStableDirection;
			this.dynamicToStableDistance = dynamicToStableDistance;
			this.dynamicToDynamicDirection = dynamicToDynamicDirection;
			this.dynamicToDynamicDistance = dynamicToDynamicDistance;
		}

		public NetworkAdjustment getNetworkAdjustment() {
			return this.network;
		}

		public List<Point2D> getStablePoints() {
			return this.stablePoints;
		}

		public List<DynamicPoint2D> getDynamicPoints() {
			return this.dynamicPoints;
		}

		public List<BestFitLineIntercept> getIntercepts() {
			return this.intercepts;
		}

		public List<Observation> getObservations() {
			return this.observations;
		}

		public Direction getStableToStableDirection() {
			return this.stableToStableDirection;
		}

		public HorizontalDistance getStableToStableDistance() {
			return this.stableToStableDistance;
		}

		public Direction getStableToDynamicDirection() {
			return this.stableToDynamicDirection;
		}

		public HorizontalDistance getStableToDynamicDistance() {
			return this.stableToDynamicDistance;
		}

		public Direction getDynamicToStableDirection() {
			return this.dynamicToStableDirection;
		}

		public HorizontalDistance getDynamicToStableDistance() {
			return this.dynamicToStableDistance;
		}

		public Direction getDynamicToDynamicDirection() {
			return this.dynamicToDynamicDirection;
		}

		public HorizontalDistance getDynamicToDynamicDistance() {
			return this.dynamicToDynamicDistance;
		}
	}

	/** A standard Project bundled with the chainage observation it contains. */
	public static final class ProjectWithChainage {
		private final Project project;
		private final ChiosChainageObservation chainageObservation;

		private ProjectWithChainage(Project project, ChiosChainageObservation chainageObservation) {
			this.project = project;
			this.chainageObservation = chainageObservation;
		}

		public Project getProject() {
			return this.project;
		}

		public ChiosChainageObservation getChainageObservation() {
			return this.chainageObservation;
		}
	}
}
