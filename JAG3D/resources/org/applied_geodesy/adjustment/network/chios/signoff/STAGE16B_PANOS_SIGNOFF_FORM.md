# CHIOS Panos Sign-Off Form — Stage 16B
Stage: 16B
Date: 2026-06-03
For review by: Panos

For each item, mark CONFIRMED, REJECTED, or NEEDS DISCUSSION and add a note
where necessary.  The full mathematical context for each item is in:

  STAGE15B_PANOS_THEORY_RECONCILIATION.md
  STAGE16B_PANOS_SIGNOFF_COVER_NOTE.md

---

## Section A: Coordinate Convention and Point Syntax

A1. JAG3D X = Northing, JAG3D Y = Easting
    Implementation: throughout all CHIOS writeback services and tests, the
    mapping is fixed and invariant:
      JAG3D X = Northing (N)
      JAG3D Y = Easting  (E)
    In every Point2D constructor call: new Point2D(name, northing, easting)
    In every writeback call: setX0(northing) and setY0(easting)
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

A2. VPW300 dynamic point ID syntax
    Implementation: VPW300 point names follow the pattern
      ALIGNMENT(moduleNum,side,num)  or  ALIGNMENTmoduleNumSide(num)
    e.g. VPW300(12,N,3.7) or VPW30012N(3.7)
    where alignmentName identifies the alignment, moduleNumber groups
    points into thermal/load units, side is N or S, and num is the
    chainage/number reading.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

A3. Module number and side handling
    Implementation: module number is an integer index grouping dynamic points
    by physical module.  Side character 'N' or 'S' identifies which side
    of the structure the point is on.  Points sharing the same
    (alignmentName, moduleNumber) form one group and share one group unknown.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

A4. N/S side sign convention
    Implementation: 'N' (north side) maps to caseSign = +1
                    'S' (south side) maps to caseSign = −1
    This sign is used throughout the straight-line movement-factor computation:
      movementFactor = caseSign * (num − fixedPierNum) / expansionGap
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section B: Straight-Line Dynamic Unknown Model

B1. Straight-line one-primary-unknown structure
    Implementation: each straight-line dynamic point has ONE free unknown:
      Easting E_k  (JAG3D Y slot)
    Northing N_k is DERIVED, not a free unknown:
      N_k = m_al * E_k + bHat
    The alignment slope m_al is a fixed configuration parameter, not adjusted.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

B2. Shared straight-line bHat parameter
    Implementation: all dynamic points in the same group (same alignmentName
    and moduleNumber) share one BestFitLineIntercept parameter bHat.
    The chainage observation partial ∂chainage/∂bHat = 0 exactly, because
    bHat appears identically in both reference and target Northing terms and
    cancels in the same-group difference.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

B3. Chainage observation model and Jacobian
    Implementation: the straight-line chainage observation relates reference
    dynamic point (E_ref) and target dynamic point (E_k):
      predictedChainage = sideSign * arcLength(E_ref, E_k) / dynamicConstant
    where arcLength(E_ref, E_k) = hypot(1, m_al) * |E_k − E_ref|
    Partial derivatives:
      ∂chainageValue/∂E_ref = −sideSign * hypot(1, m_al) / dynamicConstant
      ∂chainageValue/∂E_k   = +sideSign * hypot(1, m_al) / dynamicConstant
      ∂chainageValue/∂bHat  = 0  (exact cancellation)
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section C: Circular Arc Dynamic Unknown Model

C1. Circular arc chainage s_k as the primary dynamic unknown
    Implementation: the primary free unknown for each arc dynamic point is
    arc chainage s_k (arc-length in metres from the start monument),
    NOT arc angle θ_k.
    Choice rationale: chainage is directly field-measurable, and the
    partial ∂chainage/∂s = 1 (trivial) vs ∂chainage/∂θ = R.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

C2. Circular arc shared radial offset d
    Implementation: all arc dynamic points in the same group share one
    ChiosArcRadialOffset d, analogous to bHat in the straight-line model.
    d is a signed offset from the nominal arc radius:
      ρ = R − dir · d   (radial distance from arc centre)
      E = Ec + ρ · cos(θ)
      N = Nc + ρ · sin(θ)
    d represents a systematic radial bias of the entire group (one shared
    value for all epochs in the same physical module/side group), not an
    epoch-specific individual radial correction.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

C3. Circular arc sign convention for radial offset d
    For dir = CCW (+1): positive d moves the point INWARD (towards arc centre)
    For dir = CW  (−1): positive d moves the point OUTWARD (away from centre)
    This follows from ρ = R − dir · d.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section D: Circular Arc Jacobian Assumptions

D1. Circular arc direction Jacobian (clockwise-from-north azimuth)
    Implementation: direction observations use the clockwise-from-north
    azimuth convention θ = atan2(ΔE, ΔN), consistent with JAG3D throughout.
    Partial derivatives:
      ∂θ/∂E_A = −ΔN/D²,   ∂θ/∂N_A = ΔE/D²   (at instrument point A)
      ∂θ/∂E_B =  ΔN/D²,   ∂θ/∂N_B = −ΔE/D²  (at target point B)
    Arc point coordinates are derived from s_k and d via the arc geometry,
    and their E/N partials propagate through the direction Jacobian.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

D2. Circular arc distance Jacobian
    Implementation: distance observations use Euclidean horizontal distance:
      dist = hypot(ΔE, ΔN)
    Partial derivatives:
      ∂dist/∂E_A = −ΔE/dist,  ∂dist/∂N_A = −ΔN/dist
      ∂dist/∂E_B =  ΔE/dist,  ∂dist/∂N_B =  ΔN/dist
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

D3. Direction-to-d partial is zero for same-group observations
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

## Section E: Same-Group Radial Offset Behaviour

E1. Same-group shared radial offset behaviour
    Implementation: arc dynamic points in the same group (same alignmentName
    and moduleNumber) share one ChiosArcRadialOffset instance.  A direction
    observation between two such same-group arc points has ∂θ/∂d = 0 exactly.
    A distance observation between two same-group arc points has non-zero
    ∂dist/∂d because the radial shift moves both endpoints by the same signed
    amount but along their individual radial directions, which are not parallel
    in general (the chord direction differs from both radial directions).
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section F: Unsupported Observation Types

F1. Unsupported observation types correctly rejected
    Implementation: observation types other than Direction and
    HorizontalDistance involving arc dynamic points are rejected by the
    guarded backend production service before any network mutation.
    No silent fallback or partial processing occurs.
    [ ] CONFIRMED   [ ] REJECTED   [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Section G: GUI Writeback Gate and Validation Requirements

G1. Circular arc GUI writeback remaining disabled until further approval
    Implementation: ChiosAlignmentCapability.supportsWriteback(arc) = false
                    ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false
    These flags are enforced at the entry point of
    ChiosReadWriteAdapterWorkflowService and prevent any GUI code path from
    reaching the circular arc backend.
    Panos confirms that no circular arc GUI writeback stage should be started
    before:
      (a) all items in this form are CONFIRMED; AND
      (b) external Excel/manual validation is completed and accepted; AND
      (c) attorney review is completed.
    [ ] CONFIRMED — GUI arc writeback must remain disabled until the above prerequisites are met
    [ ] REJECTED  — GUI arc writeback may proceed now: ___________________
    [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

G2. External Excel/manual validation requirement
    External Excel/manual validation of the circular arc preview output against
    an independently authored dataset has not yet been completed.
    Panos confirms that this external validation is a prerequisite before
    any circular arc production capability expansion.
    [ ] CONFIRMED — external Excel/manual validation is required before arc production expansion
    [ ] REJECTED  — external validation is not required: __________________
    [ ] NEEDS DISCUSSION
    Note: ___________________________________________________________

---

## Panos Sign-Off

Panos signature / initials: ___________________________
Date of review: ___________________________
Any overall comments: ___________________________

---

End of CHIOS Stage 16B Panos Sign-Off Form.
