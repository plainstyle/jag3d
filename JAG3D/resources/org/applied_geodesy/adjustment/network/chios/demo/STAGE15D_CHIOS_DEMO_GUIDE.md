# CHIOS Demonstration Guide — Stage 15D
Stage: 15D
Date: 2026-06-03
Audience: Panos / client review
Status: DEMONSTRATION PACKAGE — no new mathematics, no GUI arc writeback enablement

---

## 1. Purpose of This Demo

This demonstration shows the current production-ready capability of the CHIOS
(CHainage-Integrated Observation System) adjustment workflow as implemented in
JAG3D at Stage 15D.  Its purpose is to give Panos and the client a clear and
accurate picture of:

  - what works end-to-end and is safe to use in production today
  - what has been implemented but requires further sign-off before production use
  - what is explicitly disabled and the reasons why
  - what numerical and theory validation evidence exists

This is a review package, not a feature release.  Nothing demonstrated here
changes the production boundary that was established at Stage 15A/15B/15C.

---

## 2. Straight-Line VPW300 Demo Workflow

STRAIGHT-LINE PRODUCTION WRITEBACK: SUPPORTED

The VPW300 straight-line alignment is fully supported through all stages:
configuration, geometry, preview, writeback, and GUI workflow.

### 2.1 What to demonstrate

  Step 1: Run all gates first
    bash JAG3D/scripts/run_chios_stage15d_all_gates.sh
    All 47 gates must print PASSED.

  Step 2: Print the numerical validation helper
    bash JAG3D/scripts/chios_stage15c_numerical_validation_pack.sh
    Confirm branch, commit, and tag appear in output.

  Step 3: Open the VPW300 validation project in JAG3D
    File > Open
    Navigate to:
      JAG3D/resources/org/applied_geodesy/adjustment/network/chios/
        manual_validation/vpw300_validation
    The project contains:
      VPW300-A and VPW300-B  (stable / reference points)
      VPW300(4,N,589) and VPW300(4,N,612)  (dynamic CHIOS points)

  Step 4: Load the CHIOS configuration
    Analysis > Load CHIOS configuration
    Select:
      JAG3D/resources/org/applied_geodesy/adjustment/network/chios/
        VPW300_chios_config.chios
    Expected: confirmation listing alignment VPW300.

  Step 5: Run CHIOS Preview
    Analysis > CHIOS preview
    Expected:
      - CHIOS result table populated with adjusted Easting and derived Northing
      - Raw point coordinates in the JAG3D table are NOT changed at this stage

  Step 6: Run CHIOS Writeback
    Analysis > CHIOS writeback
    Confirm the dialog.
    Expected:
      - Dynamic point JAG3D X receives derived Northing (N = m_al * E + bHat)
      - Dynamic point JAG3D Y receives adjusted Easting from the solve
      - Stable/reference points VPW300-A and VPW300-B are unchanged
      - Ordinary observations are unchanged

### 2.2 VPW300 straight-line coordinate convention

  CONVENTION: JAG3D X = Northing
  CONVENTION: JAG3D Y = Easting

  In every Point2D constructor:  new Point2D(name, northing, easting)
  In every writeback:  setX0(northing)  and  setY0(easting)

  This convention is not the default across all JAG3D code.  It is a
  deliberate, tested CHIOS-specific invariant that must be preserved.

### 2.3 VPW300 model parameters (from VPW300_chios_config.chios)

  malSlope  = -1.5326389678761156   (alignment slope, fixed, not adjusted)
  intercept = 703835.6769975584     (nominal bHat; adjusted by solver)

  The adjustment recovers the bHat to within SOLVE_TOL = 1.0e-4 m when
  started from a perturbed initial value.

---

## 3. Circular Arc Backend Demo Workflow

CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD
CIRCULAR ARC GUI WRITEBACK: DISABLED

### 3.1 What to demonstrate (backend only)

The circular arc backend workflow can be demonstrated at the code and gate
level only.  It cannot be demonstrated through the JAG3D GUI because
ChiosAlignmentCapability.supportsWriteback(arc) = false.

  Step 1: Show the arc gate output
    The circular arc backend production writeback guard test section of
    run_chios_stage15d_all_gates.sh proves:
      - production backend writeback succeeds with explicit guard
      - dynamic arc points receive JAG3D X = Northing and Y = Easting
      - stable/reference points remain unchanged
      - snapshot + rollback protects against partial mutation

  Step 2: Show the Stage 15C numerical evidence
    Open: JAG3D/resources/org/applied_geodesy/adjustment/network/chios/
            audit/chios_numerical_validation_stage15c.txt
    Key values:
      RADIUS = 100.0 m
      SWEEP = pi/2 rad (quarter arc, CCW from east)
      ARC_LENGTH = 157.079633 m
      DERIVATIVE_TOLERANCE_RTOL = 1.0e-5
      WRITEBACK_TOLERANCE = 1.0e-4 m

  Step 3: Show the Panos reconciliation report
    Open: JAG3D/resources/org/applied_geodesy/adjustment/network/chios/
            audit/STAGE15B_PANOS_THEORY_RECONCILIATION.md
    Key sections:
      Section 11: arc geometry parameterisation
      Section 12: chainage s_k + shared radial offset d
      Section 13: observation Jacobians
      Section 14: production backend guard

### 3.2 What the circular arc backend workflow proves

  - The arc geometry (centre, radius, sweep, direction) is correctly
    parameterised as per Panos' model.
  - Arc chainage s_k is the per-epoch primary unknown.
  - Shared radial offset d is the group unknown.
  - Derived E and N coordinates are correct at start, mid, and end of both
    CCW and CW arcs.
  - Partial derivatives ∂E/∂s, ∂N/∂s, ∂E/∂d, ∂N/∂d agree with central
    finite differences to within RTOL = 1.0e-5.
  - Direction and distance observation Jacobians (chain rule) agree with
    finite differences.
  - For two dynamic points on the same arc, ∂direction/∂d = 0 exactly
    (scale-invariant; proved analytically, confirmed numerically).
  - Production backend writeback writes JAG3D X = Northing and Y = Easting
    correctly after the solve converges.

---

## 4. What Is Safe to Demonstrate

  SAFE:
    - VPW300 straight-line preview, writeback, and GUI workflow
    - JAG3D VPW300 validation project open/run/save
    - Gate runner output (all 47 gates)
    - Stage 15A technical audit
    - Stage 15B Panos reconciliation report and checklist
    - Stage 15C numerical validation evidence
    - Circular arc backend production writeback (code / gate level only)
    - Arc Jacobian correctness (FD comparison)
    - Arc geometry parameterisation correctness

  NOT SAFE (do not demonstrate, show, or suggest as available):
    - Circular arc GUI writeback (DISABLED — ChiosAlignmentCapability gate)
    - Any clothoid geometry, workflow, or configuration (NOT IMPLEMENTED)
    - Any equation-alignment workflow (NOT IMPLEMENTED)
    - Circular arc backend production writeback through the JAG3D GUI
      (no GUI path exists; do not suggest creating one)

---

## 5. Expected Outputs

After running run_chios_stage15d_all_gates.sh the operator should see:

  ALL 47 CHIOS GATES PASSED

The gate sections most relevant to the demo are:

  ChiosVPW300AdjustmentSolveTest:
    CHIOS VPW300 ADJUSTMENT SOLVE OK

  ChiosReadWriteAdapterWorkflowTest:
    CHIOS READ-WRITE ADAPTER WORKFLOW OK  (or equivalent)

  ChiosCircularArcBackendProductionWriteBackGuardTest:
    CHIOS CIRCULAR ARC BACKEND PRODUCTION WRITEBACK GUARD GATE PASSED

  ChiosStage15CNumericalValidationPackTest:
    CHIOS STAGE 15C NUMERICAL VALIDATION PACK GATE PASSED

  ChiosStage15DDemonstrationPackageTest:
    CHIOS STAGE 15D DEMONSTRATION PACKAGE GATE PASSED

---

## 6. Screenshots Placeholder List

The following screenshots should be captured during a live demo session
and attached to the evidence record:

  SCREENSHOT-01: Gate runner output — "ALL 47 CHIOS GATES PASSED"
  SCREENSHOT-02: JAG3D with vpw300_validation project open (pre-preview)
  SCREENSHOT-03: CHIOS result table after preview (adjusted Easting / derived Northing)
  SCREENSHOT-04: Dynamic point coordinates after writeback (JAG3D X = Northing, Y = Easting)
  SCREENSHOT-05: Stable/reference point coordinates unchanged after writeback
  SCREENSHOT-06: Stage 15C numerical evidence file open in text editor
  SCREENSHOT-07: Stage 15B Panos reconciliation report open

---

## 7. Operator Checklist

Before starting the demo:

  [ ] run_chios_stage15d_all_gates.sh runs cleanly and prints ALL 47 CHIOS GATES PASSED
  [ ] Branch: chios-stage15d-demonstration-package
  [ ] Tag: chios-stage15d-demonstration-package-pass (or current HEAD tag)
  [ ] VPW300 validation project opens in JAG3D without errors
  [ ] VPW300_chios_config.chios loads correctly in JAG3D

During the demo:

  [ ] CHIOS preview runs without errors
  [ ] CHIOS result table is populated
  [ ] CHIOS writeback runs without errors
  [ ] JAG3D X = Northing for dynamic points confirmed
  [ ] JAG3D Y = Easting for dynamic points confirmed
  [ ] Stable/reference points confirmed unchanged

After the demo:

  [ ] Capture all required screenshots (see Section 6)
  [ ] Record Panos' sign-off decisions on STAGE15B_PANOS_REVIEW_CHECKLIST.md
  [ ] Record any numerical discrepancies for follow-up

---

## 8. Limitations and Caveats

  L1. The VPW300 test geometry (two stable points, two dynamic points, eight
      observations) is a minimal synthetic fixture.  Real production data will
      have more points and observations.  The gate proves the solver and
      workflow are correct; it does not constitute a field-data survey
      acceptance test.

  L2. The circular arc geometry used in the gate tests is synthetic
      (R = 100 m, sweep = π/2, centre = (1000, 2000)).  No real VPW300 arc
      survey data has been used.  Arc numerical validation against real data
      is a separate sign-off item (see Section 9).

  L3. The JAG3D X = Northing / Y = Easting convention is a CHIOS-specific
      invariant.  It is not the universal JAG3D convention.  Any operator
      reading raw JAG3D output must be aware of this mapping.

  L4. Only Direction and HorizontalDistance observation types are supported
      for arc-involving observations.  Zenith angles and slope distances are
      actively rejected by the production guard.

  L5. The alignment slope m_al and nominal bHat for VPW300 are derived from
      the two anchor point coordinates in ChiosStraightProjectFactory.  These
      have not been independently confirmed against the physical VPW300 survey
      monument coordinates by Panos.

---

## 9. Remaining Sign-Off Items Before Arc GUI Writeback

CIRCULAR ARC GUI WRITEBACK: DISABLED

The following sign-off steps must be completed before arc GUI writeback can
be enabled.  None are complete at Stage 15D.

  SO-1 (Panos theory sign-off):
    Panos reviews and signs off assumptions A1–A7 in
    STAGE15B_PANOS_REVIEW_CHECKLIST.md.  This has NOT been done.

  SO-2 (external Excel/manual validation):
    The circular arc preview result is compared against an independent
    Excel spreadsheet or external solver.
    This is a SEPARATE sign-off item; it has NOT been completed.
    Stage 15D does not constitute this comparison.

  SO-3 (field-data validation):
    A real VPW300 arc dataset with known coordinates is used to verify
    the circular arc preview matches the expected output.  This has NOT
    been done.

  SO-4 (GUI enablement stage):
    A dedicated stage changes ChiosAlignmentCapability.supportsWriteback(arc)
    to true, adds a new GUI arc writeback gate, and extends
    ChiosGuiWorkflowService accordingly.  This MUST NOT proceed before
    SO-1 through SO-3 are complete.

---

## 10. Audit and Validation Pack Index

The following documents form the CHIOS audit and validation pack at Stage 15D:

  Stage 15A — Technical Audit Freeze:
    JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/
      STAGE15A_TECHNICAL_AUDIT.md
      chios_capability_matrix_stage15a.txt

  Stage 15B — Panos Theory Reconciliation:
    JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/
      STAGE15B_PANOS_THEORY_RECONCILIATION.md
      STAGE15B_PANOS_REVIEW_CHECKLIST.md

  Stage 15C — Numerical Validation:
    JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/
      STAGE15C_NUMERICAL_VALIDATION.md
      chios_numerical_validation_stage15c.txt

  Stage 15D — Demonstration Package (this document):
    JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/
      STAGE15D_CHIOS_DEMO_GUIDE.md
      STAGE15D_DEMO_SCRIPT.md
      chios_demo_expected_outputs_stage15d.txt

---
End of CHIOS Stage 15D Demonstration Guide.
