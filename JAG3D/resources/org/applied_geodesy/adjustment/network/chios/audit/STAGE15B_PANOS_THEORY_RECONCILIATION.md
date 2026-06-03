# CHIOS Panos Theory Reconciliation Report — Stage 15B
Stage: 15B
Date: 2026-06-03
Status: THEORY RECONCILIATION — no new mathematics, no GUI enablement

This document maps the CHIOS implementation back to the mathematical theory
and method assumptions that Panos supplied before and during development.
Its purpose is to give Panos a precise reference point from which to verify
that the implementation faithfully reflects his intended model before any
further production capability is exposed.

---

## 1. CHIOS Purpose and Current Implementation Boundary

CHIOS (CHainage-Integrated Observation System) adjusts the coordinates of
dynamic (moveable) pier/bearing points along a structural alignment using
geodetic observations (directions and horizontal distances) from stable
reference points and from other dynamic points.

The current implementation boundary at Stage 15A/15B:

  Straight-line alignment:      full production writeback through GUI
  Circular arc alignment:       preview and sandbox writeback only;
                                backend production writeback guarded;
                                GUI writeback disabled
  Clothoid:                     NOT IMPLEMENTED
  Equation alignment:           NOT IMPLEMENTED

---

## 2. JAG3D Coordinate Convention: X = Northing, Y = Easting

CONVENTION: JAG3D X = Northing
CONVENTION: JAG3D Y = Easting

JAG3D planimetric points carry two coordinate slots named X and Y.
Throughout all CHIOS stages the mapping is fixed and invariant:

  JAG3D X slot  ↔  Northing (N)
  JAG3D Y slot  ↔  Easting  (E)

In every Point2D constructor call:  new Point2D(name, northing, easting)
In every writeback call:  setX0(northing) and setY0(easting)
                          (setX0/setY0 also update X/Y — see Point base class)

This convention is enforced in every writeback service (straight-line and
circular arc) and is tested explicitly in Stage 9B, Stage 10D, Stage 14E,
Stage 14G, and Stage 14H gate sections.

This convention is NOT standard across all JAG3D code.  It is a deliberate,
tested CHIOS-specific invariant that must be preserved without exception.

---

## 3. Straight-Line Alignment Model

Model equation (from Panos):
  N = m_al * E + bHat

where:
  E      = Easting (the primary free coordinate — JAG3D Y slot)
  N      = Northing (derived — JAG3D X slot)
  m_al   = alignment slope (fixed parameter, not adjusted)
  bHat   = best-fit-line intercept (shared group unknown, adjusted)

The alignment slope m_al is a fixed geometric parameter read from the
configuration (VPW300: ChiosStraightProjectFactory.VPW300_M_AL).
It is not an adjusted unknown.

Implementation class: ChiosStraightProjectSpec.AlignmentParameters
  - getAlignmentName(): the alignment identifier (e.g. "VPW300")
  - getMalSlope():      m_al (fixed slope)
  - getIntercept():     nominal intercept value (approximate; bHat is adjusted)
  - getDerivedNorthing(easting): N = m_al * E + bHat at the current bHat

---

## 4. Dynamic Point Syntax and Grouping

Dynamic point names follow the VPW300 ID/group convention encoded in
ChiosDynamicPointId.  Two syntaxes are supported:

  Explicit:  ALIGNMENT(moduleNum,side,num)
             e.g. VPW300(12,N,3.7)
  Compact:   ALIGNMENTmoduleNumSide(num)
             e.g. VPW30012N(3.7)

Fields extracted by ChiosDynamicPointId.parse():
  alignmentName  — which alignment this point belongs to
  moduleNumber   — integer module index within the alignment
  side           — 'N' (north/positive side) or 'S' (south/negative side)
  num            — the observed chainage/number reading at this epoch

The side character maps to a sign (getCaseSign()):
  'N' → +1  (north side)
  'S' → −1  (south side)

Points sharing the same (alignmentName, moduleNumber) form one group and
share one bHat (BestFitLineIntercept) parameter.

---

## 5. One-Column Dynamic Unknown Structure (Straight-Line)

Each straight-line dynamic point contributes exactly ONE primary free unknown:
  Easting E_k    (JAG3D Y slot)

Northing N_k is DERIVED, not a free unknown:
  N_k = m_al * E_k + bHat

This is a one-column-per-epoch structure.  The shared bHat is a separate
AdditionalUnknownParameter shared across all dynamic points in the same group.

In the JAG3D adjustment, each dynamic point is represented as a
DynamicPoint2D with m_al set so that:
  Y = E_k (the primary free unknown)
  X is derived from Y via getDerivedNorthing()

The movement factor (ChiosStraightProjectSpec.DynamicPointSpec.getMovementFactor())
encodes the expected displacement per unit temperature or load:
  factor = caseSign * (num − fixedPierNum) / expansionGap

---

## 6. Shared Straight-Line bHat Parameter

bHat (BestFitLineIntercept) is a shared AdditionalUnknownParameter.
All dynamic points in the same group share exactly one bHat instance.

The chainage observation model (ChiosChainageObservationModel) evaluates:
  predictedMovement = sideSign * signedDistance(ΔE, ΔN)

The bHat partial derivative in the chainage model is exactly zero:
  ∂chainage/∂bHat = 0

This is because bHat appears identically in the reference and target
Northing terms and cancels in the same-group difference.

In the implementation bHat is injected via BestFitLineIntercept, which is
an AdditionalUnknownParameter wired into the JAG3D least-squares solver.

---

## 7. Chainage Observation Model

Class: ChiosChainageObservationModel

The straight-line chainage observation relates a reference dynamic point
(at easting E_ref) and a target dynamic point (at easting E_k) through
the alignment and a dynamic constant:

  predictedChainageValue = sideSign * arcLength(E_ref, E_k) / dynamicConstantPerMillimeter

where arcLength(E_ref, E_k) = hypot(1, m_al) * |E_k − E_ref|
and dynamicConstantPerMillimeter converts millimetres of physical movement
to the num (chainage/number) reading.

Partial derivatives:
  ∂chainageValue/∂E_ref = −sideSign * hypot(1, m_al) / dynamicConstant
  ∂chainageValue/∂E_k   = +sideSign * hypot(1, m_al) / dynamicConstant
  ∂chainageValue/∂bHat  = 0  (exact cancellation)

A ChiosAlignment-interface overload (Stage 12) replaces the explicit
slope/intercept parameters with getDerivedNorthing() and getChainage()
calls, making the model alignment-type-independent.

---

## 8. Read-Only Adapter and Mutation Boundary

Class: ChiosReadOnlyNetworkAdapter

The read-only adapter inspects a raw JAG3D NetworkAdjustment to extract:
  - stable (reference) points
  - dynamic points (identified by ChiosDynamicPointId.isValid(name))
  - observations involving those points
  - alignment parameters

It does NOT mutate the raw network on any code path, including failure paths.

The read-only adapter feeds ChiosStraightProjectSpec, which is an immutable
value object.  No raw JAG3D network state is held after inspection.

Similarly, ChiosCircularArcReadOnlyPreviewAdapter inspects a raw network for
arc-involving observations but never mutates the raw network.

---

## 9. Read-Write Workflow and No-Partial-Mutation Rule

Class: ChiosReadWriteAdapterWorkflowService

The production workflow for straight-line alignments is:
  1. preview(rawNetwork, alignments)
     a. Rejects unsupported alignment types at entry (ChiosAlignmentCapability.requireAdjustmentSupport)
     b. Inspects network via ChiosReadOnlyNetworkAdapter (no mutation)
     c. Builds isolated ChiosStraightProjectFactory.Project
     d. Runs estimateModel() on the isolated project
     e. Collects ChiosAdjustmentResult; rejects if not converged
     f. Serialises sidecar (ChiosResultPersistenceService)
     g. Returns Result (rawNetwork never mutated at this stage)

  2. writeBack(result)
     a. Validates result and convergence
     b. Snapshots all dynamic point coordinates
     c. Writes adjustedEasting → setY0, derivedNorthing → setX0
        for each dynamic point
     d. On any unexpected RuntimeException: full rollback to snapshot

The no-partial-mutation rule: if writeback throws mid-loop, the snapshot
is restored so the raw network is left in its exact pre-call state.

---

## 10. GUI Safety Boundary

The GUI writeback safety boundary is enforced at three independent layers:

  (a) Type gate:  ChiosAlignmentCapability.supportsLiveAdjustment(alignment)
      Returns false for any non-straight-line alignment.
      Applied at ChiosReadWriteAdapterWorkflowService.preview() before any
      raw-network inspection or mutation.

  (b) GUI service:  ChiosGuiWorkflowService.runPreview()
      Delegates exclusively to ChiosReadWriteAdapterWorkflowService.preview().
      Arc alignments are rejected at layer (a) before any network access.

  (c) Architectural separation:  ChiosCircularArcBackendProductionWorkflowService
      is a backend-only service class.  No production GUI source references it.
      ChiosGuiWorkflowService does not import or call it on any code path.

Current capability flags:
  ChiosAlignmentCapability.supportsWriteback(straight)      = true
  ChiosAlignmentCapability.supportsWriteback(arc)           = false
  ChiosAlignmentCapability.supportsLiveAdjustment(straight) = true
  ChiosAlignmentCapability.supportsLiveAdjustment(arc)      = false

CIRCULAR ARC GUI WRITEBACK: DISABLED

---

## 11. Circular Arc Alignment Model

Class: ChiosCircularArcAlignment

Geometry parameterisation (from Panos' arc model):
  Centre: (Ec, Nc) in (Easting, Northing)
  Radius: R (metres, positive)
  Start angle: α₀ (radians, measured from east axis, counter-clockwise positive)
  Sweep: Δα (radians, 0 < Δα < 2π)
  Direction: CCW (counter-clockwise, dir = +1) or CW (clockwise, dir = −1)
  Arc length: L = R · Δα

A point at arc chainage s (arc-length from start monument) and signed
radial offset d from the nominal arc lies at:
  θ   = α₀ + dir · s / R       (angle at chainage s, in the arc plane)
  ρ   = R − dir · d             (radial distance from arc centre)
  E   = Ec + ρ · cos(θ)
  N   = Nc + ρ · sin(θ)

Implemented as ChiosCircularArcAlignment.pointAt(chainage, signedOffset).

Projection of an arbitrary point (N, E) onto the arc (ChiosCircularArcAlignment.project):
  projectedAngle = atan2(N − Nc, E − Ec)
  chainage       = R · directedAngle
  signedOffset   = −dir · (distance − R)

where directedAngle is the angular progress from α₀ along the arc.

---

## 12. Circular Arc Dynamic Unknown Structure: Chainage s_k Plus Shared Radial Offset d

CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD

The circular arc dynamic parameterisation mirrors the straight-line structure
with one primary per-epoch unknown and one shared group unknown:

  Straight-line (reference):
    per-epoch: Easting E_k         (free coordinate, JAG3D Y slot)
    shared:    line intercept bHat (BestFitLineIntercept)
    derived:   N_k = m_al · E_k + bHat

  Circular arc (implemented in Stage 14A):
    per-epoch: arc chainage s_k    (ChiosCircularArcDynamicModel.chainage)
    shared:    radial offset d     (ChiosArcRadialOffset)
    derived:   E_k = Ec + ρ · cos(θ_k)
               N_k = Nc + ρ · sin(θ_k)
    where θ_k = α₀ + dir · s_k / R,   ρ = R − dir · d

Choice of chainage as the per-epoch unknown (not angle):
  1. ChiosCircularArcAlignment.pointAt(chainage, offset) takes chainage
     directly — derived-coordinate computation is one method call.
  2. The partial ∂chainage/∂s_k = 1 (trivial) vs ∂chainage/∂θ = R.
  3. Chainage is physically measurable as arc-length from the start monument,
     so approximate starting values come from the field survey.

Implementation classes:
  ChiosCircularArcDynamicModel  — holds (arc, s_k, radialOffset) for one epoch
  ChiosArcRadialOffset          — shared group unknown holder (analogous to BestFitLineIntercept)

In the live assembly (Stage 14C):
  ArcDynamicPoint2D extends DynamicPoint2D with m_al=0
  Y slot carries chainage s_k (the primary free unknown)
  BestFitLineIntercept(m_al=0) carries radial offset d (shared group unknown)
  updateDerivedNorthing() syncs model.chainage from Y and model.radialOffset
  from BestFitLineIntercept.getValue() after each correction step

---

## 13. Circular Arc Observation Jacobians

Class: ChiosArcObservationJacobian

Chain rule for observation f at arc dynamic point p:
  ∂f/∂s_k = (∂f/∂E_p) · (∂E_p/∂s_k) + (∂f/∂N_p) · (∂N_p/∂s_k)
  ∂f/∂d   = (∂f/∂E_p) · (∂E_p/∂d)   + (∂f/∂N_p) · (∂N_p/∂d)

Coordinate partials (from ChiosCircularArcDynamicModel):
  ∂E/∂s = −dir · ρ · sin(θ) / R
  ∂N/∂s = +dir · ρ · cos(θ) / R
  ∂E/∂d = −dir · cos(θ)
  ∂N/∂d = −dir · sin(θ)

At d = 0 (on the nominal arc, ρ = R):
  ∂E/∂s = −dir · sin(θ)   (unit tangent, Easting component)
  ∂N/∂s = +dir · cos(θ)   (unit tangent, Northing component)
  ∂E/∂d = −dir · cos(θ)   (inward unit normal, Easting component)
  ∂N/∂d = −dir · sin(θ)   (inward unit normal, Northing component)

Observation-level partials (clockwise-from-north azimuth θ; A = start, B = end;
ΔE = E_B − E_A, ΔN = N_B − N_A, D² = ΔE² + ΔN²):

  Direction:
    ∂θ/∂E_A = −ΔN/D²,   ∂θ/∂N_A = ΔE/D²
    ∂θ/∂E_B =  ΔN/D²,   ∂θ/∂N_B = −ΔE/D²

  HorizontalDistance (dist = hypot(ΔE, ΔN)):
    ∂dist/∂E_A = −ΔE/dist,  ∂dist/∂N_A = −ΔN/dist
    ∂dist/∂E_B =  ΔE/dist,  ∂dist/∂N_B =  ΔN/dist

Key geometric result (dynamic-to-dynamic, same arc group):
  For two arc points sharing the same ChiosArcRadialOffset d, the
  direction partial ∂θ/∂d = 0 exactly.  Direction is scale-invariant:
  perturbing d rescales both position vectors from the arc centre
  identically, leaving the mutual direction unchanged.
  Distance is NOT scale-invariant: ∂dist/∂d ≠ 0 in general.

For dynamic-to-dynamic observations, requireSameGroup() enforces that both
models share the same ChiosArcRadialOffset instance (reference equality),
preventing silent substitution of unrelated arc groups.

---

## 14. Circular Arc Backend Production Writeback Guard

Class: ChiosCircularArcBackendProductionWorkflowService

This service provides an explicitly guarded backend-only writeback path.
It is NOT called from ChiosGuiWorkflowService or from
ChiosReadWriteAdapterWorkflowService.  No GUI path leads to it.

Guard type: ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED

This type is entirely distinct from ChiosCircularArcWriteBackService.TargetMode
(the sandbox enum).  The Java type system prevents accidental substitution
at compile time: a caller cannot pass TargetMode.SANDBOX where
ProductionWriteBackGuard is required.

Safety gates checked before any mutation (execute()):
  (a) productionGuard == PRODUCTION_BACKEND_CONFIRMED
  (b) rawNetwork, arc, expectedAlignmentId, dynamicPointSpecs non-null/non-empty
  (c) expectedAlignmentId equals arc.getAlignmentName()
  (d) every dynamic spec point name present in rawNetwork
  (e) arc-involving observations are Direction or HorizontalDistance only
  (f) preview must converge
  (g) every dynamic point id in preview result exists in rawNetwork

Atomicity: snapshot + rollback protects against partial mutation on
unexpected RuntimeException at any stage of the writeback loop.

---

## 15. Disabled Items: GUI Arc Writeback, Clothoid, Equation Alignment

CIRCULAR ARC GUI WRITEBACK: DISABLED
  ChiosAlignmentCapability.supportsWriteback(arc)       = false
  ChiosAlignmentCapability.supportsLiveAdjustment(arc)  = false
  ChiosGuiWorkflowService delegates only to
  ChiosReadWriteAdapterWorkflowService, which rejects arc alignments at entry.
  No production GUI source calls ChiosCircularArcBackendProductionWorkflowService.
  Enabling arc GUI writeback requires a new dedicated stage, new gate, and an
  explicit capability flag change with its own test.

CLOTHOID: NOT IMPLEMENTED
  No clothoid geometry, configuration, alignment class, preview service,
  sandbox service, or backend production service exists in the codebase.
  ChiosAlignmentCapability contains no clothoid type check.
  No clothoid stage has been defined or scheduled.

EQUATION ALIGNMENT: NOT IMPLEMENTED
  No equation-alignment geometry, configuration, or workflow service exists.
  This is not a planned near-term stage.

---

## 16. Assumptions Still Requiring Panos Confirmation

The following assumptions were made in the implementation based on the
best available reading of Panos' theory documents and verbal discussions.
Each must be explicitly confirmed or corrected by Panos before further
production capability is exposed.

  A1. Dynamic point ID syntax: the VPW300 ID format
      ALIGNMENT(moduleNum,side,num) / ALIGNMENTmoduleNumSide(num)
      is taken as the authoritative grouping rule.
      Panos must confirm the field-survey naming convention matches this parser.

  A2. N/S side handling: 'N' maps to caseSign = +1 (north/positive side)
      and 'S' maps to caseSign = −1 (south/negative side) throughout the
      movement-factor computation.
      Panos must confirm this matches the physical sign convention at VPW300.

  A3. Arc chainage as the per-epoch unknown: the implementation chooses
      arc-length from the start monument (chainage s_k) rather than arc angle
      as the primary free unknown.
      Panos must confirm chainage is the correct field-measurable quantity and
      that approximate starting values obtainable from survey are adequate.

  A4. Radial offset d as the shared arc group parameter: d is defined as a
      signed offset from the nominal arc radius (positive = outward from centre
      when dir = CCW; handled consistently by ρ = R − dir · d).
      Panos must confirm the physical meaning of d matches his intended model
      (i.e. whether d represents a systematic radial bias of the entire group
      rather than an epoch-specific offset).

  A5. Direction Jacobian: ∂θ/∂E = ΔN/D², ∂θ/∂N = −ΔE/D² (clockwise-from-north
      azimuth convention, A = start of the direction observation).
      Panos must confirm this matches the sign convention in his adjustment
      theory, particularly the clockwise-from-north azimuth convention used
      throughout JAG3D.

  A6. Distance Jacobian: ∂dist/∂E = ΔE/dist, ∂dist/∂N = ΔN/dist for the
      end point; signs flipped for the start point.
      Panos must confirm standard Euclidean horizontal distance is the correct
      observable for arc-adjacent distance observations.

  A7. Circular arc as a generalisation of the straight line: the implementation
      treats the straight-line and circular arc dynamic models as structurally
      parallel (one primary unknown + one shared group unknown per epoch).
      Panos must confirm whether this structural parallel aligns with the next
      planned generalisation (e.g. clothoid) or whether a different decomposition
      is needed for future stages.

---

## 17. Open Questions for Panos

  Q1. Is the VPW300 dynamic point naming convention (module/side/num syntax)
      consistent with the point names used in actual field data files?
      If not, what is the authoritative format?

  Q2. Is the N-side = north = positive convention correct for VPW300?
      Are there alignments where the north/south labelling is reversed?

  Q3. For circular arc dynamic points, is arc chainage (metres from start
      monument) the standard field-measurable quantity, or is arc angle
      or another parameterisation preferred?

  Q4. Is the radial offset d intended to be a per-group systematic offset
      (one shared value for all epochs in the same physical group, as
      implemented) or a per-epoch individual radial correction?

  Q5. The Jacobian for direction observations between two points on the same
      arc yields ∂θ/∂d = 0 (direction is scale-invariant; proved analytically
      and verified numerically).  Does Panos concur with this result?

  Q6. Should the arc preview/writeback use only Direction and HorizontalDistance
      observations (as currently guarded in Stage 14H), or are other observation
      types (e.g. zenith angles, slope distances) expected for future arc data?

  Q7. Is the intended next geometry stage clothoid (transition curve), and if so,
      does the current one-primary-unknown-plus-one-shared-unknown structure
      extend naturally to a clothoid parameterisation, or does it require a
      fundamentally different decomposition?

  Q8. Is the numerical validation of the circular arc preview (converging to
      stable E/N coordinates from perturbed starting values) the correct
      criterion for enabling GUI arc writeback, or does Panos require additional
      field-data comparison before that stage proceeds?

---

## 18. Recommended Sign-Off Procedure

Before any further production capability is exposed (in particular, before
circular arc GUI writeback is enabled), the following sign-off steps are
recommended:

  Step 1 (theory sign-off):
    Panos reviews Section 16 (assumptions) and Section 17 (open questions)
    and provides written confirmation or correction for each item.

  Step 2 (numerical validation):
    A test dataset with known arc coordinates is used to verify that the
    circular arc preview produces results consistent with independent
    computation (e.g. a spreadsheet or independent solver).

  Step 3 (gate extension):
    A new CHIOS gate is written to encode any confirmed corrections.
    The gate must reference the specific assumptions confirmed by Panos.

  Step 4 (GUI enablement stage):
    A dedicated stage (currently planned as Stage 15C or equivalent) changes
    ChiosAlignmentCapability.supportsWriteback(arc) to true, adds a new GUI
    arc writeback gate, and extends ChiosGuiWorkflowService accordingly.
    This step MUST NOT proceed before Steps 1–3 are complete.

---

## 19. Summary of Stage 15A/15B Capability Flags

  ChiosAlignmentCapability.supportsWriteback(straight)      = true
  ChiosAlignmentCapability.supportsWriteback(arc)           = false
  ChiosAlignmentCapability.supportsLiveAdjustment(straight) = true
  ChiosAlignmentCapability.supportsLiveAdjustment(arc)      = false

  STRAIGHT-LINE PRODUCTION WRITEBACK: SUPPORTED
  CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD
  CIRCULAR ARC GUI WRITEBACK: DISABLED
  CLOTHOID: NOT IMPLEMENTED
  EQUATION ALIGNMENT: NOT IMPLEMENTED

---
End of CHIOS Stage 15B Panos Theory Reconciliation Report.
