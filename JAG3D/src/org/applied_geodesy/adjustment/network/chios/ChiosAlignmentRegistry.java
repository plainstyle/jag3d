/***********************************************************************
 * CHIOS Stage 13B: alignment registry / factory.
 *
 * Constructs live {@link ChiosAlignment} geometry from an explicit
 * {@link ChiosAlignmentConfig} descriptor:
 *
 *   - STRAIGHT_LINE -> existing {@link ChiosStraightProjectSpec.AlignmentParameters}
 *   - CIRCULAR_ARC  -> Stage 13A {@link ChiosCircularArcAlignment}
 *
 * The registry never invents an alignment: a null configuration, a null
 * alignment type, or an unsupported alignment type is rejected. There is no
 * implicit VPW300 fallback. Invalid circular arc parameters propagate the
 * IllegalArgumentException thrown by the geometry constructor, so a failed
 * configuration can never reach the network mutation path.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.List;

public final class ChiosAlignmentRegistry {

	private ChiosAlignmentRegistry() {
	}

	/**
	 * Builds a single CHIOS alignment from its configuration descriptor.
	 *
	 * @throws IllegalArgumentException if the configuration is null, its
	 *         alignment type is null/unsupported, or its parameters are invalid.
	 */
	public static ChiosAlignment create(ChiosAlignmentConfig config) {
		if (config == null)
			throw new IllegalArgumentException("CHIOS alignment configuration must not be null");

		ChiosAlignmentConfig.Kind kind = config.getKind();
		if (kind == null)
			throw new IllegalArgumentException("CHIOS alignment type must not be null");

		switch (kind) {
			case STRAIGHT_LINE:
				return new ChiosStraightProjectSpec.AlignmentParameters(
						config.getAlignmentName(),
						config.getMalSlope(),
						config.getIntercept(),
						config.getFixedPierNum(),
						config.getExpansionGap());
			case CIRCULAR_ARC:
				return ChiosCircularArcAlignment.fromStartAndSweep(
						config.getAlignmentName(),
						config.getCenterEasting(),
						config.getCenterNorthing(),
						config.getRadius(),
						config.getStartAngle(),
						config.getDirection(),
						config.getSweepAngle());
			default:
				throw new IllegalArgumentException("Unsupported CHIOS alignment type: " + kind);
		}
	}

	/**
	 * Builds every CHIOS alignment from a non-empty list of configuration
	 * descriptors, preserving order and rejecting duplicate alignment names.
	 */
	public static List<ChiosAlignment> createAll(List<ChiosAlignmentConfig> configs) {
		if (configs == null || configs.isEmpty())
			throw new IllegalArgumentException(
					"CHIOS alignment configuration list must contain at least one alignment");

		List<ChiosAlignment> alignments = new ArrayList<ChiosAlignment>();
		List<String> names = new ArrayList<String>();
		for (ChiosAlignmentConfig config : configs) {
			ChiosAlignment alignment = create(config);
			if (names.contains(alignment.getAlignmentName()))
				throw new IllegalArgumentException(
						"Duplicate CHIOS alignment: " + alignment.getAlignmentName());
			names.add(alignment.getAlignmentName());
			alignments.add(alignment);
		}
		return alignments;
	}
}
