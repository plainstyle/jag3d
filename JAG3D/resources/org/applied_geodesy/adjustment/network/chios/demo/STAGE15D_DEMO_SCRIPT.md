# CHIOS Demo Script — Stage 15D
Stage: 15D
Date: 2026-06-03
Audience: Panos / client review
Format: Step-by-step presentation flow

---

## Slide / Step 1 — Introduce the Problem

"Introduce the problem: CHIOS adjusts the coordinates of dynamic pier and
bearing points along a structural alignment using terrestrial geodetic
observations from stable reference points."

Key points to cover:
  - Structural alignment monitoring context
  - Why standard JAG3D is insufficient (dynamic points move along the alignment)
  - CHIOS solution: constrained adjustment along the alignment geometry
  - Two alignment types implemented: straight-line and circular arc
  - Current production boundary: straight-line workflow fully operational;
    circular arc requires further sign-off

Say explicitly:
  "The straight-line VPW300 workflow is in production.
   The circular arc workflow is implemented and validated mathematically,
   but circular arc GUI writeback is disabled pending Panos sign-off and
   external validation."

---

## Slide / Step 2 — Show the Straight-Line VPW300 Workflow

"Show the straight-line VPW300 preview and writeback through the JAG3D GUI."

Action steps:
  a. Open the VPW300 validation project:
       File > Open > manual_validation/vpw300_validation
  b. Load the CHIOS configuration:
       Analysis > Load CHIOS configuration > VPW300_chios_config.chios
  c. Run CHIOS Preview:
       Analysis > CHIOS preview
       Point out: result table shows adjusted Easting and derived Northing.
       Point out: raw JAG3D coordinates are NOT mutated during preview.
  d. Run CHIOS Writeback:
       Analysis > CHIOS writeback
       Point out: JAG3D X = Northing (derived), JAG3D Y = Easting (adjusted).
       Point out: stable/reference points VPW300-A and VPW300-B are unchanged.

Key message:
  "The straight-line workflow correctly recovers the alignment from perturbed
   starting values.  The JAG3D X = Northing / Y = Easting convention is
   enforced and tested at every stage."

---

## Slide / Step 3 — Show the Circular Arc Capability Boundary

"Show where the circular arc implementation stands and why GUI writeback
is disabled at this stage."

Action steps:
  a. Open the Stage 15A technical audit:
       STAGE15A_TECHNICAL_AUDIT.md
       Point to Section 2: Circular Arc Capability.
       Read out: "CIRCULAR ARC GUI WRITEBACK: DISABLED"
  b. Open the Stage 15B Panos reconciliation report:
       STAGE15B_PANOS_THEORY_RECONCILIATION.md
       Point to Section 16: Assumptions Still Requiring Panos Confirmation.
       Point to Section 18: Recommended Sign-Off Procedure.
  c. Open the Panos review checklist:
       STAGE15B_PANOS_REVIEW_CHECKLIST.md
       Step through each unchecked item.

Key message:
  "The circular arc capability boundary is explicit and intentional.
   Enabling GUI arc writeback requires Panos to confirm these assumptions.
   Nothing in Stage 15D changes this boundary."

---

## Slide / Step 4 — Show the Circular Arc Backend Preview and Writeback Evidence

"Show the circular arc backend mathematical validation — code and gate level."

Action steps:
  a. Run the full gate suite:
       bash JAG3D/scripts/run_chios_stage15d_all_gates.sh
       Point to:
         - ChiosCircularArcDynamicParameterisationTest: PASSED
         - ChiosCircularArcObservationJacobianTest: PASSED
         - ChiosCircularArcBackendProductionWriteBackGuardTest: PASSED
  b. Open the Stage 15C numerical evidence file:
       chios_numerical_validation_stage15c.txt
       Point to SECTION 2: circular arc geometry constants.
       Point to SECTION 3: derivative finite-difference tolerances.
       Point to SECTION 4: writeback tolerances.
  c. Show the arc geometry:
       RADIUS = 100.0 m,  SWEEP = pi/2 (quarter arc),  CCW from east
       s_k = chainage (arc-length from start monument) — per-epoch unknown
       d   = radial offset — shared group unknown

Key message:
  "The arc maths is correct and tested.  The structural parallel with the
   straight-line model (one per-epoch unknown + one shared group unknown)
   is sound.  What is missing is field-data confirmation and Panos sign-off."

---

## Slide / Step 5 — Show the Audit and Validation Packs

"Walk through the audit and validation evidence pack that was built over
Stages 15A, 15B, 15C, and 15D."

Action steps:
  a. Stage 15A: STAGE15A_TECHNICAL_AUDIT.md
       - capability boundary at the technical audit freeze
       - GUI safety boundary (three independent layers)
       - backend production guard boundary
  b. Stage 15B: STAGE15B_PANOS_THEORY_RECONCILIATION.md
       - full mathematical theory reconciliation
       - all assumptions mapped to implementation
  c. Stage 15C: STAGE15C_NUMERICAL_VALIDATION.md
       - all numerical tolerances documented
       - FD derivative checks, writeback tolerances
  d. Stage 15D: STAGE15D_CHIOS_DEMO_GUIDE.md (this demo)
       - safe / not-safe boundary explicit
       - operator checklist
       - remaining sign-off items listed

Key message:
  "This is a defensible, layered audit trail.  Each stage adds a new
   evidence layer without breaking any previous gate."

---

## Slide / Step 6 — Close with Remaining Sign-Off Items

"Close by naming exactly what must happen before arc GUI writeback is enabled."

Read out the four sign-off items:

  SO-1 (Panos theory sign-off):
    Panos reviews and signs off assumptions A1–A7 in
    STAGE15B_PANOS_REVIEW_CHECKLIST.md.

  SO-2 (external Excel/manual validation):
    Circular arc preview result compared against an independent Excel
    spreadsheet or external solver.
    This is a SEPARATE sign-off item.
    Stage 15D does NOT constitute this comparison.

  SO-3 (field-data validation):
    Real VPW300 arc survey data used to verify circular arc preview output.

  SO-4 (GUI enablement stage):
    Dedicated implementation stage changes capability flags, adds new GUI
    arc writeback gate.  MUST NOT proceed before SO-1 through SO-3.

Closing statement:
  "CHIOS straight-line production is working.  Circular arc is mathematically
   sound and backend-tested.  The sign-off path to arc GUI writeback is clear
   and documented.  We are ready to proceed as soon as Panos confirms the
   theory assumptions and an external numerical comparison is completed."

---
End of CHIOS Stage 15D Demo Script.
