# CHIOS Panos Review Checklist — Stage 15B
Stage: 15B
Date: 2026-06-03
For review by: Panos

This checklist asks Panos to confirm or reject each assumption encoded in the
Stage 15B implementation.  For each item, Panos should mark CONFIRMED,
REJECTED, or NEEDS DISCUSSION and add a note where necessary.

The full mathematical context for each item is in:
  STAGE15B_PANOS_THEORY_RECONCILIATION.md

---

## Section A: Straight-Line Dynamic Point Convention

A1. Dynamic point ID syntax
    Implementation: VPW300 point names follow the pattern
      ALIGNMENT(moduleNum,side,num)  or  ALIGNMENTmoduleNumSide(num)
    e.g. VPW300(12,N,3.7) or VPW30012N(3.7)
    where alignmentName identifies the alignment, moduleNumber groups
    points into thermal/load units, side is N or S, and num is the
    chainage/number reading.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

A2. N/S side sign convention
    Implementation: 'N' (north side) maps to caseSign = +1
                    'S' (south side) maps to caseSign = −1
    This sign is used throughout the movement-factor computation:
      movementFactor = caseSign * (num − fixedPierNum) / expansionGap
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

A3. Straight-line one-primary-unknown structure
    Implementation: each dynamic point has ONE free unknown = Easting E_k.
    Northing N_k is derived as N_k = m_al * E_k + bHat.
    The alignment slope m_al is a fixed configuration parameter, not adjusted.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

A4. Shared bHat parameter
    Implementation: all dynamic points in the same group (same alignmentName
    and moduleNumber) share one BestFitLineIntercept parameter bHat.
    The chainage observation partial ∂chainage/∂bHat = 0 exactly.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section B: Circular Arc — Chainage as the Arc Unknown

B1. Chainage as the per-epoch arc unknown
    Implementation: the primary free unknown for each arc dynamic point is
    arc chainage s_k (arc-length in metres from the start monument),
    NOT arc angle θ_k.
    Choice rationale: chainage is directly field-measurable, and the
    partial ∂chainage/∂s = 1 (trivial) vs ∂chainage/∂θ = R.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

B2. Approximate chainage starting values from survey
    Implementation: starting values for s_k are supplied by the caller
    as ArcDynamicPointSpec.initialChainage (approximate field measurements).
    The preview adjusts from these starting values to converged coordinates.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section C: Radial Offset as the Shared Arc Group Parameter

C1. Radial offset d as the shared arc group unknown
    Implementation: all arc dynamic points in the same group share one
    ChiosArcRadialOffset d, analogous to bHat in the straight-line model.
    d is a signed offset from the nominal arc radius:
      ρ = R − dir · d   (radial distance from arc centre)
      E = Ec + ρ · cos(θ)
      N = Nc + ρ · sin(θ)
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

C2. Physical meaning of radial offset
    Implementation: d represents a systematic radial bias of the entire group
    (one shared value for all epochs in the same physical module/side group),
    not an epoch-specific individual radial correction.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

C3. Sign convention for radial offset
    For dir = CCW (+1): positive d moves the point INWARD (towards arc centre)
    For dir = CW  (−1): positive d moves the point OUTWARD (away from centre)
    This follows from ρ = R − dir · d.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section D: Direction and Distance Jacobian Assumptions

D1. Clockwise-from-north azimuth convention
    Implementation: direction observations use the clockwise-from-north
    azimuth convention θ = atan2(ΔE, ΔN), consistent with JAG3D throughout.
    Partial derivatives:
      ∂θ/∂E_A = −ΔN/D²,   ∂θ/∂N_A = ΔE/D²   (at start/instrument point A)
      ∂θ/∂E_B =  ΔN/D²,   ∂θ/∂N_B = −ΔE/D²  (at end/target point B)
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

D2. Horizontal distance Jacobian
    Implementation: distance observations use Euclidean horizontal distance:
      dist = hypot(ΔE, ΔN)
    Partial derivatives:
      ∂dist/∂E_A = −ΔE/dist,  ∂dist/∂N_A = −ΔN/dist
      ∂dist/∂E_B =  ΔE/dist,  ∂dist/∂N_B =  ΔN/dist
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

D3. Direction-to-d partial is zero (same-group observation)
    Implementation: for a direction observation between two arc points
    sharing the same radial offset d, ∂θ/∂d = 0 exactly.
    This is a proven geometric result: direction is scale-invariant.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

D4. Only Direction and HorizontalDistance observation types supported
    Implementation: the guarded backend production service rejects any
    arc-involving observation that is not a Direction or HorizontalDistance.
    [ ] CONFIRMED — these are the only observation types expected for arc points
    [ ] REJECTED  — additional observation types are needed: ________________
    [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section E: Circular Arc Generalisation

E1. Arc model as generalisation of the straight-line model
    Implementation: both models have the same structure:
      one primary per-epoch unknown (E_k or s_k)
      one shared group unknown (bHat or d)
      derived E/N coordinates
    This parallel structure was chosen to keep future extension tractable.
    Is this structural parallel consistent with Panos' intended generalisation?
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

E2. Next planned geometry stage
    What is the next geometry type after circular arc?
    [ ] Clothoid (transition curve)
    [ ] Other: ______________________________________________________
    Does the current one-primary + one-shared structure extend naturally?
    [ ] Yes  [ ] No — a different decomposition is needed: _____________
    Note: ___________________________________________________________

---

## Section F: GUI Arc Writeback Enablement Sign-Off

F1. Prerequisite: theory sign-off
    Panos confirms that Sections A–E above are all CONFIRMED before any
    circular arc GUI writeback stage is started.
    [ ] I confirm that theory sign-off is a prerequisite for GUI arc writeback

F2. Prerequisite: numerical validation
    Panos confirms that a test dataset with known arc coordinates must be
    used to verify the circular arc preview before GUI writeback is enabled.
    [ ] CONFIRMED — numerical validation must precede GUI arc writeback enablement

F3. GUI arc writeback should NOT proceed before numerical validation
    Implementation currently enforces:
      ChiosAlignmentCapability.supportsWriteback(arc)      = false
      ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false
    Panos confirms that enabling GUI arc writeback before numerical validation
    is not authorised.
    [ ] CONFIRMED — GUI arc writeback must not proceed before numerical validation
    [ ] REJECTED  — GUI arc writeback may proceed now: ___________________
    Note: ___________________________________________________________

---

## Panos Sign-Off

Panos signature / initials: ___________________________
Date of review: ___________________________
Any overall comments: ___________________________

---
End of CHIOS Stage 15B Panos Review Checklist.
