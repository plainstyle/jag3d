# CHIOS External Numerical Validation Framework — Stage 16C
Stage: 16C
Date: 2026-06-03
Status: FRAMEWORK ONLY — EXTERNAL EXCEL/MANUAL VALIDATION NOT YET COMPLETE

This document defines the framework for receiving and comparing external
numerical validation data against CHIOS outputs.  It is a readiness record;
no new mathematics is introduced, no GUI writeback is enabled, and no external
validation result is claimed.

---

## 1. Purpose

The external validation framework provides a structured intake process for
future comparison of CHIOS computed outputs against independently authored
datasets (e.g. Panos Excel worksheets, manual field calculations, or third-party
software outputs).

The framework:
- defines a machine-readable CSV input format for external comparison data
- specifies required comparison fields for both straight-line VPW300 and
  circular arc alignments
- establishes a tolerance policy and pass/fail classification rule
- defines an evidence retention process for accepted validation records
- records the dependency on Panos sign-off before any external result is claimed

---

## 2. EXTERNAL EXCEL/MANUAL VALIDATION IS NOT YET COMPLETE

**IMPORTANT: External Excel/manual validation has NOT been completed.**

No external dataset has been received, reviewed, or accepted as of Stage 16C.
This framework document establishes the intake process only.  No comparison
result should be recorded or cited until:

  (a) a populated validation dataset is supplied by Panos or another authorised
      reviewer, AND
  (b) all CONFIRMED rows in that dataset satisfy the tolerance policy in
      Section 6, AND
  (c) the reviewer counter-signs the evidence record.

---

## 3. Required External Input Format

External validation data must be supplied as a UTF-8 CSV file conforming to
the template at:

  JAG3D/resources/org/applied_geodesy/adjustment/network/chios/
  external_validation/chios_external_validation_template_stage16c.csv

Required headers (case-sensitive):

  case_id, alignment_type, alignment_id, point_id,
  expected_easting, expected_northing, expected_chainage,
  expected_radial_offset, expected_bhat,
  tolerance_m, source_reference, reviewer, review_status, notes

All fields must be present.  Rows with review_status = CONFIRMED must not
have empty values for point_id, alignment_type, expected_easting,
expected_northing, or tolerance_m.

---

## 4. Straight-Line VPW300 Comparison Fields

For straight-line VPW300 cases the following fields carry the primary
comparison data:

  alignment_type     : STRAIGHT_LINE
  alignment_id       : VPW300 (or named variant)
  point_id           : JAG3D point name (e.g. E589, E612)
  expected_easting   : independently computed JAG3D Y = Easting value (m)
  expected_northing  : independently computed JAG3D X = Northing value (m)
  expected_chainage  : independently computed chainage along alignment (m)
  expected_bhat      : independently computed BestFitLineIntercept (m),
                       if applicable
  tolerance_m        : absolute comparison tolerance (m)

CONVENTION: JAG3D X = Northing, JAG3D Y = Easting.
This convention is an invariant of every CHIOS writeback service and must be
respected by every external comparison row.

The primary CHIOS straight-line comparison quantities are:
  - adjusted Easting (JAG3D Y slot) for each dynamic point
  - adjusted Northing (JAG3D X slot) for each dynamic point
  - chainage s_k along the VPW300 alignment
  - BestFitLineIntercept bHat

---

## 5. Circular Arc Comparison Fields

For circular arc cases the following fields carry the primary comparison data:

  alignment_type       : CIRCULAR_ARC
  alignment_id         : arc name (e.g. ARC_TEST, ARC_001)
  point_id             : JAG3D point name
  expected_easting     : independently computed JAG3D Y = Easting value (m)
  expected_northing    : independently computed JAG3D X = Northing value (m)
  expected_chainage    : independently computed arc chainage s_k (m)
  expected_radial_offset : independently computed shared radial offset d (m)
  tolerance_m          : absolute comparison tolerance (m)

The primary CHIOS circular arc comparison quantities are:
  - arc chainage s_k (primary dynamic unknown per observation)
  - shared radial offset d
  - predicted Easting and Northing from arc geometry

NOTE: Circular arc backend preview is implemented and structurally validated.
Circular arc backend production writeback is guarded behind
ProductionWriteBackGuard.  Circular arc GUI writeback is DISABLED — see
Section 10 below.

---

## 6. Tolerance Policy

Default comparison tolerance: 1.0e-3 m (1 mm).

Individual rows may specify a tighter tolerance via the tolerance_m field.
A comparison row passes if and only if:

  |CHIOS_value − expected_value| ≤ tolerance_m

for every non-empty expected_* field in that row.

If any CONFIRMED row fails the tolerance test, the external validation result
for that row is FAIL.  Only rows with all non-empty expected_* fields
satisfying the tolerance produce a PASS result.

An empty expected_* field (for a permitted-optional field) is treated as
not-compared (neither pass nor fail) for that field.

---

## 7. Pass/Fail Classification

A row is classified as:

  PASS    — all non-empty expected_* fields satisfy tolerance_m, AND
             review_status = CONFIRMED
  FAIL    — at least one non-empty expected_* field violates tolerance_m, AND
             review_status = CONFIRMED
  PENDING — review_status is not CONFIRMED (row is awaiting reviewer decision)
  TEMPLATE — row is a template header or example row (not a real comparison)

No external validation run is complete until at least one row is classified
PASS with review_status = CONFIRMED.

---

## 8. Evidence Retention Process

Accepted validation records must be retained as follows:

  1. The original external CSV file is archived in:
       JAG3D/resources/org/applied_geodesy/adjustment/network/chios/
       external_validation/
     with a filename including the date and reviewer name.

  2. A summary report is appended to the numerical validation evidence file:
       JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/
       chios_numerical_validation_stage15c.txt
     (or a successor file created at that stage)

  3. The reviewer must counter-sign the summary report before it is committed.

  4. The git commit message for the accepted evidence must state:
       EXTERNAL VALIDATION ACCEPTED — <reviewer> — <date>

---

## 9. Panos Sign-Off Dependency

External validation of the circular arc workflow requires Panos sign-off on
the following, as documented in the Stage 16B sign-off package:

  - JAG3D X = Northing, JAG3D Y = Easting convention
  - chainage s_k as the primary arc dynamic unknown
  - shared radial offset d
  - direction and distance Jacobian assumptions for circular arc observations

Until the Stage 16B sign-off form is returned as CONFIRMED, no circular arc
external validation result should be cited as accepted.

The Stage 16B sign-off form is located at:
  JAG3D/resources/org/applied_geodesy/adjustment/network/chios/signoff/
  STAGE16B_PANOS_SIGNOFF_FORM.md

PANOS_SIGNOFF_STATUS = PENDING as of Stage 16C.

---

## 10. Circular Arc GUI Writeback Remains Disabled

CIRCULAR ARC GUI WRITEBACK IS DISABLED.

  ChiosAlignmentCapability.supportsWriteback(arc)      = false
  ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false

No GUI code path leads to ChiosCircularArcBackendProductionWorkflowService.
This status is enforced by the CHIOS gate suite and will not be changed
without a separate, explicitly gated stage.

External validation data may be collected and compared independently of GUI
writeback status.  Receipt of a passing external validation record does NOT
automatically enable circular arc GUI writeback.

---

## 11. Attorney / Public Disclosure Caution

No public disclosure, demonstration to third parties, publication, or filing
decision should proceed before:

  (a) attorney review is complete, AND
  (b) Panos sign-off is received, AND
  (c) external validation is accepted.

This framework document is an internal evidence-readiness record only.
