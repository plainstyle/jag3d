# CHIOS Stage 10I — GUI Manual Validation Package

This document is the canonical manual validation README for Stage 10I.
It is machine-checked by `ChiosGuiManualValidationPackageTest` and is the
primary reference for any operator performing a live GUI acceptance session.

---

## Coordinate Convention (critical)

**JAG3D X = Northing**  
**JAG3D Y = Easting**

This convention is enforced throughout the CHIOS backend and must be verified
during every writeback step.

---

## CHIOS Configuration Resource

The persisted VPW300 CHIOS configuration file shipped in this repository is:

```
JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios
```

Load this file in the GUI via **Analysis > Load CHIOS configuration**.

---

## Compile and Launch Command

### Step 1 — Compile

```
javac --module-path "JAG3D/lib:${JAVAFX_LIB:-/usr/share/openjfx/lib}" \
      --add-modules javafx.controls,javafx.swing \
      -sourcepath "JAG3D/src:JAG3D/resources" \
      -d /tmp/chios-stage10h-jag3d-classes \
      JAG3D/src/org/applied_geodesy/jag3d/JAG3DApp.java
```

### Step 2 — Launch

```
bash JAG3D/scripts/run_chios_stage10h_jag3d_gui.sh
```

The launch script compiles JAG3D from source and starts the JavaFX GUI.
The `JAVAFX_LIB` environment variable overrides the default JavaFX library
path (`/usr/share/openjfx/lib`).

---

## Run All Gates First

Before starting the GUI session, run all 25+1 CHIOS gates:

```
bash JAG3D/scripts/run_chios_stage10i_all_gates.sh \
    2>&1 | tee /tmp/chios_stage10i_manual_validation/gate_output.txt
```

All gates must print `PASSED` before proceeding.

---

## VPW300 JAG3D Project — Blocker and Stage 10J Recommendation

**No GUI-loadable VPW300 JAG3D project asset is included in Stage 10I.**

JAG3D stores its projects as HSQLDB embedded databases (`.script`, `.properties`,
`.lobs` file groups). Creating a correct, version-matched HSQLDB project file
programmatically requires driving the full `SQLManager`/`SQLDatabase` persistence
stack, including schema migration logic, which is outside the scope of Stage 10I.

**Stage 10J recommendation:** implement a `ChiosVPW300ProjectImporter` that uses
`JAG3D/src/org/applied_geodesy/jag3d/sql/SQLManager.java` to create a new HSQLDB
project, populate it from `vpw300_fixture.csv` via `ChiosVPW300FixtureReader`, and
write it to a stable path under `manual_validation/` so the GUI can open it
directly. The importer should also run the CHIOS backend gates against the freshly
created project to confirm round-trip correctness before the file is committed.

Until Stage 10J is complete, the operator must open an existing JAG3D project that
contains VPW300 CHIOS dynamic points (names matching `VPW300(4,N,<chainage>)`) and
stable/reference points (`VPW300-A`, `VPW300-B`).

---

## Manual Validation Steps

### 1. Confirm branch and commit

```
git branch --show-current
git tag --points-at HEAD
```

Expected branch: `chios-stage10i-manual-validation`

### 2. Run all gates (see above)

### 3. Launch JAG3D

```
bash JAG3D/scripts/run_chios_stage10h_jag3d_gui.sh
```

### 4. Open a VPW300 project

- **File > Open** — navigate to a JAG3D project containing:
  - Dynamic points named `VPW300(4,N,<chainage>)`, e.g. `VPW300(4,N,589)`
  - Stable/reference points `VPW300-A` and `VPW300-B`
  - Ordinary non-CHIOS observations (directions and distances between stable
    and dynamic points)

### 5. Record baseline coordinates

Before any CHIOS operation, record all point coordinates
(**JAG3D X = Northing**, **JAG3D Y = Easting**).

### 6. Load the CHIOS configuration

- **Analysis > Load CHIOS configuration**
- Select:
  ```
  JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios
  ```
- Expected: confirmation dialog listing alignment `VPW300`.

### 7. Run CHIOS Preview

- **Analysis > CHIOS preview**

Expected:
- CHIOS result table populated with adjusted Easting and derived Northing.
- The preview does not mutate raw coordinates: all point JAG3D X / Y values
  are identical to baseline.
- ordinary non-CHIOS observations remain unchanged.

### 8. Inspect the CHIOS result table

Verify each dynamic point row shows adjusted Easting (≈ baseline JAG3D Y) and
derived Northing (N = m·E + b̂, VPW300 straight-line model).

### 9. Run CHIOS Write Back

- **Analysis > CHIOS writeback**
- A confirmation dialogue must appear.

### 10. Confirm the writeback

- Click **OK** (or the confirming button).

### 11. Verify dynamic point writeback convention

After writeback:

| Point | Expected JAG3D X | Expected JAG3D Y |
|---|---|---|
| VPW300(4,N,589) | Northing derived from N = m·E + b̂ | Adjusted Easting from CHIOS |
| VPW300(4,N,612) | Northing derived from N = m·E + b̂ | Adjusted Easting from CHIOS |

**JAG3D X = Northing** (derived from the straight-line model)  
**JAG3D Y = Easting** (from the CHIOS adjustment)

### 12. Verify stable/reference points remain unchanged

After writeback, confirm that `VPW300-A` and `VPW300-B` have exactly the same
JAG3D X and JAG3D Y as the baseline recorded in step 5.

**stable/reference points remain unchanged** is a hard acceptance criterion.

### 13. Verify ordinary non-CHIOS observations remain unchanged

After writeback, confirm that the direction and distance observations between
stable and dynamic points that were present before the CHIOS operation are
still present and unmodified.

**ordinary non-CHIOS observations remain unchanged** is a hard acceptance
criterion.

### 14. Save the project

- **File > Save**

### 15. Close and reopen — verify persistence

- **File > Close** (or exit and relaunch JAG3D)
- Reopen the same project.
- Confirm that post-writeback dynamic point coordinates are unchanged after
  save, close, and reopen.

---

## Pass Criteria Summary

| Criterion | Required outcome |
|---|---|
| All CHIOS gates | PASSED |
| Preview does not mutate raw coordinates | Confirmed |
| CHIOS result table populated | Confirmed |
| Writeback confirmation dialog shown | OK clicked |
| JAG3D X = Northing, JAG3D Y = Easting for dynamic points | Confirmed |
| stable/reference points remain unchanged | Confirmed |
| ordinary non-CHIOS observations remain unchanged | Confirmed |
| Save, close, reopen persistence | Coordinates match |
