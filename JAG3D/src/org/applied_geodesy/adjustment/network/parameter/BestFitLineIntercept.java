/***********************************************************************
 * Chios extension to JAG3D — best-fit line intercept (b̂_Dj)
 *
 * One instance per DYNAMIC GROUP. Models the shared y-intercept of the
 * group's line of best fit  N = m_al * E + b̂_Dj  (Dynamic_network_theory
 * Part 1.3). It is an additional unknown — exactly like Orientation — so
 * JAG3D's existing column-assignment machinery gives it ONE column that
 * every epoch position of the group references.
 *
 * GPL v3 (inherits JAG3D's licence; consultancy-only use).
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.parameter;

import org.applied_geodesy.adjustment.network.ParameterType;

public class BestFitLineIntercept extends AdditionalUnknownParameter {

	// Known alignment slope of the segment this group lies on (Part 1.2).
	// Constant during the adjustment — NOT an unknown.
	private final double malSlope;

	// Dynamic-group identifier (the group point ID, e.g. "VPW300").
	private final String groupId;

	/**
	 * @param groupId  group point ID (e.g. "VPW300")
	 * @param malSlope known alignment slope m_al of the group's segment
	 * @param bHat0    approximate intercept b̂^0 (Part 13:
	 *                 b̂^0 = N0_Dj,a - m_al * E0_Dj,a, or LS line through the group)
	 */
	public BestFitLineIntercept(String groupId, double malSlope, double bHat0) {
		super(bHat0);
		this.groupId  = groupId;
		this.malSlope = malSlope;
	}

	public double getMalSlope() {
		return this.malSlope;
	}

	public String getGroupId() {
		return this.groupId;
	}

	@Override
	public double getExpectationValue() {
		// Used only by the additional-unknown significance test. The intercept
		// has no natural null hypothesis of zero; significance testing of b̂ is
		// out of Phase-4 scope, so mirror Orientation's neutral 0.0.
		return 0.0;
	}

	@Override
	public ParameterType getParameterType() {
		// TODO: add a free enum constant to ParameterType, e.g.
		//       BEST_FIT_LINE_INTERCEPT(<unused-int-code>)
		return ParameterType.BEST_FIT_LINE_INTERCEPT;
	}
}
