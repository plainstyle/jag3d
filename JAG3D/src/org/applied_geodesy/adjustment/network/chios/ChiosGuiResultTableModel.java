/***********************************************************************
 * CHIOS Stage 10C: read-only GUI result table model.
 *
 * This class is a display projection only. It reads immutable CHIOS result
 * data and never writes JAG3D coordinates, observations, or project storage.
 *
 * Stage 10L additions:
 * - State.STALE - preview result is stale; writeback must be rejected.
 * - State.COMMITTED - writeback has been applied to the raw network.
 * - Row.getChainage() - epoch / chainage identifier from ChiosPointResult.
 * - Row.getDeltaEasting() / Row.getDeltaNorthing() - before/after deltas.
 * - stale() / committed() factory methods.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ChiosGuiResultTableModel {
	public static final String CONVENTION_LABEL   = "JAG3D X = Northing, JAG3D Y = Easting";
	public static final String EMPTY_MESSAGE      = "No Pyrichios trajectory result is available.";
	public static final String ERROR_MESSAGE      = "Pyrichios result data could not be read.";
	public static final String READY_MESSAGE      = "Pyrichios trajectory result ready. Writeback not yet applied.";
	public static final String STALE_MESSAGE      = "Pyrichios trajectory result is stale. Run CHIOS preview again before writeback.";
	public static final String COMMITTED_MESSAGE  = "Pyrichios writeback committed. Dynamic Pyrichios points updated (JAG3D X = Northing, JAG3D Y = Easting).";

	public enum State {
		READY,
		EMPTY,
		ERROR,
		STALE,
		COMMITTED
	}

	private final State state;
	private final String message;
	private final List<Row> rows;

	private ChiosGuiResultTableModel(State state, String message, List<Row> rows) {
		this.state = state;
		this.message = message;
		this.rows = Collections.unmodifiableList(new ArrayList<Row>(rows));
	}

	public static ChiosGuiResultTableModel empty() {
		return new ChiosGuiResultTableModel(State.EMPTY, EMPTY_MESSAGE, Collections.<Row>emptyList());
	}

	public static ChiosGuiResultTableModel error(String detail) {
		String message = ERROR_MESSAGE;
		if (detail != null && !detail.trim().isEmpty())
			message += " " + detail.trim();
		return new ChiosGuiResultTableModel(State.ERROR, message, Collections.<Row>emptyList());
	}

	/** Creates a configuration-loaded model: no result yet, shows config banner. */
	public static ChiosGuiResultTableModel configurationLoaded(String configDetail) {
		String message = "Pyrichios configuration loaded." +
				(configDetail != null && !configDetail.trim().isEmpty()
						? " " + configDetail.trim() : "");
		return new ChiosGuiResultTableModel(State.EMPTY, message, Collections.<Row>emptyList());
	}

	/** Creates a stale model: preview result is no longer valid for writeback. */
	public static ChiosGuiResultTableModel stale() {
		return new ChiosGuiResultTableModel(State.STALE, STALE_MESSAGE, Collections.<Row>emptyList());
	}

	/** Creates a committed model: writeback has been applied; rows show the written values. */
	public static ChiosGuiResultTableModel committed(List<Row> rows) {
		return new ChiosGuiResultTableModel(State.COMMITTED, COMMITTED_MESSAGE,
				rows == null ? Collections.<Row>emptyList() : rows);
	}

	public static ChiosGuiResultTableModel fromPersistedFile(Path path) {
		if (path == null || !Files.isRegularFile(path))
			return empty();

		try {
			return fromPersistedText(new String(Files.readAllBytes(path), StandardCharsets.UTF_8));
		}
		catch (IOException e) {
			return error(e.getMessage());
		}
	}

	public static ChiosGuiResultTableModel fromPersistedText(String text) {
		if (text == null || text.trim().isEmpty())
			return empty();

		try {
			return fromResult(ChiosResultPersistenceService.deserialise(text));
		}
		catch (RuntimeException e) {
			return error(e.getMessage());
		}
	}

	public static ChiosGuiResultTableModel fromResult(ChiosAdjustmentResult result) {
		if (result == null)
			return empty();

		List<Row> rows = new ArrayList<Row>();
		for (ChiosGroupResult group : result.getGroupResults()) {
			for (ChiosPointResult point : group.getPointResults()) {
				rows.add(new Row(
						point.getPointName(),
						group.getGroupName(),
						point.getChainage(),
						point.getOriginalEasting(),
						point.getOriginalNorthing(),
						point.getAdjustedEasting(),
						point.getDerivedNorthing(),
						movement(point),
						group.getBHat(),
						isVpw300(group.getGroupName(), point.getPointName()),
						CONVENTION_LABEL));
			}
		}

		if (rows.isEmpty())
			return empty();
		return new ChiosGuiResultTableModel(State.READY, READY_MESSAGE, rows);
	}

	public State getState() {
		return this.state;
	}

	public boolean isReady() {
		return this.state == State.READY;
	}

	public boolean isEmpty() {
		return this.state == State.EMPTY;
	}

	public boolean isError() {
		return this.state == State.ERROR;
	}

	public boolean isStale() {
		return this.state == State.STALE;
	}

	public boolean isCommitted() {
		return this.state == State.COMMITTED;
	}

	public String getMessage() {
		return this.message;
	}

	public String getConventionLabel() {
		return CONVENTION_LABEL;
	}

	public List<Row> getRows() {
		return this.rows;
	}

	private static Double movement(ChiosPointResult point) {
		double originalEasting  = point.getOriginalEasting();
		double originalNorthing = point.getOriginalNorthing();
		double adjustedEasting  = point.getAdjustedEasting();
		double adjustedNorthing = point.getDerivedNorthing();
		if (!isFinite(originalEasting) || !isFinite(originalNorthing) ||
				!isFinite(adjustedEasting) || !isFinite(adjustedNorthing))
			return null;
		return Double.valueOf(Math.hypot(adjustedEasting - originalEasting,
				adjustedNorthing - originalNorthing));
	}

	private static boolean isFinite(double value) {
		return !Double.isNaN(value) && !Double.isInfinite(value);
	}

	private static boolean isVpw300(String groupName, String pointName) {
		return "VPW300".equals(groupName) ||
				(pointName != null && pointName.startsWith("VPW300("));
	}

	public static final class Row {
		private final String pointId;
		private final String dynamicGroupId;
		private final double chainage;
		private final double originalEasting;
		private final double originalNorthing;
		private final double adjustedEasting;
		private final double adjustedNorthing;
		private final Double movement;
		private final double sharedBHatIntercept;
		private final boolean vpw300Convention;
		private final String conventionLabel;

		private Row(
				String pointId,
				String dynamicGroupId,
				double chainage,
				double originalEasting,
				double originalNorthing,
				double adjustedEasting,
				double adjustedNorthing,
				Double movement,
				double sharedBHatIntercept,
				boolean vpw300Convention,
				String conventionLabel) {
			this.pointId           = pointId;
			this.dynamicGroupId    = dynamicGroupId;
			this.chainage          = chainage;
			this.originalEasting   = originalEasting;
			this.originalNorthing  = originalNorthing;
			this.adjustedEasting   = adjustedEasting;
			this.adjustedNorthing  = adjustedNorthing;
			this.movement          = movement;
			this.sharedBHatIntercept = sharedBHatIntercept;
			this.vpw300Convention  = vpw300Convention;
			this.conventionLabel   = conventionLabel;
		}

		public String getPointId() {
			return this.pointId;
		}

		public String getDynamicGroupId() {
			return this.dynamicGroupId;
		}

		/** Epoch / chainage identifier from the CHIOS dynamic point ID. */
		public double getChainage() {
			return this.chainage;
		}

		public double getOriginalEasting() {
			return this.originalEasting;
		}

		public double getOriginalNorthing() {
			return this.originalNorthing;
		}

		public double getAdjustedEasting() {
			return this.adjustedEasting;
		}

		public double getAdjustedNorthing() {
			return this.adjustedNorthing;
		}

		/** Adjusted Easting minus original Easting; NaN if originals are unavailable. */
		public double getDeltaEasting() {
			return this.adjustedEasting - this.originalEasting;
		}

		/** Adjusted Northing minus original Northing; NaN if originals are unavailable. */
		public double getDeltaNorthing() {
			return this.adjustedNorthing - this.originalNorthing;
		}

		public Double getMovement() {
			return this.movement;
		}

		public double getSharedBHatIntercept() {
			return this.sharedBHatIntercept;
		}

		public boolean isVpw300Convention() {
			return this.vpw300Convention;
		}

		public String getConventionLabel() {
			return this.conventionLabel;
		}
	}
}
