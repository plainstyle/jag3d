/***********************************************************************
 * CHIOS Stage 10F: project configuration persistence service.
 *
 * Serialises and deserialises a ChiosProjectConfiguration to a
 * self-contained line-oriented text block. Doubles are written via
 * Double.toString() to guarantee exact round-trip through
 * Double.parseDouble() with no numerical drift.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.List;

public final class ChiosProjectConfigurationPersistenceService {
	static final String HEADER = "CHIOS_PROJECT_CONFIG_V1";
	private static final String END = "END_CHIOS_PROJECT_CONFIG";
	private static final String ALIGNMENT_START = "ALIGNMENT";
	private static final String ALIGNMENT_END = "END_ALIGNMENT";

	private ChiosProjectConfigurationPersistenceService() {
	}

	public static String serialise(ChiosProjectConfiguration config) {
		if (config == null)
			throw new IllegalArgumentException("CHIOS project configuration must not be null");
		StringBuilder sb = new StringBuilder();
		line(sb, HEADER);
		kv(sb, "alignments", config.getAlignmentCount());
		for (ChiosStraightProjectSpec.AlignmentParameters ap : config.getAlignments()) {
			line(sb, ALIGNMENT_START);
			kv(sb, "name", ap.getAlignmentName());
			kv(sb, "malSlope", ap.getMalSlope());
			kv(sb, "intercept", ap.getIntercept());
			kv(sb, "fixedPierNum", ap.getFixedPierNum());
			kv(sb, "expansionGap", ap.getExpansionGap());
			line(sb, ALIGNMENT_END);
		}
		line(sb, END);
		return sb.toString();
	}

	public static ChiosProjectConfiguration deserialise(String text) {
		if (text == null || text.trim().isEmpty())
			throw new IllegalArgumentException("CHIOS project configuration text must not be empty");
		String[] lines = text.split("\r?\n");
		Parser p = new Parser(lines);
		p.expect(HEADER);
		int count = p.readInt("alignments");
		if (count <= 0)
			throw new IllegalArgumentException(
					"CHIOS project configuration must contain at least one alignment");
		List<ChiosStraightProjectSpec.AlignmentParameters> alignments =
				new ArrayList<ChiosStraightProjectSpec.AlignmentParameters>();
		for (int i = 0; i < count; i++) {
			p.expect(ALIGNMENT_START);
			String name        = p.readString("name");
			double malSlope    = p.readDouble("malSlope");
			double intercept   = p.readDouble("intercept");
			double fixedPierNum = p.readDouble("fixedPierNum");
			double expansionGap = p.readDouble("expansionGap");
			p.expect(ALIGNMENT_END);
			alignments.add(new ChiosStraightProjectSpec.AlignmentParameters(
					name, malSlope, intercept, fixedPierNum, expansionGap));
		}
		p.expect(END);
		return new ChiosProjectConfiguration(alignments);
	}

	private static void line(StringBuilder sb, String token) {
		sb.append(token).append('\n');
	}

	private static void kv(StringBuilder sb, String key, int value) {
		sb.append(key).append('=').append(value).append('\n');
	}

	private static void kv(StringBuilder sb, String key, double value) {
		sb.append(key).append('=').append(Double.toString(value)).append('\n');
	}

	private static void kv(StringBuilder sb, String key, String value) {
		sb.append(key).append('=').append(value).append('\n');
	}

	private static final class Parser {
		private final String[] lines;
		private int pos = 0;

		Parser(String[] lines) {
			this.lines = lines;
		}

		private String next() {
			while (pos < lines.length) {
				String line = lines[pos++].trim();
				if (!line.isEmpty())
					return line;
			}
			throw new IllegalStateException("Unexpected end of CHIOS config text at line " + pos);
		}

		void expect(String token) {
			String line = next();
			if (!token.equals(line))
				throw new IllegalStateException(
						"Expected '" + token + "' but got '" + line + "' at line " + pos);
		}

		private String value(String key) {
			String line = next();
			int eq = line.indexOf('=');
			if (eq < 0)
				throw new IllegalStateException(
						"Expected key=value for '" + key + "' but got '" + line + "'");
			String k = line.substring(0, eq);
			if (!key.equals(k))
				throw new IllegalStateException(
						"Expected key '" + key + "' but got '" + k + "'");
			return line.substring(eq + 1);
		}

		double readDouble(String key) {
			return Double.parseDouble(value(key));
		}

		int readInt(String key) {
			return Integer.parseInt(value(key));
		}

		String readString(String key) {
			return value(key);
		}
	}
}
