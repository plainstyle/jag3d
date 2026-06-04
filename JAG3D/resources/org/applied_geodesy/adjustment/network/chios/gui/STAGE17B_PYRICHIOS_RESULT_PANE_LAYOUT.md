# Stage 17B: Pyrichios Result Pane Layout Polish

## Scope

Stage 17B is GUI layout polish only.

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

## What changed

The Pyrichios result pane was cleaned to avoid overlap so it reads as a
coherent, first-class operator result view rather than something embedded in
the old JAG3D global result table stack.

- The title, coordinate convention label and status message now live in a
  distinct, opaque header band above the table.
- The header band no longer overlaps the table column headers or data rows.
- The Pyrichios table starts below the header with adequate top padding.
- The pane paints an opaque background so underlying global result tables
  (variance components, statistics, etc.) do not visually bleed through.
- When the result selector is set to "Pyrichios trajectory results", only the
  Pyrichios pane is visible; underlying variance/statistical tables are hidden
  and covered by the opaque pane background.

## Status banner wording

The operator-facing status banner uses Pyrichios wording:

- READY: Pyrichios trajectory result ready. Writeback not yet applied.
- EMPTY: No Pyrichios trajectory result is available.
- ERROR: Pyrichios result data could not be read.
- STALE: Pyrichios trajectory result is stale. Run Pyrichios preview again before writeback.
- COMMITTED: Pyrichios writeback committed. Dynamic Pyrichios points updated.

A short status prefix is shown alongside each banner:

- Status: Ready
- Status: Empty
- Status: Error
- Status: Stale
- Status: Committed

The backend model constant `ChiosGuiResultTableModel.STALE_MESSAGE` is
preserved unchanged for backward compatibility; the polished STALE banner is
produced at the display layer only.

## Table column naming

The Pyrichios table columns are:

- Point id
- Group
- Chainage
- Original E
- Original N
- Adjusted E
- Adjusted N
- ΔE
- ΔN
- Movement
- Shared alignment parameter

The "Shared alignment parameter" column is an advanced/internal diagnostic and
remains visible to the operator.

## Coordinate convention label

The convention label is unchanged and remains visible in the header band:

  JAG3D X = Northing, JAG3D Y = Easting

## Capability boundaries (unchanged)

- Straight-line VPW300 GUI preview remains supported.
- Straight-line VPW300 GUI writeback remains supported.
- Circular arc backend production preview remains guarded (backend only, no GUI writeback).
- Circular arc GUI writeback remains disabled.
- ChiosAlignmentCapability.supportsWriteback(arc) = false (unchanged).
- ChiosAlignmentCapability.supportsLiveAdjustment(arc) = false (unchanged).
- No GUI source calls ChiosCircularArcBackendProductionWorkflowService.

## Backend behaviour (unchanged)

- Preview only does not mutate the raw network.
- Writeback requires a fresh successful preview.
- Writeback consumes the pending result.
- A stale result rejects writeback.
- Stable/reference points remain unchanged.
- Ordinary non-Pyrichios observations remain unchanged.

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
