/***********************************************************************
 * CHIOS Stage 10F: explicit project configuration model.
 *
 * Holds the alignment parameters for a named CHIOS project, replacing
 * the previous hard-coded VPW300 production fallback. A configuration
 * must be set explicitly before the GUI workflow can run preview or
 * writeback; there is no implicit default.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChiosProjectConfiguration {
	private final List<ChiosStraightProjectSpec.AlignmentParameters> alignments;

	public ChiosProjectConfiguration(List<ChiosStraightProjectSpec.AlignmentParameters> alignments) {
		if (alignments == null || alignments.isEmpty())
			throw new IllegalArgumentException(
					"CHIOS project configuration must contain at least one alignment");
		this.alignments = Collections.unmodifiableList(
				new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>(alignments));
	}

	public static ChiosProjectConfiguration of(ChiosStraightProjectSpec.AlignmentParameters... alignments) {
		List<ChiosStraightProjectSpec.AlignmentParameters> list =
				new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>();
		for (ChiosStraightProjectSpec.AlignmentParameters ap : alignments)
			list.add(ap);
		return new ChiosProjectConfiguration(list);
	}

	public List<ChiosStraightProjectSpec.AlignmentParameters> getAlignments() {
		return this.alignments;
	}

	public ChiosStraightProjectSpec.AlignmentParameters findAlignment(String name) {
		if (name == null)
			return null;
		for (ChiosStraightProjectSpec.AlignmentParameters ap : this.alignments)
			if (ap.getAlignmentName().equals(name))
				return ap;
		return null;
	}

	public boolean hasAlignment(String name) {
		return findAlignment(name) != null;
	}

	public int getAlignmentCount() {
		return this.alignments.size();
	}
}
