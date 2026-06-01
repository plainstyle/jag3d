/***********************************************************************
 * Read-only adapter from an existing NetworkAdjustment to a CHIOS spec.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.observation.group.ObservationGroup;
import org.applied_geodesy.adjustment.network.parameter.UnknownParameter;
import org.applied_geodesy.adjustment.network.point.Point;

public final class ChiosReadOnlyNetworkAdapter {
	private final Map<String, ChiosStraightProjectSpec.AlignmentParameters> alignmentParameters;

	public ChiosReadOnlyNetworkAdapter(Collection<ChiosStraightProjectSpec.AlignmentParameters> alignmentParameters) {
		this.alignmentParameters = new LinkedHashMap<String, ChiosStraightProjectSpec.AlignmentParameters>();
		for (ChiosStraightProjectSpec.AlignmentParameters alignment : alignmentParameters) {
			if (this.alignmentParameters.put(alignment.getAlignmentName(), alignment) != null)
				throw new IllegalArgumentException("Duplicate CHIOS alignment parameters: " + alignment.getAlignmentName());
		}
	}

	public static ChiosStraightProjectSpec inspect(NetworkAdjustment network, ChiosStraightProjectSpec.AlignmentParameters... alignmentParameters) {
		List<ChiosStraightProjectSpec.AlignmentParameters> alignments = new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>();
		for (ChiosStraightProjectSpec.AlignmentParameters alignment : alignmentParameters)
			alignments.add(alignment);
		return new ChiosReadOnlyNetworkAdapter(alignments).inspect(network);
	}

	public ChiosStraightProjectSpec inspect(NetworkAdjustment network) {
		List<Point> stablePoints = new ArrayList<Point>();
		List<ChiosStraightProjectSpec.DynamicPointSpec> dynamicPoints = new ArrayList<ChiosStraightProjectSpec.DynamicPointSpec>();
		Map<ChiosStraightProjectSpec.DynamicGroupKey, List<ChiosStraightProjectSpec.DynamicPointSpec>> groupedDynamicPoints =
				new LinkedHashMap<ChiosStraightProjectSpec.DynamicGroupKey, List<ChiosStraightProjectSpec.DynamicPointSpec>>();

		for (Point point : readPoints(network)) {
			if (ChiosDynamicPointId.isValid(point.getName())) {
				ChiosDynamicPointId id = ChiosDynamicPointId.parse(point.getName());
				ChiosStraightProjectSpec.AlignmentParameters alignment = this.alignmentParameters.get(id.getAlignmentName());
				if (alignment == null)
					throw new IllegalArgumentException("Missing CHIOS alignment parameters for " + id.getAlignmentName());

				ChiosStraightProjectSpec.DynamicPointSpec dynamicPoint =
						new ChiosStraightProjectSpec.DynamicPointSpec(point, id, alignment);
				dynamicPoints.add(dynamicPoint);

				ChiosStraightProjectSpec.DynamicGroupKey key = dynamicPoint.getGroupKey();
				List<ChiosStraightProjectSpec.DynamicPointSpec> group = groupedDynamicPoints.get(key);
				if (group == null) {
					group = new ArrayList<ChiosStraightProjectSpec.DynamicPointSpec>();
					groupedDynamicPoints.put(key, group);
				}
				group.add(dynamicPoint);
			}
			else if (isKnownMalformedChiosId(point.getName())) {
				throw new IllegalArgumentException("Malformed CHIOS dynamic point id: " + point.getName());
			}
			else {
				stablePoints.add(point);
			}
		}

		List<ChiosStraightProjectSpec.DynamicGroupSpec> dynamicGroups = new ArrayList<ChiosStraightProjectSpec.DynamicGroupSpec>();
		for (Map.Entry<ChiosStraightProjectSpec.DynamicGroupKey, List<ChiosStraightProjectSpec.DynamicPointSpec>> entry : groupedDynamicPoints.entrySet()) {
			ChiosStraightProjectSpec.AlignmentParameters alignment = this.alignmentParameters.get(entry.getKey().getAlignmentName());
			dynamicGroups.add(new ChiosStraightProjectSpec.DynamicGroupSpec(entry.getKey(), alignment, entry.getValue()));
		}

		return new ChiosStraightProjectSpec(
				stablePoints,
				dynamicPoints,
				dynamicGroups,
				readObservations(network),
				this.alignmentParameters);
	}

	private boolean isKnownMalformedChiosId(String value) {
		if (value == null)
			return false;

		for (String alignmentName : this.alignmentParameters.keySet()) {
			if (value.startsWith(alignmentName + "("))
				return true;

			if (value.startsWith(alignmentName)) {
				int suffixStart = alignmentName.length();
				if (suffixStart + 1 < value.length() &&
						Character.isLetter(value.charAt(suffixStart)) &&
						value.charAt(suffixStart + 1) == '(')
					return true;
			}
		}
		return false;
	}

	@SuppressWarnings("unchecked")
	private static List<Point> readPoints(NetworkAdjustment network) {
		try {
			Field field = NetworkAdjustment.class.getDeclaredField("allPoints");
			field.setAccessible(true);
			Map<String, Point> allPoints = (Map<String, Point>)field.get(network);
			return new ArrayList<Point>(allPoints.values());
		}
		catch (ReflectiveOperationException e) {
			List<Point> points = new ArrayList<Point>();
			for (UnknownParameter parameter : network.getUnknownParameters()) {
				if (parameter instanceof Point)
					points.add((Point)parameter);
			}
			return points;
		}
	}

	private static List<Observation> readObservations(NetworkAdjustment network) {
		try {
			Field field = NetworkAdjustment.class.getDeclaredField("projectObservations");
			field.setAccessible(true);
			ObservationGroup observations = (ObservationGroup)field.get(network);
			List<Observation> result = new ArrayList<Observation>();
			for (int i = 0; i < observations.size(); i++)
				result.add(observations.get(i));
			return result;
		}
		catch (ReflectiveOperationException e) {
			Map<Observation, Observation> observations = new LinkedHashMap<Observation, Observation>();
			for (Point point : readPoints(network)) {
				ObservationGroup pointObservations = point.getObservations();
				for (int i = 0; i < pointObservations.size(); i++) {
					Observation observation = pointObservations.get(i);
					if (observation.getRowInJacobiMatrix() >= 0)
						observations.put(observation, observation);
				}
			}
			return new ArrayList<Observation>(observations.keySet());
		}
	}
}
