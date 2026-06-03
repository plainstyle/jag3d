# CHIOS Stage 15E — Build and Release Package

Stage: 15E
Date: 2026-06-03
Status: BUILD AND RELEASE PACKAGING — no new mathematics, no GUI writeback enablement

---

## Purpose

This release package provides a reproducible, auditable snapshot of the CHIOS MVP
at Stage 15E.  It allows any reviewer or operator to:

  - checkout the repository on a clean machine
  - run the full 48-gate CHIOS regression suite
  - launch and demonstrate the VPW300 straight-line production workflow
  - inspect the circular arc backend capability boundary
  - audit Stage 15A freeze, Stage 15B Panos reconciliation, Stage 15C numerical
    validation, and Stage 15D demonstration pack artefacts

This is packaging, release discipline and reproducibility work.  It is NOT new
mathematics, NOT GUI circular arc writeback enablement, and NOT production feature
expansion.

---

## Clean Checkout Assumptions

  1. Git repository cloned from the canonical CHIOS remote.
  2. Working directory is the repository root (same level as the JAG3D/ folder).
  3. Branch: chios-stage15e-build-release-packaging
  4. Tag at release commit: chios-stage15e-build-release-packaging-pass
  5. No local uncommitted changes.

---

## Java and JavaFX Requirements

  - Java 17 or later (tested with OpenJDK Zulu 25.0.3).
  - JavaFX 17 or later (tested with OpenJFX at /usr/share/openjfx/lib).
  - Set JAVAFX_LIB environment variable if JavaFX is not at the default path:
      export JAVAFX_LIB=/path/to/javafx/lib

  The gate runner, demo helper, and smoke-test all honour the JAVAFX_LIB
  environment variable.  If it is not set, /usr/share/openjfx/lib is used.

---

## Exact Gate Command

Run all 48 CHIOS gates from the repository root:

    bash JAG3D/scripts/run_chios_stage15e_all_gates.sh

Expected final line:

    ALL 48 CHIOS GATES PASSED

---

## Exact Demo Helper Command

    bash JAG3D/scripts/chios_stage15d_demo_pack.sh

This prints branch, commit, tags, gate command, demo resource paths, and the
capability status summary.

---

## Exact Numerical Validation Helper Command

    bash JAG3D/scripts/chios_stage15c_numerical_validation_pack.sh

This prints the Stage 15C report path, evidence file path, VPW300 fixture and
config paths, and the external validation sign-off notice.

---

## Release Pack Helper Command

    bash JAG3D/scripts/chios_stage15e_release_pack.sh

This prints branch, commit, tags, gate command, release README path, release
manifest path, Stage 15A/B/C/D resource paths, VPW300 paths, and capability
status.

---

## Smoke Test Command

    bash JAG3D/scripts/chios_stage15e_smoke_test.sh

Prints Java version, JavaFX path, verifies key release resources exist, and
invokes the full gate suite.  Fails fast if key resources are missing.

---

## How to Launch or Test JAG3D/CHIOS Locally

### Running the gate suite (headless, recommended for CI)

    bash JAG3D/scripts/run_chios_stage15e_all_gates.sh

### Running individual gates (example: Stage 15E gate only)

    CLASS_DIR=$(mktemp -d)
    JAVAFX_LIB=${JAVAFX_LIB:-/usr/share/openjfx/lib}

    javac \
        --module-path "JAG3D/lib:${JAVAFX_LIB}" \
        --add-modules javafx.controls,javafx.swing \
        -sourcepath "JAG3D/src:JAG3D/resources" \
        -d "$CLASS_DIR" \
        JAG3D/src/org/applied_geodesy/adjustment/network/chios/ChiosStage15EBuildReleasePackagingTest.java

    java --class-path "$CLASS_DIR:JAG3D/resources:JAG3D/lib/*:${JAVAFX_LIB}/*" \
        org.applied_geodesy.adjustment.network.chios.ChiosStage15EBuildReleasePackagingTest

### Running the JAG3D GUI (requires display)

Launching the full JAG3D GUI requires a display.  Use the existing JAG3D launch
mechanism with the CHIOS project file loaded.  The GUI supports the VPW300
straight-line workflow end-to-end.

---

## Key Resource Paths

  Release README  : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/release/STAGE15E_RELEASE_README.md
  Release manifest: JAG3D/resources/org/applied_geodesy/adjustment/network/chios/release/chios_release_manifest_stage15e.txt
  Stage 15A audit : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15A_TECHNICAL_AUDIT.md
  Stage 15B recon : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15B_PANOS_THEORY_RECONCILIATION.md
  Stage 15C valid : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/audit/STAGE15C_NUMERICAL_VALIDATION.md
  Stage 15D demo  : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/demo/STAGE15D_CHIOS_DEMO_GUIDE.md
  VPW300 config   : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios
  VPW300 fixture  : JAG3D/resources/org/applied_geodesy/adjustment/network/chios/vpw300_fixture.csv

---

## Coordinate Convention

  JAG3D X = Northing (first coordinate in JAG3D project files)
  JAG3D Y = Easting  (second coordinate in JAG3D project files)

  The CHIOS VPW300 model is: N = m_al * E + b (Easting free, Northing derived).
  Easting and Northing must NOT be swapped at any integration boundary.

---

## Known Limitations

  - Circular arc GUI writeback is NOT enabled (see capability statement below).
  - External Excel/manual validation of the circular arc preview result has NOT
    been completed and remains a SEPARATE pending sign-off item.
  - Clothoid alignment is NOT implemented.
  - Equation alignment is NOT implemented.
  - This package is not yet a generic SaaS or universal viaduct product.  It is a validated MVP for the VPW300 straight-line alignment case with a gated and guarded circular arc backend.

---

## Capability Status

  STRAIGHT-LINE PRODUCTION WRITEBACK: SUPPORTED
    ChiosAlignmentCapability.supportsWriteback(straight)      = true
    ChiosAlignmentCapability.supportsLiveAdjustment(straight) = true

  CIRCULAR ARC GUI WRITEBACK: DISABLED
    ChiosAlignmentCapability.supportsWriteback(arc)           = false
    ChiosAlignmentCapability.supportsLiveAdjustment(arc)      = false
    Reason: pending Panos theory sign-off and external Excel/manual validation.

  CIRCULAR ARC BACKEND PRODUCTION WRITEBACK: GUARDED
    Requires explicit ProductionWriteBackGuard.PRODUCTION_BACKEND_CONFIRMED.
    Not exposed through the GUI workflow.

---

## External Excel/Manual Validation Sign-Off

  NOTICE: External Excel/manual validation of the circular arc preview result
  is a SEPARATE sign-off item and has NOT been completed.
  Stage 15E does not constitute that sign-off.
  A field-data comparison or independent Excel/solver comparison must be
  explicitly supplied and recorded before circular arc GUI writeback is enabled.

---

## Not a Generic SaaS or Universal Viaduct Product

  This CHIOS MVP is purpose-built for the VPW300 viaduct case.  It is not yet
  a generic SaaS or universal viaduct alignment product.  Generalization,
  multi-project support, and external deployment are out of scope for Stage 15E.

---

## Stage Summary

  Stage 15A: Technical audit freeze
  Stage 15B: Panos theory reconciliation
  Stage 15C: Numerical validation evidence pack
  Stage 15D: Demonstration package
  Stage 15E: Build and release packaging (this stage)
  Total gates: 48
  Tag: chios-stage15e-build-release-packaging-pass
