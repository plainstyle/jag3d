/***********************************************************************
 * CHIOS Stage 14F: circular arc read-only raw-network preview adapter.
 *
 * Inspects a raw JAG3D NetworkAdjustment and a circular arc configuration,
 * classifies points and observations, builds an isolated arc preview project,
 * runs the preview, and returns a ChiosArcPreviewResult.
 *
 * THE RAW NETWORK IS NEVER MUTATED.  All processing is performed on
 * independent isolated copies of stable points and fresh arc-aware
 * dynamic points.  The raw JAG3D Point objects and their X/Y/X0/Y0
 * values are never written.
 *
 * SAFETY GATES — preview is rejected unless ALL of the following hold:
 *   (a) rawNetwork, arc, expectedAlignmentId, and dynamicPointSpecs are
 *       non-null and non-empty
 *   (b) expectedAlignmentId equals arc.getAlignmentName()
 *   (c) every ArcDynamicPointSpec name exists in the raw network
 *   (d) every arc-involving raw observation is a Direction or
 *       HorizontalDistance (unsupported types are rejected)
 *
 * If any gate fails, an exception is thrown before any mutation.
 *
 * COORDINATE CONVENTION (identical throughout CHIOS):
 *   CHIOS Northing (N) → JAG3D X slot
 *   CHIOS Easting  (E) → JAG3D Y slot
 *
 * PRODUCTION WRITEBACK remains disabled:
 *   ChiosAlignmentCapability.supportsWriteback(arc) = false (unchanged)
 *   ChiosReadWriteAdapterWorkflowService rejects arc alignments (unchanged)
 *   ChiosGuiWorkflowService rejects arc alignments (unchanged)
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.ObservationType;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.observation.group.DirectionGroup;
import org.applied_geodesy.adjustment.network.observation.group.HorizontalDistanceGroup;
import org.applied_geodesy.adjustment.network.observation.group.ObservationGroup;
import org.applied_geodesy.adjustment.network.parameter.BestFitLineIntercept;
import org.applied_geodesy.adjustment.network.point.Point;
import org.applied_geodesy.adjustment.network.point.Point2D;

public final class ChiosCircularArcReadOnlyPreviewAdapter {

	private ChiosCircularArcReadOnlyPreviewAdapter() {
	}

	// ====================================================================
	// ArcDynamicPointSpec
	// ====================================================================

	/** Maps a raw network point name to its initial arc chainage. */
	public static final class ArcDynamicPointSpec {
		private final String pointName;
		private final double initialChainage;

		public ArcDynamicPointSpec(String pointName, double initialChainage) {
			if (pointName == null || pointName.trim().isEmpty())
				throw new IllegalArgumentException("Point name must not be empty");
			if (!Double.isFinite(initialChainage))
				throw new IllegalArgumentException("Initial chainage must be finite");
			this.pointName = pointName.trim();
			this.initialChainage = initialChainage;
		}

		public String getPointName() {
			return this.pointName;
		}

		public double getInitialChainage() {
			return this.initialChainage;
		}
	}

	// ====================================================================
	// Public entry point
	// ====================================================================

	/**
	 * Classifies the raw network, builds an isolated arc preview project,
	 * runs the preview, and returns the result without mutating the raw
	 * network.
	 *
	 * @param rawNetwork          JAG3D network to inspect (never mutated)
	 * @param arc                 circular arc alignment geometry
	 * @param expectedAlignmentId must equal arc.getAlignmentName()
	 * @param dynamicPointSpecs   explicit (pointName → initialChainage) mapping
	 * @return converged arc preview result
	 * @throws IllegalArgumentException alignment-id mismatch, missing dynamic
	 *         point, or unsupported arc observation layout
	 * @throws IllegalStateException    if the isolated arc preview does not converge
	 */
	public static ChiosArcPreviewResult preview(
			NetworkAdjustment rawNetwork,
			ChiosCircularArcAlignment arc,
			String expectedAlignmentId,
			List<ArcDynamicPointSpec> dynamicPointSpecs) {

		// (a) null / empty guards — before any raw-network reads
		if (rawNetwork == null)
			throw new IllegalArgumentException("rawNetwork must not be null");
		if (arc == null)
			throw new IllegalArgumentException("arc must not be null");
		if (expectedAlignmentId == null || expectedAlignmentId.isEmpty())
			throw new IllegalArgumentException(
					"expectedAlignmentId must not be null or empty");
		if (dynamicPointSpecs == null || dynamicPointSpecs.isEmpty())
			throw new IllegalArgumentException(
					"dynamicPointSpecs must not be null or empty");

		// (b) alignment-id identity guard
		if (!expectedAlignmentId.equals(arc.getAlignmentName()))
			throw new IllegalArgumentException(
					"Alignment id mismatch: expected '" + expectedAlignmentId
					+ "' but arc has '" + arc.getAlignmentName() + "'");

		// Read raw network (read-only from here on)
		List<Point> allRawPoints = readAllPoints(rawNetwork);
		Map<String, Point> rawPointMap = buildNameMap(allRawPoints);

		// (c) verify all dynamic specs exist in the raw network
		Set<String> dynamicNames = new LinkedHashSet<String>();
		for (ArcDynamicPointSpec spec : dynamicPointSpecs) {
			if (!rawPointMap.containsKey(spec.getPointName()))
				throw new IllegalArgumentException(
						"Dynamic arc point not found in raw network: '"
						+ spec.getPointName() + "'");
			if (!dynamicNames.add(spec.getPointName()))
				throw new IllegalArgumentException(
						"Duplicate dynamic point spec: '" + spec.getPointName() + "'");
		}

		// Classify stable points (any point not in the dynamic spec set)
		List<Point> stableRawPoints = new ArrayList<Point>();
		for (Point p : allRawPoints)
			if (!dynamicNames.contains(p.getName()))
				stableRawPoints.add(p);

		// Read raw observations (read-only)
		List<Observation> rawObservations = readRawObservations(rawNetwork);

		// (d) validate observation types before building — fail fast, no mutation
		for (Observation obs : rawObservations) {
			boolean startDynamic = dynamicNames.contains(obs.getStartPoint().getName());
			boolean endDynamic   = dynamicNames.contains(obs.getEndPoint().getName());
			if (startDynamic || endDynamic) {
				ObservationType type = obs.getObservationType();
				if (type != ObservationType.DIRECTION
						&& type != ObservationType.HORIZONTAL_DISTANCE)
					throw new IllegalArgumentException(
							"Unsupported observation type for circular arc preview: "
							+ type + " (involving raw point: "
							+ (startDynamic
									? obs.getStartPoint().getName()
									: obs.getEndPoint().getName()) + ")");
			}
		}

		// All guards passed — build isolated project (raw network not touched)
		ChiosArcProjectFactory.ArcProject arcProject = buildIsolatedProject(
				arc, dynamicPointSpecs, dynamicNames, stableRawPoints, rawObservations);

		// Run preview on the isolated project; returns immutable result
		return ChiosCircularArcPreviewService.preview(arcProject);
	}

	// ====================================================================
	// Isolated project assembly
	// ====================================================================

	private static ChiosArcProjectFactory.ArcProject buildIsolatedProject(
			ChiosCircularArcAlignment arc,
			List<ArcDynamicPointSpec> dynamicPointSpecs,
			Set<String> dynamicNames,
			List<Point> stableRawPoints,
			List<Observation> rawObservations) {

		// Shared radial offset starting at zero
		ChiosArcRadialOffset sharedArcOffset =
				new ChiosArcRadialOffset(arc.getAlignmentName(), 0.0);
		BestFitLineIntercept offsetParam =
				new BestFitLineIntercept(arc.getAlignmentName(), 0.0, 0.0);

		// Arc dynamic models and points
		Map<String, ChiosArcProjectFactory.ArcDynamicPoint2D> dynamicMap =
				new LinkedHashMap<String, ChiosArcProjectFactory.ArcDynamicPoint2D>();
		List<ChiosArcProjectFactory.ArcDynamicPoint2D> dynamicList =
				new ArrayList<ChiosArcProjectFactory.ArcDynamicPoint2D>();
		for (ArcDynamicPointSpec spec : dynamicPointSpecs) {
			ChiosCircularArcDynamicModel model = new ChiosCircularArcDynamicModel(
					arc, spec.getInitialChainage(), sharedArcOffset);
			ChiosArcProjectFactory.ArcDynamicPoint2D dp =
					new ChiosArcProjectFactory.ArcDynamicPoint2D(
							spec.getPointName(), model, offsetParam);
			dynamicMap.put(spec.getPointName(), dp);
			dynamicList.add(dp);
		}

		// Isolated stable Point2D copies — independent objects, never the raw points
		Map<String, Point2D> stableMap = new LinkedHashMap<String, Point2D>();
		List<Point2D> stableList = new ArrayList<Point2D>();
		for (Point rawStable : stableRawPoints) {
			// JAG3D convention: X = Northing, Y = Easting
			Point2D isolated = new Point2D(
					rawStable.getName(), rawStable.getX(), rawStable.getY());
			isolated.setStdXApriori(0.001);
			isolated.setStdYApriori(0.001);
			stableMap.put(rawStable.getName(), isolated);
			stableList.add(isolated);
		}

		// Create arc observations, grouping directions by start-point name
		HorizontalDistanceGroup distGroup = new HorizontalDistanceGroup(2);
		Map<String, DirectionGroup> dirGroupByStation =
				new LinkedHashMap<String, DirectionGroup>();
		int obsId = 1;

		for (Observation rawObs : rawObservations) {
			String sName = rawObs.getStartPoint().getName();
			String eName = rawObs.getEndPoint().getName();
			boolean startDynamic = dynamicNames.contains(sName);
			boolean endDynamic   = dynamicNames.contains(eName);
			if (!startDynamic && !endDynamic)
				continue; // stable-to-stable: ordinary, skip

			double valueApriori = rawObs.getValueApriori();
			double sigma        = rawObs.getStd();
			ObservationType type = rawObs.getObservationType();

			Point2D isoStableStart =
					startDynamic ? null : stableMap.get(sName);
			Point2D isoStableEnd =
					endDynamic   ? null : stableMap.get(eName);
			ChiosArcProjectFactory.ArcDynamicPoint2D arcStart =
					startDynamic ? dynamicMap.get(sName) : null;
			ChiosArcProjectFactory.ArcDynamicPoint2D arcEnd =
					endDynamic   ? dynamicMap.get(eName) : null;

			if (type == ObservationType.DIRECTION) {
				String station = sName;
				DirectionGroup dirGroup = dirGroupByStation.get(station);
				if (dirGroup == null) {
					dirGroup = new DirectionGroup(obsId);
					dirGroupByStation.put(station, dirGroup);
				}
				ChiosArcProjectFactory.ArcDirectionObservation obs;
				if (!startDynamic) {
					obs = new ChiosArcProjectFactory.ArcDirectionObservation(
							obsId++, isoStableStart, arcEnd, sigma);
				} else if (!endDynamic) {
					obs = new ChiosArcProjectFactory.ArcDirectionObservation(
							obsId++, arcStart, isoStableEnd, sigma);
				} else {
					obs = new ChiosArcProjectFactory.ArcDirectionObservation(
							obsId++, arcStart, arcEnd, sigma);
				}
				dirGroup.add(obs);
				obs.setValueApriori(valueApriori);
				offsetParam.setObservation(obs);

			} else { // HORIZONTAL_DISTANCE
				ChiosArcProjectFactory.ArcDistanceObservation obs;
				if (!startDynamic) {
					obs = new ChiosArcProjectFactory.ArcDistanceObservation(
							obsId++, isoStableStart, arcEnd, sigma);
				} else if (!endDynamic) {
					obs = new ChiosArcProjectFactory.ArcDistanceObservation(
							obsId++, arcStart, isoStableEnd, sigma);
				} else {
					obs = new ChiosArcProjectFactory.ArcDistanceObservation(
							obsId++, arcStart, arcEnd, sigma);
				}
				distGroup.add(obs);
				obs.setValueApriori(valueApriori);
				offsetParam.setObservation(obs);
			}
		}

		// Build isolated network
		NetworkAdjustment isolatedNetwork = new NetworkAdjustment();
		for (Point2D stable : stableList)
			if (!isolatedNetwork.addReferencePoint(stable, null))
				throw new IllegalStateException(
						"Isolated stable point not accepted: " + stable.getName());
		for (ChiosArcProjectFactory.ArcDynamicPoint2D dp : dynamicList)
			if (!isolatedNetwork.addNewPoint(dp, null))
				throw new IllegalStateException(
						"Isolated arc dynamic point not accepted "
						+ "(insufficient observations): " + dp.getName());
		if (!isolatedNetwork.addAdditionalUnknownParameter(offsetParam))
			throw new IllegalStateException(
					"Shared offset param not accepted (no observations linked)");

		return ChiosArcProjectFactory.buildFromComponents(
				arc, stableList, dynamicList, offsetParam, isolatedNetwork);
	}

	// ====================================================================
	// Private read-only helpers (never write to raw network)
	// ====================================================================

	@SuppressWarnings("unchecked")
	private static List<Point> readAllPoints(NetworkAdjustment network) {
		try {
			Field field = NetworkAdjustment.class.getDeclaredField("allPoints");
			field.setAccessible(true);
			Map<String, Point> allPoints = (Map<String, Point>) field.get(network);
			return new ArrayList<Point>(allPoints.values());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(
					"Cannot read allPoints from NetworkAdjustment", e);
		}
	}

	@SuppressWarnings("unchecked")
	private static List<Observation> readRawObservations(NetworkAdjustment network) {
		// Primary: read from projectObservations (populated by addReferencePoint/addNewPoint)
		try {
			Field field = NetworkAdjustment.class.getDeclaredField("projectObservations");
			field.setAccessible(true);
			ObservationGroup group = (ObservationGroup) field.get(network);
			List<Observation> result = new ArrayList<Observation>();
			for (int i = 0; i < group.size(); i++)
				result.add(group.get(i));
			return result;
		} catch (ReflectiveOperationException e) {
			// Fallback: collect from point observation lists
			Map<Observation, Observation> seen =
					new LinkedHashMap<Observation, Observation>();
			for (Point p : readAllPoints(network)) {
				ObservationGroup obs = p.getObservations();
				for (int i = 0; i < obs.size(); i++)
					seen.put(obs.get(i), obs.get(i));
			}
			return new ArrayList<Observation>(seen.keySet());
		}
	}

	private static Map<String, Point> buildNameMap(List<Point> points) {
		Map<String, Point> map = new LinkedHashMap<String, Point>();
		for (Point p : points)
			map.put(p.getName(), p);
		return map;
	}
}
