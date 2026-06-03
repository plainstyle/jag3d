# CHIOS Invention Disclosure Report — Stage 16A
Stage: 16A
Date: 2026-06-03
Status: INTERNAL IP DISCLOSURE PACK — no new mathematics, no GUI enablement

---

## 0. Purpose of This Disclosure Pack

This document is an **internal invention disclosure pack** prepared to support
patent attorney review and commercial protection planning for the CHIOS
implementation built on top of JAG3D.

It collects, in one place, a factual technical description of what the CHIOS
implementation currently does, where its capability boundary lies, and the
evidence that supports those claims. Its purpose is to give a qualified patent
attorney enough technical detail to advise on protection strategy. Every
candidate "protectable feature" below is framed strictly as an **issue for
attorney review**, not as an assertion that anything is in fact protectable.

---

## 1. Non-Legal Disclaimer

**This document is not legal advice.**

This is not a patent filing, not a patent application, not a legal opinion, and
not a freedom-to-operate analysis. Nothing here is a conclusion about
patentability, novelty, inventive step, ownership, or freedom to operate. The
author is not making any legal determination.

All statements about "possible protectable features", "possible trade secrets",
novelty, or prior art are **open questions for a qualified patent attorney**.
**Attorney review is required before any public disclosure or any filing
decision.** No public disclosure, demonstration to third parties, publication,
or filing should proceed on the basis of this document alone.

---

## 2. Technical Problem Addressed

Long, slender civil-engineering structures such as the VPW300 viaduct are
monitored by repeated geodetic survey of dynamic points distributed along the
structure. The classical least-squares network adjustment treats each dynamic
point as two free planimetric unknowns (Easting, Northing).

The technical problem CHIOS addresses is: how to constrain those dynamic points
to the structure's design alignment so that the adjustment estimates physically
meaningful along-alignment movement with **fewer unknowns and a stronger
geometric model**, while integrating into an existing, unmodified JAG3D
least-squares engine without altering its core mathematics.

---

## 3. Current CHIOS Implementation Boundary

The CHIOS implementation at this freeze point supports:

  - Straight-line VPW300 production preview and raw-network writeback.
  - Circular arc backend preview (isolated, read-only).
  - Circular arc sandbox writeback (never mutates the raw network).
  - Circular arc **backend** production writeback **behind an explicit guard**.

The implementation deliberately does **not**:

  - enable circular arc **GUI** writeback (disabled);
  - implement clothoid alignments (not implemented);
  - implement equation alignments (not implemented);
  - permit any implicit fallback from a circular arc alignment to the
    straight-line VPW300 solver (prohibited).

This boundary is authoritatively recorded in the Stage 15A technical audit and
enforced by the CHIOS gate chain.

---

## 4. Straight-Line VPW300 Method Summary

Alignment type: `ChiosStraightProjectSpec.AlignmentParameters`.

Model: `N = m_al * E + b` — Easting is the free per-epoch coordinate and
Northing is derived from the fixed alignment slope `m_al` and the shared
best-fit-line intercept `b` (`BestFitLineIntercept`). The alignment slope is
derived from two fixed anchor coordinates and is **not** an adjusted unknown.

Each dynamic point is parameterised by one free Easting unknown per epoch, with
one shared intercept unknown across the alignment. The chainage observation
model (`ChiosChainageObservationModel`) expresses observed movement as a signed
along-line distance; the intercept partial derivative cancels exactly to zero in
the same-line difference. Production preview and writeback run through
`ChiosReadWriteAdapterWorkflowService` with snapshot-and-rollback atomicity.

The straight-line VPW300 production workflow is the only workflow currently
exposed through the JAG3D GUI.

---

## 5. Circular Arc Backend Method Summary

Alignment type: `ChiosCircularArcAlignment`; geometry parameterised by
`ChiosCircularArcDynamicModel`.

The circular arc model preserves the structural parallel with the straight-line
model using exactly **two unknowns** per dynamic point relation:

  - per-epoch unknown: arc **chainage** `s` (along-arc length from the start);
  - shared unknown: **radial offset** `d` (`ChiosArcRadialOffset`);
  - derived coordinates: `E = Ec + ρ·cos(θ)`, `N = Nc + ρ·sin(θ)`,
    where `θ = startAngle + dir·s/R`, `ρ = R − dir·d`, and `dir = +1` (CCW) /
    `−1` (CW).

Chainage (not angle) is chosen as the along-arc unknown so that the
derived-coordinate computation is a single `pointAt(chainage, offset)` call,
the chainage-observation partial is trivial, and approximate values come
directly from the field survey. Analytical partial derivatives are provided
(`∂E/∂s = −dir·ρ·sin(θ)/R`, `∂N/∂s = +dir·ρ·cos(θ)/R`).

The **circular arc backend** production writeback path
(`ChiosCircularArcBackendProductionWorkflowService`) is backend-only and is
**guarded**: every call requires
`ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED`, a type entirely distinct
from the sandbox `TargetMode.SANDBOX`, so the Java type system prevents
accidental substitution. It is never reachable from the GUI.

---

## 6. Dynamic Point Model Summary

A CHIOS dynamic point is a survey point whose identity encodes its alignment
membership, module number, side, and offset. `ChiosDynamicPointId` parses both
an explicit form `NAME(module,side,num)` and a compact form `NAMEside(num)`,
where side is `N`/`S`. Dynamic points are modelled as `DynamicPoint2D` instances
in a real JAG3D `NetworkAdjustment`, distinct from stable reference points.

The parameterisation deliberately reduces each dynamic point from two free
planimetric unknowns to a single along-alignment unknown plus a shared offset,
which is the core geometric idea common to both the straight-line and circular
arc models.

---

## 7. Chainage and Trajectory Model Summary

Chainage is the along-alignment arc-length coordinate measured from the start of
the alignment. For both alignment types, observed movement of a dynamic point is
expressed relative to a reference point along the same trajectory, so that the
adjustment estimates physically meaningful along-alignment displacement. The
trajectory model (`ChiosAlignment` / `ChiosAlignmentProjection`) provides
`getDerivedNorthing()` and `getChainage()` so the observation model is decoupled
from the concrete alignment type. The same chainage observation relation applies
across straight-line and circular arc alignments.

---

## 8. JAG3D Coordinate Convention

CHIOS uses a fixed, tested coordinate convention at every integration boundary:

  - **JAG3D X = Northing** (`setX0`/`getX0`, `setX`/`getX`).
  - **JAG3D Y = Easting** (`setY0`/`getY0`, `setY`/`getY`).

Every `Point2D` construction is `new Point2D(name, northing, easting)` and every
writeback uses `setX0(northing)` and `setY0(easting)`. This convention is a
deliberate CHIOS-specific invariant — it is not standard across all JAG3D code —
and the axes must **never** be swapped at any integration boundary. It is
enforced and tested in dedicated gate sections across multiple stages.

---

## 9. Validation Evidence Summary

The CHIOS claims in this disclosure are backed by validation evidence:

  - VPW300 straight-line numerical validation (fixture load, real JAG3D
    least-squares solve from perturbed initial values back to truth, and an
    end-to-end preview + writeback cycle), recorded in the Stage 15C numerical
    validation report.
  - A static capability audit recorded in the Stage 15A technical audit.
  - A theory reconciliation against the independent Panos derivation, recorded
    in the Stage 15B reconciliation report and checklist.
  - A reproducible demonstration package (Stage 15D) and a build/release package
    (Stage 15E).

All of the above is exercised by the CHIOS gate chain. See the companion
disclosure evidence index for exact paths.

**Pending external validation:** external Excel/manual validation of the
circular arc preview result remains a **separate, incomplete sign-off item**.
This disclosure does not constitute that sign-off.

---

## 10. Disabled Capabilities and Limitations

  - **CIRCULAR ARC GUI WRITEBACK: DISABLED.**
    `ChiosAlignmentCapability.supportsWriteback(arc) = false` and
    `supportsLiveAdjustment(arc) = false`. No GUI path reaches the arc backend
    production writeback service.
  - **CLOTHOID: NOT IMPLEMENTED.**
  - **EQUATION ALIGNMENT: NOT IMPLEMENTED.**
  - **IMPLICIT VPW300 FALLBACK: PROHIBITED.** A circular arc alignment must never
    silently fall back to the straight-line VPW300 solver.
  - Only `Direction` and `HorizontalDistance` observation types are supported for
    arc-involving observations.
  - No 3D or slope-distance adjustment for arc dynamic points.
  - This is a purpose-built VPW300 MVP, not a generic SaaS or universal viaduct
    product.

---

## 11. Possible Protectable Implementation Features (Issues for Attorney Review)

The following are **candidate** features that *may* be of interest for
protection. Each is listed **only as an issue for attorney review** — no claim of
novelty, inventive step, or patentability is made here.

  1. The reduction of each dynamic monitoring point to a single along-alignment
     unknown (Easting for straight lines; chainage for arcs) plus a single
     shared alignment unknown (intercept; radial offset), preserving a common
     structural parallel across alignment types — *issue for attorney review.*
  2. The choice of chainage (rather than angle) as the circular arc along-arc
     unknown, with the associated analytical partial derivatives — *issue for
     attorney review.*
  3. The integration method that constrains dynamic points to a design alignment
     inside an unmodified third-party least-squares engine without altering its
     core mathematics — *issue for attorney review.*
  4. The layered GUI safety boundary and the type-distinct production writeback
     guard that prevents an unvalidated alignment type from mutating a raw
     network — *issue for attorney review.*
  5. The dynamic point identifier scheme encoding alignment, module, side, and
     offset — *issue for attorney review.*

---

## 12. Possible Trade Secret Elements (Issues for Attorney Review)

The following may be candidates for **trade secret** rather than patent
protection, or for a mixed strategy. Listed **only as issues for attorney
review**:

  - Specific VPW300 anchor coordinates, alignment slope, and calibration
    constants.
  - The detailed numerical tolerances and convergence settings used in
    validation.
  - The specific safety-gate ordering and rollback strategy in the production
    writeback services.
  - Internal heuristics for approximate initial values from field survey data.

Whether any of these is better protected as a trade secret, by patent, by
copyright, or kept confidential is an **open question for attorney review**.

---

## 13. Known Risks and Uncertainties

  - The circular arc workflow has **not** completed external Excel/manual
    validation; its numerical correctness for production is not yet signed off.
  - Some candidate features may build on, or be anticipated by, prior art
    (general least-squares network adjustment, alignment-constrained monitoring,
    JAG3D itself). Prior-art assessment is an attorney task.
  - The relationship to JAG3D's own (third-party) licensing and to any
    derivative-work questions is unresolved and is an attorney/licensing task.
  - Public demonstration or publication before filing could affect rights in
    some jurisdictions — see the prior disclosure timeline below.

---

## 14. Prior Disclosure / Publication Timeline (Placeholder)

This is a **placeholder** to be completed with counsel. Any event that may
constitute a prior disclosure or publication must be recorded here with its
date, audience, and content, because prior disclosure can affect rights in some
jurisdictions.

| Date | Event / audience | Content disclosed | Public? | Notes |
|------|------------------|-------------------|---------|-------|
| _TBD_ | _e.g. internal demo_ | _TBD_ | _TBD_ | _to be completed with attorney_ |
| _TBD_ | _e.g. customer demo_ | _TBD_ | _TBD_ | _to be completed with attorney_ |

No entry above should be treated as a legal characterisation of disclosure.
The completeness and interpretation of this timeline is an **issue for attorney
review** and must be settled before any filing decision.

---

## 15. Ownership / Contribution Questions (Issues for Attorney Review)

  - Who are the inventors / contributors to each candidate feature, and what did
    each contribute? — *issue for attorney review.*
  - Were any contributions made under an employment or client contract that
    assigns rights to an employer or client? — *issue for attorney review.*
  - Is JAG3D (third-party) code involved in a way that affects ownership or
    creates joint-ownership / derivative-work questions? — *issue for attorney
    review.*
  - Are there any funding, grant, or collaboration agreements that affect
    ownership? — *issue for attorney review.*

---

## 16. Recommended Attorney Review Questions

A full checklist is provided in the companion
`STAGE16A_PATENT_ATTORNEY_QUESTIONS.md`. In summary, the attorney is asked to
advise on: patentability of the candidate features; relevant prior art; the
impact of any prior disclosure; employer/client ownership and inventor
contribution; joint ownership; copyright versus patent versus trade secret
strategy; source-code disclosure risk; public demonstration risk; and
jurisdiction and filing priority.

**Reminder: this document is not legal advice, and attorney review is required
before any public disclosure or filing decision.**

---
End of CHIOS Stage 16A Invention Disclosure Report.
