# CHIOS Numerical Validation Report — Stage 15C
Stage: 15C
Date: 2026-06-03
Status: NUMERICAL VALIDATION EVIDENCE — no new mathematics, no GUI enablement

This document records the numerical validation basis for the CHIOS
straight-line VPW300 workflow and the circular arc workflow at the
Stage 15C freeze point.  It is a static evidence record; no new
mathematics is introduced and no GUI writeback is enabled.

---

## 1. VPW300 Straight-Line Validation Basis

VPW300 straight-line validation is implemented in three gate-level test
classes that form the numerical evidence chain for the straight-line
production workflow:

  ChiosVPW300FixtureReader      — loads vpw300_fixture.csv from the classpath
                                  and assembles a raw NetworkAdjustment
  ChiosVPW300AdjustmentSolveTest — drives a real JAG3D least-squares solve
                                  from perturbed initial values back to truth
  ChiosReadWriteAdapterWorkflowTest — end-to-end preview + writeback cycle
                                  through ChiosReadWriteAdapterWorkflowService

All three classes form part of the gate chain and are exercised by
run_chios_stage15c_all_gates.sh.

---

## 2. VPW300 Coordinate Convention

CONVENTION: JAG3D X = Northing
CONVENTION: JAG3D Y = Easting

JAG3D planimetric points carry two coordinate slots named X and Y.
Throughout all CHIOS stages the mapping is fixed and invariant:

  JAG3D X slot  ↔  Northing (N)
  JAG3D Y slot  ↔  Easting  (E)

In every Point2D constructor call:  new Point2D(name, northing, easting)
In every writeback call:  setX0(northing) and setY0(easting)

This convention is NOT standard across all JAG3D code.  It is a deliberate,
tested CHIOS-specific invariant enforced in every writeback service and
tested by dedicated gate sections in Stage 9B, Stage 10D, Stage 14E,
Stage 14G, and Stage 14H.

---

## 3. VPW300 Alignment Slope and bHat Checks

The VPW300 alignment slope m_al and intercept bHat are derived from the
two anchor point coordinates stored in ChiosStraightProjectFactory:

  VPW300_EA = 266248.079   VPW300_NA = 295773.496
  VPW300_EB = 265940.364   VPW300_NB = 296245.112

  m_al  = (NA − NB) / (EA − EB)  (fixed, not an adjusted unknown)
  bHat  = NA − m_al × EA         (nominal; adjusted as BestFitLineIntercept)

The bHat partial derivative in the chainage observation model is exactly
zero (∂chainage/∂bHat = 0) because bHat appears identically in the
reference and target Northing terms and cancels exactly.

The ChiosVPW300AdjustmentSolveTest gate perturbs both dynamic Eastings and
bHat by known amounts (PERTURB_E589 = +0.450 m, PERTURB_E612 = −0.380 m,
PERTURB_BHAT = +0.700 m) and verifies that the real NetworkAdjustment
solve recovers all three to within SOLVE_TOL = 1.0e-4 m.

---

## 4. VPW300 Easting/Northing Swap Detection

Easting/Northing swap detection is a tested gate requirement.

The model equation N = m_al × E + bHat is directional: only when the
JAG3D Y slot (Easting) is the free coordinate and the JAG3D X slot
(Northing) is derived does the solve produce residuals near zero.

If the swap is introduced (JAG3D X treated as Easting, Y as Northing),
the slope m_al applied to Northing values of order 296 000 produces
a grossly wrong Northing prediction.  The resulting Jacobian and
observation residuals diverge detectably.  Swap detection is enforced
in the Stage 9B gate: a swapped assignment is proven to cause
ChiosReadOnlyNetworkAdapter to produce an incorrect geometry, verified
by the test.

---

## 5. VPW300 Preview and Writeback Tolerances

The following tolerances are used by the VPW300 validation gates:

  DIRECTION_STD  = 1.0e-6 rad   (observation standard deviation)
  DISTANCE_STD   = 1.0e-3 m     (observation standard deviation)
  SOLVE_TOL      = 1.0e-4 m     (convergence: max allowed residual error)
  ANGLE_TOL      = 1.0e-10 rad  (stable-to-stable direction invariance)
  DISTANCE_TOL   = 1.0e-5 m     (stable-to-stable distance invariance)
  ATOL           = 1.0e-12      (absolute tolerance for Jacobian entries)
  RTOL           = 1.0e-10      (relative tolerance for Jacobian entries)

Preview convergence is verified by checking that the max |dx| at the
final iteration is below the JAG3D network convergence threshold.

Writeback precision is verified by checking that each dynamic point's
adjusted Easting and derived Northing agree with truth within SOLVE_TOL.

---

## 6. Circular Arc Validation Basis

Circular arc validation is implemented in four gate-level test classes:

  ChiosCircularArcDynamicParameterisationTest — mathematical foundation:
    derived E/N, partial derivatives ∂E/∂s, ∂N/∂s, ∂E/∂d, ∂N/∂d for
    CCW and CW arcs; invalid geometry rejection.

  ChiosCircularArcObservationJacobianTest — chain-rule Jacobian for
    Direction and HorizontalDistance observations between stable and
    arc-dynamic points; same-group and different-group structural checks.

  ChiosCircularArcBackendProductionWriteBackGuardTest — end-to-end guard:
    production writeback rejects without explicit guard, succeeds with
    guard, and all safety gates work correctly.

  ChiosStage15CNumericalValidationPackTest — this stage: verifies that
    all evidence files and helper scripts exist, and that all capability
    flags remain in their documented state.

All four classes are exercised by run_chios_stage15c_all_gates.sh.

---

## 7. Circular Arc Chainage s_k and Radial Offset d

Arc chainage s_k is the per-epoch primary unknown for each arc dynamic
point.  It represents the arc-length (metres) from the start monument
along the nominal arc.

Arc radial offset d is the shared group unknown for all arc dynamic points
in the same group.  It represents a systematic signed radial displacement
from the nominal arc (positive = outward when dir = CCW, handled
consistently by ρ = R − dir · d).

The two-unknown structure mirrors the straight-line model:

  Straight-line:  per-epoch E_k (Easting), shared bHat (intercept)
  Circular arc:   per-epoch s_k (chainage), shared d  (radial offset)

Derived coordinates at arc chainage s_k and radial offset d:
  θ = α₀ + dir · s_k / R
  ρ = R − dir · d
  E = Ec + ρ · cos(θ)
  N = Nc + ρ · sin(θ)

---

## 8. Circular Arc Derivative Finite-Difference Checks

Derivative finite-difference checks are performed in
ChiosCircularArcDynamicParameterisationTest (analytical vs central FD)
and ChiosCircularArcObservationJacobianTest (chain-rule vs central FD).

Analytical partial derivatives (from ChiosCircularArcDynamicModel):
  ∂E/∂s = −dir · ρ · sin(θ) / R
  ∂N/∂s = +dir · ρ · cos(θ) / R
  ∂E/∂d = −dir · cos(θ)
  ∂N/∂d = −dir · sin(θ)

Finite-difference step:  H = 1.0e-6 m (central difference)
Finite-difference tolerance:  RTOL = 1.0e-5 (relative), ATOL = 1.0e-9

The FD checks are performed at interior chainage values (L/4, L/2, 3L/4)
for both CCW and CW arcs, with zero and non-zero radial offsets.

Key geometric result verified numerically:
  For two arc dynamic points sharing the same ChiosArcRadialOffset
  instance, ∂direction/∂d = 0 exactly (direction is scale-invariant;
  perturbing d rescales both position vectors from the arc centre
  identically, leaving the mutual direction unchanged).
  FD noise at this zero partial is ~2e-9 (cancellation in E2−E1 with
  coordinates of order 1000 m).

---

## 9. Circular Arc Backend Production Writeback Guard Checks

CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD

ChiosCircularArcBackendProductionWorkflowService.execute() requires
ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED.

Guard checks verified in ChiosCircularArcBackendProductionWriteBackGuardTest:
  (a) null guard rejected before any network inspection
  (b) wrong alignment id rejects with no mutation
  (c) missing dynamic point rejects with no mutation
  (d) stale (non-converged) preview rejects with no mutation
  (e) failed (null) preview rejects with no mutation
  (f) unsupported observation type layout rejects with no mutation
  (g) correct guard + converged preview writes correct JAG3D X = Northing,
      Y = Easting coordinates within SOLVE_TOL = 1.0e-4 m
  (h) stable/reference points remain unchanged
  (i) ordinary observations remain unchanged

Snapshot + rollback is verified by confirming that each rejection case
leaves the raw network in its exact pre-call state.

---

## 10. Known Numerical Limitations

  - Circular arc live adjustment is disabled (supportsLiveAdjustment(arc) = false).
    The arc adjustment solver wiring for production GUI use is incomplete.
    This limitation is intentional and enforced by ChiosAlignmentCapability.

  - Circular arc GUI writeback is disabled pending theory sign-off by Panos
    (see STAGE15B_PANOS_REVIEW_CHECKLIST.md) and a dedicated GUI enablement
    stage with new gates.

  - The arc numerical validation uses a synthetic test geometry (R = 100 m,
    sweep = π/2, centre = (1000, 2000)).  Real VPW300 arc data has not yet
    been provided.  This validation is therefore structural and mathematical
    only; it does NOT constitute field-data confirmation.

  - Only Direction and HorizontalDistance observation types are validated
    for arc-involving observations.  Zenith angles and slope distances are
    not supported and are actively rejected by the production guard.

  - The bHat value for the VPW300 alignment is derived from the two anchor
    point coordinates encoded in ChiosStraightProjectFactory.  It is an
    approximate starting value; the adjusted bHat is recovered by the solver.
    The nominal bHat has not been independently confirmed against the physical
    VPW300 survey monument coordinates.

---

## 11. Tolerances Used by Tests

Summary of all tolerances referenced by CHIOS gates:

  SOLVE_TOL       = 1.0e-4 m     (VPW300 and arc backend writeback convergence)
  DIRECTION_STD   = 1.0e-6 rad   (synthetic observation standard deviation)
  DISTANCE_STD    = 1.0e-3 m     (synthetic observation standard deviation)
  ANGLE_TOL       = 1.0e-10 rad  (stable direction invariance)
  DISTANCE_TOL    = 1.0e-5 m     (stable distance invariance)
  ATOL            = 1.0e-9       (FD derivative absolute tolerance)
  RTOL            = 1.0e-5       (FD derivative relative tolerance)
  FD_STEP (H)     = 1.0e-6 m    (central finite-difference step)
  JACOBIAN_ATOL   = 1.0e-12     (Jacobian entry zero check)
  JACOBIAN_RTOL   = 1.0e-10     (Jacobian entry relative check)

These tolerances apply to the synthetic test geometry only.  Field-data
tolerances will be established separately when real VPW300 arc survey data
is available.

---

## 12. What Still Requires Panos or External Confirmation

The following items are NOT confirmed by the Stage 15C gate and require
a separate sign-off before any further production capability is exposed:

  EXT-1. Field-data numerical validation:
    A test dataset with known arc coordinates from a real VPW300 arc survey
    must be compared against the circular arc preview result.  This has NOT
    been done.  The stage 15C gates prove mathematical correctness only.

  EXT-2. Panos theory sign-off (STAGE15B_PANOS_REVIEW_CHECKLIST.md):
    Assumptions A1–A7 in the Stage 15B report must be confirmed or corrected
    by Panos before GUI arc writeback is enabled.  None have been confirmed
    at the time of Stage 15C.

  EXT-3. External Excel/independent solver comparison:
    The circular arc preview result has not been compared against an
    independent Excel spreadsheet or equivalent solver.  This comparison
    is a separate sign-off item and must be completed before production
    arc writeback is enabled.

  EXT-4. VPW300 anchor point coordinate confirmation:
    The VPW300_EA, VPW300_NA, VPW300_EB, VPW300_NB values encoded in
    ChiosStraightProjectFactory have not been confirmed against the
    physical survey monument coordinates.  Panos must confirm that
    the fixture values match the actual VPW300 alignment geometry.

CIRCULAR ARC GUI WRITEBACK: DISABLED

No action in Stage 15C changes this state.  Enabling arc GUI writeback
requires: Panos sign-off on EXT-2, field-data comparison (EXT-1 or EXT-3),
a new dedicated stage, a new gate, and an explicit capability flag change.

---

## 13. Summary of Stage 15C Capability Flags

  ChiosAlignmentCapability.supportsWriteback(straight)      = true
  ChiosAlignmentCapability.supportsWriteback(arc)           = false
  ChiosAlignmentCapability.supportsLiveAdjustment(straight) = true
  ChiosAlignmentCapability.supportsLiveAdjustment(arc)      = false

  STRAIGHT-LINE PRODUCTION WRITEBACK: SUPPORTED (unchanged)
  CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD (unchanged)
  CIRCULAR ARC GUI WRITEBACK: DISABLED (unchanged)
  CLOTHOID: NOT IMPLEMENTED
  EQUATION ALIGNMENT: NOT IMPLEMENTED

---
End of CHIOS Stage 15C Numerical Validation Report.
