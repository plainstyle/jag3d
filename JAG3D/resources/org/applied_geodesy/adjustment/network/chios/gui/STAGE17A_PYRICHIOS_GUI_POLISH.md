# Stage 17A: Pyrichios GUI Shell Polish

## Scope

Stage 17A is GUI polish only.

No mathematics changed.
No production capability boundary changed.
No circular arc GUI writeback enabled.
No clothoid support added.
No equation alignments implemented.
No straight-line mathematics altered.
No circular arc mathematics altered.
No unrelated JAG3D code refactored.
No existing tests weakened or removed.
No implicit VPW300 fallback introduced.

## Module naming

CHIOS remains the backend engine name.
Pyrichios is the user-facing module name.

Backend package and class names remain under the `chios` namespace.
User-facing GUI labels use the Pyrichios brand.

## GUI changes in Stage 17A

- Menu labels renamed from CHIOS to Pyrichios user-facing terminology.
- Result pane title changed from "CHIOS results (read-only)" to "Pyrichios trajectory results".
- Combo-box switcher label changed to "Pyrichios trajectory results".
- Status banner messages updated to use Pyrichios wording.
- Column "Shared bHat / intercept" renamed to "Shared alignment parameter".
  TODO Stage 17B: move to advanced/internal columns or hide by default.
- Operator-facing dialog messages updated to use Pyrichios wording.
- Error messages explicitly state that no raw network mutation occurred.

## Coordinate convention label

The convention label is unchanged:
  JAG3D X = Northing, JAG3D Y = Easting

This label is preserved in all dialogs, status banners, and result rows.

## Capability boundaries (unchanged)

- Straight-line VPW300 GUI preview remains supported.
- Straight-line VPW300 GUI writeback remains supported.
- Circular arc backend production preview remains guarded (backend only, no GUI writeback).
- Circular arc GUI writeback remains disabled.
- ChiosAlignmentCapability.supportsWriteback(arc) = false (unchanged).
- ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false (unchanged).

## Validation status (unchanged)

PANOS SIGN-OFF: PENDING
Panos sign-off remains pending. This document does not claim Panos sign-off is complete.

EXTERNAL EXCEL/MANUAL VALIDATION: NOT COMPLETE
External Excel/manual validation remains NOT COMPLETE.
This document does not claim external validation is complete.

ATTORNEY REVIEW: REQUIRED BEFORE PUBLIC DISCLOSURE OR FILING DECISIONS
Attorney review is required before any public disclosure or filing decisions.
This document does not make legal conclusions about patentability, ownership,
novelty, or freedom to operate.

## Stage 17B planned work

- Move "Shared alignment parameter" column to advanced/internal column group.
- Consider dedicated top-level Pyrichios menu if clean implementation is feasible.
- Validate configuration menu item (currently a no-op placeholder).
- Show trajectory results menu item (navigate to Pyrichios result pane).
