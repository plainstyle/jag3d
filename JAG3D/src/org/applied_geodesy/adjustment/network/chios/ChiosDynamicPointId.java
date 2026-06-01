/***********************************************************************
 * CHIOS dynamic point id parser.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ChiosDynamicPointId {
	private static final Pattern ID_PATTERN = Pattern.compile("^([A-Za-z0-9_-]+)\\((\\d+),([NS]),([+-]?\\d+(?:\\.\\d+)?)\\)$");

	private final String alignmentName;
	private final int moduleNumber;
	private final char side;
	private final double num;

	private ChiosDynamicPointId(String alignmentName, int moduleNumber, char side, double num) {
		this.alignmentName = alignmentName;
		this.moduleNumber = moduleNumber;
		this.side = side;
		this.num = num;
	}

	public static ChiosDynamicPointId parse(String value) {
		if (value == null)
			throw new IllegalArgumentException("CHIOS dynamic point id must not be null");

		Matcher matcher = ID_PATTERN.matcher(value);
		if (!matcher.matches())
			throw new IllegalArgumentException("Malformed CHIOS dynamic point id: " + value);

		String alignmentName = matcher.group(1);
		int moduleNumber = Integer.parseInt(matcher.group(2));
		char side = matcher.group(3).charAt(0);
		double num = Double.parseDouble(matcher.group(4));

		if (!Double.isFinite(num))
			throw new IllegalArgumentException("Malformed CHIOS dynamic point id: " + value);

		return new ChiosDynamicPointId(alignmentName, moduleNumber, side, num);
	}

	public static boolean isValid(String value) {
		return value != null && ID_PATTERN.matcher(value).matches();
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

	public boolean isNorthSide() {
		return this.side == 'N';
	}

	public int getCaseSign() {
		return this.isNorthSide() ? +1 : -1;
	}

	public double getNum() {
		return this.num;
	}
}
