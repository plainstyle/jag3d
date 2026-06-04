/***********************************************************************
 * CHIOS Stage 10C: read-only JavaFX display for CHIOS result rows.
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
	private final Label stateLabel = new Label();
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
		this.table.setPlaceholder(new Label(safeModel.getMessage()));
		this.stateLabel.setText(safeModel.getMessage() == null ? "" : safeModel.getMessage());
	}

	public TableView<ChiosGuiResultTableModel.Row> getTable() {
		return this.table;
	}

	private void init() {
		Label titleLabel = new Label("Pyrichios trajectory results");
		Label conventionLabel = new Label(ChiosGuiResultTableModel.CONVENTION_LABEL);
		VBox header = new VBox(4, titleLabel, conventionLabel, this.stateLabel);
		header.setPadding(new Insets(8, 8, 6, 8));

		this.table.setEditable(false);
		this.table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
		this.table.getColumns().add(stringColumn("Point id", new StringValue() {
			@Override public String get(ChiosGuiResultTableModel.Row row) {
				return row.getPointId();
			}
		}, 170.0));
		this.table.getColumns().add(stringColumn("Dynamic group id", new StringValue() {
			@Override public String get(ChiosGuiResultTableModel.Row row) {
				return row.getDynamicGroupId();
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Chainage", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getChainage());
			}
		}, 95.0));
		this.table.getColumns().add(doubleColumn("Original Easting", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getOriginalEasting());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Original Northing", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getOriginalNorthing());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Adjusted Easting", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getAdjustedEasting());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Adjusted Northing", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getAdjustedNorthing());
			}
		}, 130.0));
		this.table.getColumns().add(doubleColumn("Delta Easting", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getDeltaEasting());
			}
		}, 115.0));
		this.table.getColumns().add(doubleColumn("Delta Northing", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return Double.valueOf(row.getDeltaNorthing());
			}
		}, 115.0));
		this.table.getColumns().add(doubleColumn("Movement", new DoubleValue() {
			@Override public Double get(ChiosGuiResultTableModel.Row row) {
				return row.getMovement();
			}
		}, 105.0));
		// TODO Stage 17B: move to advanced/internal column group or hide by default.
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

		this.setPadding(new Insets(6));
		this.setTop(header);
		this.setCenter(this.table);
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
