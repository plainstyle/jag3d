/***********************************************************************
 * CHIOS Stage 4: read-only VPW300 fixture reader.
 *
 * Reads vpw300_fixture.csv from the classpath, derives alignment
 * parameters from the two anchor coordinates, and builds a raw
 * NetworkAdjustment containing plain Point2D objects (not yet
 * DynamicPoint2D) and unadjusted Direction/HorizontalDistance
 * observations — exactly the kind of network that a JAG3D project
 * produces before any CHIOS stage runs.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.applied_geodesy.adjustment.network.NetworkAdjustment;
import org.applied_geodesy.adjustment.network.observation.Direction;
import org.applied_geodesy.adjustment.network.observation.HorizontalDistance;
import org.applied_geodesy.adjustment.network.point.Point2D;

public final class ChiosVPW300FixtureReader {
	private ChiosVPW300FixtureReader() {
	}

	public static final class FixtureNetwork {
		private final NetworkAdjustment network;
		private final ChiosStraightProjectSpec.AlignmentParameters alignment;

		FixtureNetwork(NetworkAdjustment network, ChiosStraightProjectSpec.AlignmentParameters alignment) {
			this.network = network;
			this.alignment = alignment;
		}

		public NetworkAdjustment getNetwork() {
			return this.network;
		}

		public ChiosStraightProjectSpec.AlignmentParameters getAlignment() {
			return this.alignment;
		}
	}

	public static FixtureNetwork load() throws IOException {
		InputStream is = ChiosVPW300FixtureReader.class.getResourceAsStream("vpw300_fixture.csv");
		if (is == null)
			throw new IOException("vpw300_fixture.csv not found on classpath");
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
			return parse(reader);
		}
	}

	private static FixtureNetwork parse(BufferedReader reader) throws IOException {
		Map<String, Point2D> points = new LinkedHashMap<String, Point2D>();
		List<String[]> observationLines = new ArrayList<String[]>();
		ChiosStraightProjectSpec.AlignmentParameters alignment = null;
		double malSlope = 0.0;
		double bHat = 0.0;

		String line;
		while ((line = reader.readLine()) != null) {
			line = line.trim();
			if (line.isEmpty() || line.startsWith("#"))
				continue;
			String[] tokens = line.split(";", -1);
			String type = tokens[0].trim();

			if ("ALIGNMENT".equals(type)) {
				String name = tokens[1].trim();
				double northingA = Double.parseDouble(tokens[2].trim());
				double eastingA  = Double.parseDouble(tokens[3].trim());
				double northingB = Double.parseDouble(tokens[4].trim());
				double eastingB  = Double.parseDouble(tokens[5].trim());
				malSlope = (northingA - northingB) / (eastingA - eastingB);
				bHat     = northingA - malSlope * eastingA;
				alignment = new ChiosStraightProjectSpec.AlignmentParameters(name, malSlope, bHat);

			} else if ("STABLE".equals(type)) {
				String name    = tokens[1].trim();
				double northing = Double.parseDouble(tokens[2].trim());
				double easting  = Double.parseDouble(tokens[3].trim());
				points.put(name, new Point2D(name, northing, easting));

			} else if ("DYNAMIC".equals(type)) {
				String name    = tokens[1].trim();
				double easting  = Double.parseDouble(tokens[2].trim());
				double northing = malSlope * easting + bHat;
				points.put(name, new Point2D(name, northing, easting));

			} else if ("DIR".equals(type) || "DIST".equals(type)) {
				observationLines.add(tokens);
			}
		}

		if (alignment == null)
			throw new IOException("vpw300_fixture.csv has no ALIGNMENT row");

		for (String[] tokens : observationLines) {
			String obsType  = tokens[0].trim();
			int    id       = Integer.parseInt(tokens[1].trim());
			String fromName = tokens[2].trim();
			String toName   = tokens[3].trim();
			Point2D from = points.get(fromName);
			Point2D to   = points.get(toName);
			if (from == null)
				throw new IOException("Unknown point in fixture: " + fromName);
			if (to == null)
				throw new IOException("Unknown point in fixture: " + toName);

			if ("DIR".equals(obsType))
				new Direction(id, from, to, 0.0, 0.0, 0.0, 0.003, 0.0);
			else
				new HorizontalDistance(id, from, to, 0.0, 0.0, 0.0, 0.003, 0.0);
		}

		NetworkAdjustment network = new NetworkAdjustment();
		for (Point2D point : points.values())
			if (!network.addNewPoint(point, null))
				throw new IOException("Point not accepted into NetworkAdjustment: " + point.getName());

		return new FixtureNetwork(network, alignment);
	}
}
