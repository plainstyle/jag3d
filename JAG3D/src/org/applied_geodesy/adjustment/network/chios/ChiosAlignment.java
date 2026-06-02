/***********************************************************************
 * CHIOS alignment geometry contract.
 ***********************************************************************/
package org.applied_geodesy.adjustment.network.chios;

public interface ChiosAlignment {
	String getAlignmentName();

	ChiosAlignmentProjection project(double northing, double easting);

	double getChainage(double northing, double easting);

	double getDerivedNorthing(double freeCoordinate);

	double getDerivedEasting(double freeCoordinate);

	boolean isDynamicPointOnAlignment(ChiosDynamicPointId id);
}
