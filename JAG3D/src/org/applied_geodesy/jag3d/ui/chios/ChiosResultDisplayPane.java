/***********************************************************************
 * CHIOS Stage 10C: read-only JavaFX display for CHIOS result rows.
 *
 * Stage 17B: result pane layout polish. The title, coordinate convention and
 * status message now live in a distinct, opaque header band above the table.
 * The table starts below the header with a clear margin so it never overlaps
 * the header, and the pane paints an opaque background so underlying global
 * result tables do not visually bleed through.
 *
 * This class remains a read-only display projection. It never writes JAG3D
 * coordinates, observations, or project storage, and changes no mathematics.
 ***********************************************************************/
package org.applied_geodesy.jag3d.ui.chios;

import java.util.Locale;

import org.applied_geodesy.adjustment.network.chios.ChiosAdjustmentResult;
import org.applied_geodesy.adjustment.network.chios.ChiosGuiResultTableModel;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.util.Callback;

public final class ChiosResultDisplayPane extends BorderPane {
	/** Operator-facing title of the Pyrichios result pane. */
	public static final String TITLE = "Pyrichios trajectory results";

	// -----------------------------------------------------------------------
	// Stage 17B operator-facing status banners.
	//
	// READY / EMPTY / ERROR / COMMITTED reuse the backend model messages, which
	// already carry Pyrichios wording. The STALE banner is overridden here so
	// the operator is told to "Run Pyrichios preview again"; the backend model
	// constant ChiosGuiResultTableModel.STALE_MESSAGE is intentionally left
	// unchanged for backward compatibility.
	// -----------------------------------------------------------------------
	static final String STALE_BANNER =
			"Pyrichios trajectory result is stale. Run Pyrichios preview again before writeback.";

	private final Label titleLabel      = new Label(TITLE);
	private final Label conventionLabel = new Label(ChiosGuiResultTableModel.CONVENTION_LABEL);
	private final Label statusLabel     = new Label();
	private final VBox  headerContainer = new VBox(4);
	private final TableView<ChiosGuiResultTableModel.Row> table =
			new TableView<ChiosGuiResultTableModel.Row>();

	public ChiosResultDisplayPane() {
		this(ChiosGuiResultTableModel.empty());
	}

	public ChiosResultDisplayPane(ChiosGuiResultTableModel model) {
		this.init();
		this.setModel(model);
	}

	public static ChiosResultDisplayPane fromResult(ChiosAdjustmentResult result) {
		return new ChiosResultDisplayPane(ChiosGuiResultTableModel.fromResult(result));
	}

	public static ChiosResultDisplayPane fromPersistedText(String persistedText) {
		return new ChiosResultDisplayPane(ChiosGuiResultTableModel.fromPersistedText(persistedText));
	}

	public void setResult(ChiosAdjustmentResult result) {
		this.setModel(ChiosGuiResultTableModel.fromResult(result));
	}

	public void setPersistedText(String persistedText) {
		this.setModel(ChiosGuiResultTableModel.fromPersistedText(persistedText));
	}

	public void setModel(ChiosGuiResultTableModel model) {
		ChiosGuiResultTableModel safeModel = model == null ? ChiosGuiResultTableModel.empty() : model;
		this.table.setItems(FXCollections.observableArrayList(safeModel.getRows()));
		this.table.setPlaceholder(new Label(displayBanner(safeModel)));
		this.statusLabel.setText(statusLine(safeModel));
	}

	/**
	 * Operator-facing banner text for a model. STALE is overridden to the
	 * Pyrichios preview wording; all other states reuse the backend message.
	 */
	static String displayBanner(ChiosGuiResultTableModel model) {
		if (model == null)
			return ChiosGuiResultTableModel.EMPTY_MESSAGE;
		if (model.getState() == ChiosGuiResultTableModel.State.STALE)
			return STALE_BANNER;
		return model.getMessage() == null ? "" : model.getMessage();
	}

	/** Short status prefix, e.g. "Status: Ready". */
	static String statusPrefix(ChiosGuiResultTableModel.State state) {
		if (state == null)
			return "Status:";
		switch (state) {
			case READY:     return "Status: Ready";
			case EMPTY:     return "Status: Empty";
			case ERROR:     return "Status: Error";
			case STALE:     return "Status: Stale";
			case COMMITTED: return "Status: Committed";
			default:        return "Status:";
		}
	}

	/** Combined "Status: <state> — <banner>" line shown in the header band. */
	static String statusLine(ChiosGuiResultTableModel model) {
		if (model == null)
			return statusPrefix(ChiosGuiResultTableModel.State.EMPTY) + " — "
					+ ChiosGuiResultTableModel.EMPTY_MESSAGE;
		return statusPrefix(model.getState()) + " — " + displayBanner(model);
	}

	public TableView<ChiosGuiResultTableModel.Row> getTable() {
		return this.table;
	}

	private void init() {
		// --- Header band: title, coordinate convention, status -------------
		// A distinct, opaque container that sits above the table and never
		// overlaps the table headers or data rows.
		this.titleLabel.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
		this.conventionLabel.setStyle("-fx-text-fill: #4a5560; -fx-font-size: 11px;");
		this.statusLabel.setWrapText(true);
		this.statusLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #2b2b2b;");

		this.headerContainer.getChildren().setAll(
				this.titleLabel, this.conventionLabel, this.statusLabel);
		this.headerContainer.setFillWidth(true);
		this.headerContainer.setPadding(new Insets(10, 12, 10, 12));
		// Opaque header band with a bottom separator line.
		this.headerContainer.setStyle(
				"-fx-background-color: #eef2f6;"
				+ "-fx-border-color: #b8c2cc;"
				+ "-fx-border-width: 0 0 1 0;");

		// --- Result table ---------------------------------------------------
		this.table.setEditable(false);
		this.table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
		this.table.getColumns().add(stringColumn("Point id", new StringValue() {
			@Override public String get(ChiosGuiResultTableModel.Row row) {
				return row.getPointId();
			}
		}, 170.0));
		this.table.getColumns().add(stringColumn("Group", new StringValue() {
			@Override public String get(ChiosGuiResultTableModel.Row row) {
				return row.getDynamicGroupId();
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Chainage", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getChainage());
			}
		}, 95.0));
		this.table.getColumns().add(doubleColumn("Original E", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getOriginalEasting());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Original N", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getOriginalNorthing());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Adjusted E", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getAdjustedEasting());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Adjusted N", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getAdjustedNorthing());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("ΔE", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getDeltaEasting());
			}
		}, 115.0));
		this.table.getColumns().add(doubleColumn("ΔN", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getDeltaNorthing());
			}
		}, 115.0));
		this.table.getColumns().add(doubleColumn("Movement", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return row.getMovement();
			}
		}, 105.0));
		// Advanced/internal diagnostic column kept visible for the operator.
		this.table.getColumns().add(doubleColumn("Shared alignment parameter", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getSharedBHatIntercept());
			}
		}, 155.0));
		this.table.getColumns().add(stringColumn("VPW300", new StringValue() {
			@Override public String get(ChiosGuiResultTableModel.Row row) {
				return Boolean.toString(row.isVpw300Convention());
			}
		}, 80.0));

		// --- Assemble: opaque pane, header on top, table below header ------
		// Opaque background so underlying global result tables (variance,
		// statistics, etc.) do not visually bleed through the Pyrichios pane.
		this.setStyle("-fx-background-color: white;");
		this.setTop(this.headerContainer);
		this.setCenter(this.table);
		// The table starts below the header with adequate padding so the
		// header never overlaps the table headers or data rows.
		BorderPane.setMargin(this.table, new Insets(8, 0, 0, 0));
	}

	private static TableColumn<ChiosGuiResultTableModel.Row, String> stringColumn(
			String title,
			final StringValue value,
			double width) {
		TableColumn<ChiosGuiResultTableModel.Row, String> column =
				new TableColumn<ChiosGuiResultTableModel.Row, String>(title);
		column.setEditable(false);
		column.setPrefWidth(width);
		column.setCellValueFactory(param ->
				new ReadOnlyStringWrapper(value.get(param.getValue())));
		return column;
	}

	private static TableColumn<ChiosGuiResultTableModel.Row, Double> doubleColumn(
			String title,
			final DoubleValue value,
			double width) {
		TableColumn<ChiosGuiResultTableModel.Row, Double> column =
				new TableColumn<ChiosGuiResultTableModel.Row, Double>(title);
		column.setEditable(false);
		column.setPrefWidth(width);
		column.setCellValueFactory(param ->
				new ReadOnlyObjectWrapper<Double>(value.get(param.getValue())));
		column.setCellFactory(new Callback<TableColumn<ChiosGuiResultTableModel.Row, Double>, TableCell<ChiosGuiResultTableModel.Row, Double>>() {
			@Override
			public TableCell<ChiosGuiResultTableModel.Row, Double> call(TableColumn<ChiosGuiResultTableModel.Row, Double> tableColumn) {
				return new TableCell<ChiosGuiResultTableModel.Row, Double>() {
					@Override
					protected void updateItem(Double item, boolean empty) {
						super.updateItem(item, empty);
						this.setAlignment(Pos.CENTER_RIGHT);
						if (empty || item == null || Double.isNaN(item.doubleValue()) || Double.isInfinite(item.doubleValue()))
							this.setText("");
						else
							this.setText(String.format(Locale.ENGLISH, "%.6f", item.doubleValue()));
					}
				};
			}
		});
		return column;
	}

	private interface StringValue {
		String get(ChiosGuiResultTableModel.Row row);
	}

	private interface DoubleValue {
		Double get(ChiosGuiResultTableModel.Row row);
	}
}
