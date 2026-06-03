# CHIOS Technical Audit Report — Stage 15A
Stage: 15A
Date: 2026-06-03
Status: FREEZE AUDIT — no new mathematics, no GUI enablement

This document records the authoritative capability boundary of the CHIOS
implementation at the Stage 15A freeze point.  It is a static audit; no
new mathematics is introduced and no GUI writeback is enabled.

---

## 1. Straight-Line Capability

Alignment type: ChiosStraightProjectSpec.AlignmentParameters
Model: N = m_al * E + b  (Easting free, Northing derived)
Production workflow: ChiosReadWriteAdapterWorkflowService
GUI workflow: ChiosGuiWorkflowService

  - Configuration and persistence:    SUPPORTED
  - Registry construction / geometry: SUPPORTED
  - Preview / solve:                  SUPPORTED
  - Raw-network writeback:            SUPPORTED
  - GUI workflow:                     SUPPORTED

STRAIGHT-LINE PRODUCTION WRITEBACK: SUPPORTED

The straight-line preview–writeback cycle is gated by
ChiosAlignmentCapability.supportsLiveAdjustment() and
ChiosAlignmentCapability.supportsWriteback(), both of which return true
for ChiosStraightProjectSpec.AlignmentParameters.  The VPW300 production
workflow has been validated end-to-end through Stage 11B.

---

## 2. Circular Arc Capability

Alignment type: ChiosCircularArcAlignment
Geometry: ChiosCircularArcDynamicModel (chainage/radial-offset parameterisation)

  - Configuration and persistence:                              SUPPORTED
  - Registry construction / geometry:                           SUPPORTED
  - Preview / solve (isolated ChiosArcProjectFactory project):  SUPPORTED
  - Raw-network read-only preview (ChiosCircularArcReadOnlyPreviewAdapter): SUPPORTED
  - Sandbox writeback (ChiosCircularArcWriteBackService):                   SUPPORTED
  - Sandbox end-to-end (ChiosCircularArcSandboxWorkflowService):            SUPPORTED
  - Guarded backend production writeback:                                   SUPPORTED WITH GUARD
  - GUI writeback:                                                          DISABLED

CIRCULAR ARC BACKEND PRODUCTION WRITEBACK REQUIRES EXPLICIT GUARD

The service ChiosCircularArcBackendProductionWorkflowService requires
ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED on every call.
A null guard is rejected before any network inspection or mutation.
The guard type is entirely distinct from TargetMode.SANDBOX: the Java
type system prevents accidental substitution at compile time.

CIRCULAR ARC GUI WRITEBACK: DISABLED

ChiosGuiWorkflowService delegates to ChiosReadWriteAdapterWorkflowService,
which enforces ChiosAlignmentCapability.requireAdjustmentSupport() at its
entry point.  That method throws UnsupportedOperationException for any
non-straight-line alignment, including ChiosCircularArcAlignment.

ChiosAlignmentCapability.supportsWriteback(arc)       = false
ChiosAlignmentCapability.supportsLiveAdjustment(arc)  = false

No GUI path leads to ChiosCircularArcBackendProductionWorkflowService.

---

## 3. Disabled Capabilities

CLOTHOID: NOT IMPLEMENTED

No clothoid geometry, configuration, alignment class, preview service,
sandbox service, or backend production service exists.
ChiosAlignmentCapability contains no clothoid type check.
No clothoid stage has been defined or scheduled.

EQUATION ALIGNMENT: NOT IMPLEMENTED

No equation-alignment geometry, configuration, or workflow service exists.
This is not a planned near-term stage.

---

## 4. GUI Safety Boundary

The GUI writeback safety boundary is enforced at three independent layers:

  (a) Type gate:  ChiosAlignmentCapability.supportsLiveAdjustment(alignment)
      Returns false for any non-straight-line alignment.
      Applied at ChiosReadWriteAdapterWorkflowService.preview() entry before
      any raw-network inspection.

  (b) GUI service:  ChiosGuiWorkflowService.runPreview()
      Delegates exclusively to ChiosReadWriteAdapterWorkflowService.preview().
      Arc alignments are rejected at layer (a).

  (c) Architectural separation:  ChiosCircularArcBackendProductionWorkflowService
      is a backend-only service.  No production GUI code references it.
      It cannot be reached via ChiosGuiWorkflowService.

---

## 5. Backend Production Guard Boundary

ChiosCircularArcBackendProductionWorkflowService.execute() safety gates,
all checked before any network mutation:

  (a) productionGuard is ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED
  (b) rawNetwork, arc, expectedAlignmentId, dynamicPointSpecs are non-null
      and non-empty
  (c) expectedAlignmentId equals arc.getAlignmentName()
  (d) every dynamic spec point name exists in rawNetwork
  (e) arc-involving observations are Direction or HorizontalDistance only
  (f) preview must converge
  (g) every dynamic point id in the preview result exists in rawNetwork

ChiosCircularArcBackendProductionWorkflowService.writeToNetwork() safety
gates (same (a)–(e), applied to a pre-built converged result).

---

## 6. No-Mutation Guarantees

  - ChiosCircularArcReadOnlyPreviewAdapter: rawNetwork is NEVER mutated on
    any code path, including failure paths.

  - ChiosCircularArcSandboxWorkflowService: rawNetwork is NEVER mutated.
    Only the explicitly supplied sandboxTargetPoints list is written.

  - ChiosCircularArcBackendProductionWorkflowService.execute(): rawNetwork is
    not mutated during the preview phase.  Mutation of dynamic points occurs
    only after all safety gates pass.  A snapshot-and-rollback mechanism
    protects against partial mutation on unexpected RuntimeException.

  - ChiosReadWriteAdapterWorkflowService: the straight-line writeback also
    uses a snapshot-and-rollback mechanism.

---

## 7. JAG3D X/Y Convention

This convention is identical throughout all CHIOS stages and services:

  JAG3D X = Northing   (setX0 / getX0, setX / getX)
  JAG3D Y = Easting    (setY0 / getY0, setY / getY)

In Point2D construction: new Point2D(name, northing, easting)
In writeback: setX0(northing) and setY0(easting)

The convention is enforced in every writeback service and tested by
dedicated gate sections in Stage 9B, Stage 10D, Stage 14E, Stage 14G,
and Stage 14H.

---

## 8. Known Limitations

  - Circular arc live adjustment is disabled (supportsLiveAdjustment(arc) = false).
    The adjustment solver wiring for production GUI use is incomplete.

  - Circular arc GUI writeback is disabled pending further review and a
    dedicated GUI enablement stage with new gates.

  - No clothoid support exists and none is planned in the current roadmap.

  - No equation alignment support exists.

  - No 3D or slope-distance adjustment for arc dynamic points.

  - Only Direction and HorizontalDistance observation types are supported
    for arc-involving observations.

---

## 9. Remaining Technical Risks

  - Any future GUI enablement of circular arc writeback must introduce a new
    explicit stage, a new gate, and a new GUI safety boundary test before
    ChiosAlignmentCapability.supportsWriteback(arc) is set to true.

  - The JAG3D X = Northing / Y = Easting convention must be preserved in
    all future extensions without exception.

  - The production backend guard (ProductionWriteBackGuard) must remain
    a mandatory parameter and must never be given a default value.

  - The implicit VPW300 fallback prohibition must be preserved: a circular
    arc alignment must never silently fall through to the straight-line solver.

---

## 10. Recommended Next Stages

  - Stage 15B: GUI circular arc writeback enablement.
    Required: new gate, new GUI safety boundary test, new dedicated
    ChiosAlignmentCapability flag change with explicit guard.

  - Stage 15C (or later): clothoid support.
    Required: new geometry class, new configuration, new gate chain.

  - Stage 16: multi-alignment workflow with mixed straight-line and arc segments.

---
End of CHIOS Stage 15A Technical Audit Report.
