/***********************************************************************
 * CHIOS Stage 8: result persistence service.
 *
 * Serialises a ChiosAdjustmentResult to a self-contained text block and
 * deserialises it back without any numerical drift. The original JAG3D
 * coordinate files and point storage are never touched.
 *
 * Format: line-oriented key=value with section markers. Doubles are
 * written via Double.toString() which guarantees exact round-trip through
 * Double.parseDouble().
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.util.ArrayList;
import java.util.List;

public final class ChiosResultPersistenceService {

	static final String HEADER = "CHIOS_RESULT_V1";
	private static final String END = "END_CHIOS_RESULT";
	private static final String GROUP_START = "GROUP";
	private static final String GROUP_END = "END_GROUP";
	private static final String POINT_START = "POINT";
	private static final String POINT_END = "END_POINT";

	private ChiosResultPersistenceService() {
	}

	public static String serialise(ChiosAdjustmentResult result) {
		StringBuilder sb = new StringBuilder();
		line(sb, HEADER);
		kv(sb, "converged", result.isConverged());
		kv(sb, "maxAbsDx", result.getMaxAbsDx());
		kv(sb, "groups", result.getGroupResults().size());
		for (ChiosGroupResult group : result.getGroupResults()) {
			line(sb, GROUP_START);
			kv(sb, "groupName", group.getGroupName());
			kv(sb, "bHat", group.getBHat());
			kv(sb, "sigmaBHat", group.getSigmaBHat());
			kv(sb, "sourceObservationCount", group.getSourceObservationCount());
			kv(sb, "converged", group.isConverged());
			kv(sb, "points", group.getPointResults().size());
			for (ChiosPointResult point : group.getPointResults()) {
				line(sb, POINT_START);
				kv(sb, "pointName", point.getPointName());
				kv(sb, "groupName", point.getGroupName());
				kv(sb, "chainage", point.getChainage());
				kv(sb, "originalEasting", point.getOriginalEasting());
				kv(sb, "originalNorthing", point.getOriginalNorthing());
				kv(sb, "adjustedEasting", point.getAdjustedEasting());
				kv(sb, "derivedNorthing", point.getDerivedNorthing());
				kv(sb, "sigmaEasting", point.getSigmaEasting());
				kv(sb, "converged", point.isConverged());
				line(sb, POINT_END);
			}
			line(sb, GROUP_END);
		}
		line(sb, END);
		return sb.toString();
	}

	public static ChiosAdjustmentResult deserialise(String text) {
		String[] lines = text.split("\r?\n");
		Parser p = new Parser(lines);
		p.expect(HEADER);
		boolean converged = p.readBoolean("converged");
		double maxAbsDx = p.readDouble("maxAbsDx");
		int groupCount = p.readInt("groups");

		List<ChiosGroupResult> groupResults = new ArrayList<ChiosGroupResult>();
		for (int g = 0; g < groupCount; g++) {
			p.expect(GROUP_START);
			String groupName = p.readString("groupName");
			double bHat = p.readDouble("bHat");
			double sigmaBHat = p.readDouble("sigmaBHat");
			int obsCount = p.readInt("sourceObservationCount");
			boolean groupConverged = p.readBoolean("converged");
			int pointCount = p.readInt("points");

			List<ChiosPointResult> pointResults = new ArrayList<ChiosPointResult>();
			for (int pt = 0; pt < pointCount; pt++) {
				p.expect(POINT_START);
				String pointName = p.readString("pointName");
				String pointGroup = p.readString("groupName");
				double chainage = p.readDouble("chainage");
				double originalEasting = Double.NaN;
				double originalNorthing = Double.NaN;
				if (p.hasKey("originalEasting")) {
					originalEasting = p.readDouble("originalEasting");
					originalNorthing = p.readDouble("originalNorthing");
				}
				double easting = p.readDouble("adjustedEasting");
				double northing = p.readDouble("derivedNorthing");
				double sigmaE = p.readDouble("sigmaEasting");
				boolean pointConverged = p.readBoolean("converged");
				p.expect(POINT_END);
				pointResults.add(new ChiosPointResult(pointName, pointGroup, chainage,
						originalEasting, originalNorthing,
						easting, northing, sigmaE, pointConverged));
			}
			p.expect(GROUP_END);
			groupResults.add(new ChiosGroupResult(groupName, bHat, sigmaBHat, obsCount,
					pointResults, groupConverged));
		}
		p.expect(END);
		return new ChiosAdjustmentResult(converged, maxAbsDx, groupResults);
	}

	private static void line(StringBuilder sb, String token) {
		sb.append(token).append('\n');
	}

	private static void kv(StringBuilder sb, String key, boolean value) {
		sb.append(key).append('=').append(value).append('\n');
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
			throw new IllegalStateException("Unexpected end of CHIOS result text at line " + pos);
		}

		private String peek() {
			int peekPos = pos;
			while (peekPos < lines.length) {
				String line = lines[peekPos].trim();
				if (!line.isEmpty())
					return line;
				peekPos++;
			}
			throw new IllegalStateException("Unexpected end of CHIOS result text at line " + pos);
		}

		boolean hasKey(String key) {
			String line = peek();
			int eq = line.indexOf('=');
			return eq >= 0 && key.equals(line.substring(0, eq));
		}

		void expect(String token) {
			String line = next();
			if (!token.equals(line))
				throw new IllegalStateException("Expected '" + token + "' but got '" + line + "' at line " + pos);
		}

		private String value(String key) {
			String line = next();
			int eq = line.indexOf('=');
			if (eq < 0)
				throw new IllegalStateException("Expected key=value line for '" + key + "' but got '" + line + "'");
			String k = line.substring(0, eq);
			if (!key.equals(k))
				throw new IllegalStateException("Expected key '" + key + "' but got '" + k + "'");
			return line.substring(eq + 1);
		}

		boolean readBoolean(String key) {
			return Boolean.parseBoolean(value(key));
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
