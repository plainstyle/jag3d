# CHIOS Code Feature Summary — Stage 16A
Stage: 16A
Date: 2026-06-03
Status: INTERNAL IP DISCLOSURE PACK — code inventory for attorney review

GATE_COUNT = 49
EXPECTED_OUTPUT = ALL 49 CHIOS GATES PASSED

This is a factual inventory of the CHIOS code features relevant to the Stage 16A
invention disclosure. It is **not legal advice** and makes no claim of novelty
or patentability. See `STAGE16A_CHIOS_INVENTION_DISCLOSURE.md`.

All paths are relative to the repository root and live under
`JAG3D/src/org/applied_geodesy/adjustment/network/chios/`.

---

## 1. Straight-Line Classes and Services

  - `ChiosStraightProjectSpec.java`             — straight-line alignment spec / parameters.
  - `ChiosStraightProjectFactory.java`          — VPW300 fixture builder (anchors, slope, intercept).
  - `ChiosChainageObservationModel.java`        — straight-line chainage observation relation.
  - `ChiosChainageObservation.java`             — chainage observation.
  - `ChiosChainageObservationGroup.java`        — chainage observation group.
  - `ChiosReadWriteAdapterWorkflowService.java` — straight-line production preview + writeback (GUI-exposed).
  - `ChiosReadOnlyNetworkAdapter.java`          — read-only raw-network adapter.
  - `ChiosVPW300FixtureReader.java`             — loads `vpw300_fixture.csv` and assembles a raw network.
  - `ChiosVPW300NativeProjectCreator.java`      — native VPW300 project creation.

Model: `N = m_al * E + b` (Easting free, Northing derived; intercept shared).

---

## 2. Circular Arc Classes and Services

  - `ChiosCircularArcAlignment.java`                          — arc alignment geometry.
  - `ChiosCircularArcDynamicModel.java`                       — chainage / radial-offset parameterisation.
  - `ChiosArcRadialOffset.java`                               — shared radial-offset unknown.
  - `ChiosArcObservationJacobian.java`                        — analytical arc partials.
  - `ChiosArcProjectFactory.java`                             — isolated arc project fixture.
  - `ChiosArcRadialOffset.java`                               — radial offset parameter.
  - `ChiosCircularArcPreviewService.java`                     — isolated read-only arc preview.
  - `ChiosCircularArcReadOnlyPreviewAdapter.java`             — raw-network read-only preview adapter (never mutates).
  - `ChiosCircularArcWriteBackService.java`                   — sandbox writeback (TargetMode.SANDBOX).
  - `ChiosCircularArcSandboxWorkflowService.java`             — sandbox end-to-end workflow.
  - `ChiosCircularArcBackendProductionWorkflowService.java`   — GUARDED backend production writeback.

Model: chainage `s` (per epoch) + radial offset `d` (shared); coordinates
derived from arc centre, radius, and sweep.

---

## 3. Safety and No-Mutation Services

  - `ChiosAlignmentCapability.java` — type-based capability gate:
      - `supportsWriteback(straight)      = true`
      - `supportsLiveAdjustment(straight) = true`
      - `supportsWriteback(arc)           = false`
      - `supportsLiveAdjustment(arc)      = false`
  - Read-only adapters never mutate the raw network on any path, including
    failure paths.
  - Sandbox workflow writes only the explicitly supplied sandbox target points.
  - Production writeback services use snapshot-and-rollback atomicity.
  - The backend production guard `ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED`
    is a mandatory parameter, type-distinct from `TargetMode.SANDBOX`.
  - **Implicit VPW300 fallback is prohibited** — an arc alignment can never
    silently reach the straight-line solver.

---

## 4. GUI Safety Boundary

  - `ChiosGuiWorkflowService.java` delegates exclusively to
    `ChiosReadWriteAdapterWorkflowService`, which enforces
    `ChiosAlignmentCapability.requireAdjustmentSupport()` at its entry.
  - No production GUI source references
    `ChiosCircularArcBackendProductionWorkflowService`.
  - **CIRCULAR ARC GUI WRITEBACK: DISABLED.**

---

## 5. Gate Scripts and Validation Packs

  - Per-stage gate runners: `JAG3D/scripts/run_chios_stage*_all_gates.sh`.
  - Current top runner: `JAG3D/scripts/run_chios_stage16a_all_gates.sh`.
  - Stage 16A IP helper: `JAG3D/scripts/chios_stage16a_ip_disclosure_pack.sh`.
  - Stage 15A technical audit, Stage 15B Panos reconciliation, Stage 15C
    numerical validation, Stage 15D demonstration package, Stage 15E
    build/release package.
  - Stage 16A gate: `ChiosStage16AIpDisclosurePackTest`.

---

## 6. Build / Release Assets

  - Release README:   `release/STAGE15E_RELEASE_README.md`
  - Release manifest:  `release/chios_release_manifest_stage15e.txt`
  - Release helper:    `JAG3D/scripts/chios_stage15e_release_pack.sh`
  - Smoke test:        `JAG3D/scripts/chios_stage15e_smoke_test.sh`
  - VPW300 config:     `VPW300_chios_config.chios`
  - VPW300 fixture:    `vpw300_fixture.csv`

---

## 7. Current Gate Count

CURRENT GATE COUNT: **49** after Stage 16A.

Running `bash JAG3D/scripts/run_chios_stage16a_all_gates.sh` must print:
`ALL 49 CHIOS GATES PASSED`.

---
End of CHIOS Stage 16A Code Feature Summary.
