/***********************************************************************
 * Immutable CHIOS straight-line project specification.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.observation.Observation;
import org.applied_geodesy.adjustment.network.point.Point;

public final class ChiosStraightProjectSpec {
	private final List<Point> stablePoints;
	private final List<DynamicPointSpec> dynamicPoints;
	private final List<DynamicGroupSpec> dynamicGroups;
	private final List<Observation> observations;
	private final Map<String, AlignmentParameters> alignmentParameters;

	ChiosStraightProjectSpec(
			List<Point> stablePoints,
			List<DynamicPointSpec> dynamicPoints,
			List<DynamicGroupSpec> dynamicGroups,
			List<Observation> observations,
			Map<String, AlignmentParameters> alignmentParameters) {
		this.stablePoints = Collections.unmodifiableList(new ArrayList<Point>(stablePoints));
		this.dynamicPoints = Collections.unmodifiableList(new ArrayList<DynamicPointSpec>(dynamicPoints));
		this.dynamicGroups = Collections.unmodifiableList(new ArrayList<DynamicGroupSpec>(dynamicGroups));
		this.observations = Collections.unmodifiableList(new ArrayList<Observation>(observations));
		this.alignmentParameters = Collections.unmodifiableMap(new LinkedHashMap<String, AlignmentParameters>(alignmentParameters));
	}

	public List<Point> getStablePoints() {
		return this.stablePoints;
	}

	public List<DynamicPointSpec> getDynamicPoints() {
		return this.dynamicPoints;
	}

	public List<DynamicGroupSpec> getDynamicGroups() {
		return this.dynamicGroups;
	}

	public List<Observation> getObservations() {
		return this.observations;
	}

	public Map<String, AlignmentParameters> getAlignmentParameters() {
		return this.alignmentParameters;
	}

	public AlignmentParameters getAlignmentParameters(String alignmentName) {
		return this.alignmentParameters.get(alignmentName);
	}

	public static final class AlignmentParameters {
		private final String alignmentName;
		private final double malSlope;
		private final double intercept;
		private final double fixedPierNum;
		private final double expansionGap;

		public AlignmentParameters(String alignmentName, double malSlope, double intercept) {
			this(alignmentName, malSlope, intercept, 0.0, 1.0);
		}

		public AlignmentParameters(String alignmentName, double malSlope, double intercept, double fixedPierNum, double expansionGap) {
			if (alignmentName == null || alignmentName.trim().isEmpty())
				throw new IllegalArgumentException("Alignment name must not be empty");
			if (Math.abs(expansionGap) == 0.0)
				throw new IllegalArgumentException("Expansion gap must not be zero");
			this.alignmentName = alignmentName.trim();
			this.malSlope = malSlope;
			this.intercept = intercept;
			this.fixedPierNum = fixedPierNum;
			this.expansionGap = expansionGap;
		}

		public String getAlignmentName() {
			return this.alignmentName;
		}

		public double getMalSlope() {
			return this.malSlope;
		}

		public double getIntercept() {
			return this.intercept;
		}

		public double getFixedPierNum() {
			return this.fixedPierNum;
		}

		public double getExpansionGap() {
			return this.expansionGap;
		}

		public double getNorthing(double easting) {
			return this.malSlope * easting + this.intercept;
		}

		public double getMovementFactor(ChiosDynamicPointId id) {
			return id.getCaseSign() * (id.getNum() - this.fixedPierNum) / this.expansionGap;
		}
	}

	public static final class DynamicGroupKey {
		private final String alignmentName;
		private final int moduleNumber;
		private final char side;

		public DynamicGroupKey(String alignmentName, int moduleNumber, char side) {
			this.alignmentName = alignmentName;
			this.moduleNumber = moduleNumber;
			this.side = side;
		}

		public String getAlignmentName() {
			return this.alignmentName;
		}

		public int getModuleNumber() {
			return this.moduleNumber;
		}

		public char getSide() {
			return this.side;
		}

		@Override
		public int hashCode() {
			int result = 17;
			result = 31 * result + this.alignmentName.hashCode();
			result = 31 * result + this.moduleNumber;
			return result;
		}

		@Override
		public boolean equals(Object obj) {
			if (this == obj)
				return true;
			if (!(obj instanceof DynamicGroupKey))
				return false;
			DynamicGroupKey other = (DynamicGroupKey)obj;
			return this.moduleNumber == other.moduleNumber &&
					this.alignmentName.equals(other.alignmentName);
		}
	}

	public static final class DynamicPointSpec {
		private final Point point;
		private final ChiosDynamicPointId id;
		private final AlignmentParameters alignmentParameters;
		private final double movementFactor;

		DynamicPointSpec(Point point, ChiosDynamicPointId id, AlignmentParameters alignmentParameters) {
			this.point = point;
			this.id = id;
			this.alignmentParameters = alignmentParameters;
			this.movementFactor = alignmentParameters.getMovementFactor(id);
		}

		public Point getPoint() {
			return this.point;
		}

		public ChiosDynamicPointId getId() {
			return this.id;
		}

		public AlignmentParameters getAlignmentParameters() {
			return this.alignmentParameters;
		}

		public double getMovementFactor() {
			return this.movementFactor;
		}

		public double getDynamicConstant() {
			return this.movementFactor;
		}

		public DynamicGroupKey getGroupKey() {
			return new DynamicGroupKey(this.id.getAlignmentName(), this.id.getModuleNumber(), this.id.getSide());
		}
	}

	public static final class DynamicGroupSpec {
		private final DynamicGroupKey key;
		private final AlignmentParameters alignmentParameters;
		private final List<DynamicPointSpec> points;

		DynamicGroupSpec(DynamicGroupKey key, AlignmentParameters alignmentParameters, List<DynamicPointSpec> points) {
			this.key = key;
			this.alignmentParameters = alignmentParameters;
			this.points = Collections.unmodifiableList(new ArrayList<DynamicPointSpec>(points));
		}

		public DynamicGroupKey getKey() {
			return this.key;
		}

		public AlignmentParameters getAlignmentParameters() {
			return this.alignmentParameters;
		}

		public List<DynamicPointSpec> getPoints() {
			return this.points;
		}
	}
}
