/***********************************************************************
 * CHIOS Stage 10F: project configuration persistence service.
 *
 * Serialises and deserialises a ChiosProjectConfiguration to a
 * self-contained line-oriented text block. Doubles are written via
 * Double.toString() to guarantee exact round-trip through
 * Double.parseDouble() with no numerical drift.
 *
 * Stage 13B additions:
 *   - A typed V2 block format (CHIOS_PROJECT_CONFIG_V2) that records an
 *     explicit alignment type per block so that both straight-line and
 *     circular arc alignment configurations can be persisted. These typed
 *     blocks deserialise into ChiosAlignmentConfig descriptors consumed by
 *     ChiosAlignmentRegistry. The legacy V1 straight-line format keeps
 *     loading exactly as before (the alignment type is implied by the
 *     format version, with no implicit VPW300 fallback). The new methods are
 *     additive: the existing serialise/deserialise(ChiosProjectConfiguration)
 *     entry points and the V1 on-disk format are unchanged.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.List;

public final class ChiosProjectConfigurationPersistenceService {
	static final String HEADER = "CHIOS_PROJECT_CONFIG_V1";
	static final String HEADER_V2 = "CHIOS_PROJECT_CONFIG_V2";
	private static final String END = "END_CHIOS_PROJECT_CONFIG";
	private static final String ALIGNMENT_START = "ALIGNMENT";
	private static final String ALIGNMENT_END = "END_ALIGNMENT";
	private static final String TYPE = "type";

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

	/**
	 * Serialises a non-empty list of typed alignment configuration descriptors
	 * using the CHIOS_PROJECT_CONFIG_V2 format. Each alignment block records an
	 * explicit alignment type followed by the parameters for that type.
	 */
	public static String serialiseAlignmentConfigs(List<ChiosAlignmentConfig> configs) {
		if (configs == null || configs.isEmpty())
			throw new IllegalArgumentException(
					"CHIOS project configuration must contain at least one alignment");
		StringBuilder sb = new StringBuilder();
		line(sb, HEADER_V2);
		kv(sb, "alignments", configs.size());
		for (ChiosAlignmentConfig config : configs) {
			line(sb, ALIGNMENT_START);
			kv(sb, TYPE, config.getKind().name());
			kv(sb, "name", config.getAlignmentName());
			switch (config.getKind()) {
				case STRAIGHT_LINE:
					kv(sb, "malSlope", config.getMalSlope());
					kv(sb, "intercept", config.getIntercept());
					kv(sb, "fixedPierNum", config.getFixedPierNum());
					kv(sb, "expansionGap", config.getExpansionGap());
					break;
				case CIRCULAR_ARC:
					kv(sb, "centerEasting", config.getCenterEasting());
					kv(sb, "centerNorthing", config.getCenterNorthing());
					kv(sb, "radius", config.getRadius());
					kv(sb, "startAngle", config.getStartAngle());
					kv(sb, "sweepAngle", config.getSweepAngle());
					kv(sb, "direction", config.getDirection().name());
					break;
				default:
					throw new IllegalArgumentException(
							"Unsupported CHIOS alignment type: " + config.getKind());
			}
			line(sb, ALIGNMENT_END);
		}
		line(sb, END);
		return sb.toString();
	}

	/**
	 * Deserialises typed alignment configuration descriptors.
	 *
	 * Accepts both the legacy V1 straight-line format (alignment type implied
	 * by the format version) and the V2 typed format. A V2 alignment block that
	 * omits its type, or declares an unknown type, is rejected; a V2 circular
	 * arc block with an unknown direction is rejected. Any unknown header is
	 * rejected. There is no implicit VPW300 fallback.
	 */
	public static List<ChiosAlignmentConfig> deserialiseAlignmentConfigs(String text) {
		if (text == null || text.trim().isEmpty())
			throw new IllegalArgumentException("CHIOS project configuration text must not be empty");
		String[] lines = text.split("\r?\n");
		Parser p = new Parser(lines);

		String header = p.next();
		boolean typed;
		if (HEADER.equals(header))
			typed = false;
		else if (HEADER_V2.equals(header))
			typed = true;
		else
			throw new IllegalArgumentException("Unknown CHIOS project configuration header: " + header);

		int count = p.readInt("alignments");
		if (count <= 0)
			throw new IllegalArgumentException(
					"CHIOS project configuration must contain at least one alignment");

		List<ChiosAlignmentConfig> configs = new ArrayList<ChiosAlignmentConfig>();
		for (int i = 0; i < count; i++) {
			p.expect(ALIGNMENT_START);
			if (typed)
				configs.add(readTypedAlignment(p));
			else
				configs.add(readLegacyStraightAlignment(p));
			p.expect(ALIGNMENT_END);
		}
		p.expect(END);
		return configs;
	}

	private static ChiosAlignmentConfig readTypedAlignment(Parser p) {
		ChiosAlignmentConfig.Kind kind = ChiosAlignmentConfig.Kind.fromToken(p.readString(TYPE));
		String name = p.readString("name");
		switch (kind) {
			case STRAIGHT_LINE:
				return ChiosAlignmentConfig.straightLine(
						name,
						p.readDouble("malSlope"),
						p.readDouble("intercept"),
						p.readDouble("fixedPierNum"),
						p.readDouble("expansionGap"));
			case CIRCULAR_ARC:
				double centerEasting = p.readDouble("centerEasting");
				double centerNorthing = p.readDouble("centerNorthing");
				double radius = p.readDouble("radius");
				double startAngle = p.readDouble("startAngle");
				double sweepAngle = p.readDouble("sweepAngle");
				ChiosCircularArcAlignment.Direction direction =
						parseDirection(p.readString("direction"));
				return ChiosAlignmentConfig.circularArc(
						name, centerEasting, centerNorthing, radius, startAngle, sweepAngle, direction);
			default:
				throw new IllegalArgumentException("Unsupported CHIOS alignment type: " + kind);
		}
	}

	private static ChiosAlignmentConfig readLegacyStraightAlignment(Parser p) {
		String name = p.readString("name");
		double malSlope = p.readDouble("malSlope");
		double intercept = p.readDouble("intercept");
		double fixedPierNum = p.readDouble("fixedPierNum");
		double expansionGap = p.readDouble("expansionGap");
		return ChiosAlignmentConfig.straightLine(name, malSlope, intercept, fixedPierNum, expansionGap);
	}

	private static ChiosCircularArcAlignment.Direction parseDirection(String token) {
		if (token == null || token.trim().isEmpty())
			throw new IllegalArgumentException("CHIOS circular arc direction must not be empty");
		try {
			return ChiosCircularArcAlignment.Direction.valueOf(token.trim());
		}
		catch (IllegalArgumentException e) {
			throw new IllegalArgumentException("Unknown CHIOS circular arc direction: " + token.trim());
		}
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
