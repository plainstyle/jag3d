# CHIOS Stage 10I — Manual Production Validation Guide

This guide describes the exact operator steps for manually validating the CHIOS
workflow from the real JAG3D GUI and producing a defensible acceptance package.
Complete every step in order and record evidence at each step in the companion
`stage10i_validation_record.md` template.

---

## 1. Confirm Branch and Tag

```
git -C /path/to/chios branch --show-current
git -C /path/to/chios tag --points-at HEAD
```

Expected branch: `chios-stage10i-manual-validation`  
Expected tag: `chios-stage10i-manual-validation-pack-pass`

Record both values in the evidence template (fields: **Branch**, **Tag**).

---

## 2. Run All Stage 10H and 10I Gates

Run the combined gate runner and save the full output:

```
bash JAG3D/scripts/run_chios_stage10i_all_gates.sh \
    2>&1 | tee /tmp/chios_stage10i_manual_validation/gate_output.txt
```

All 25 gates must print `PASSED` or equivalent before continuing.  
Record the gate output file path in the evidence template (field: **Gate output file path**).

---

## 3. Print the Validation Pack

```
bash JAG3D/scripts/chios_stage10i_manual_validation_pack.sh
```

This prints:
- current branch and commit hash;
- tags at HEAD;
- exact gate command;
- exact GUI launch command;
- exact VPW300 `.chios` configuration path;
- exact guide and evidence template paths;
- recommended evidence output folder.

Record the **Commit hash** from this output in the evidence template.

---

## 4. Launch JAG3D

Use the command printed by the validation pack script, for example:

```
bash JAG3D/scripts/run_chios_stage10h_jag3d_gui.sh
```

Record the exact GUI launch command used in the evidence template
(field: **GUI launch command**).

---

## 5. Open the VPW300 JAG3D Project

- In the JAG3D menu bar choose **File > Open**.
- Open a JAG3D project that contains VPW300 CHIOS dynamic points.  
  Dynamic point names follow the pattern `VPW300(4,N,<chainage>)`,  
  for example `VPW300(4,N,589)`, `VPW300(4,N,600)`, and `VPW300(4,N,612)`.
- Record the project file path in the evidence template
  (field: **JAG3D project path**).

---

## 6. Record Baseline Coordinates

Before any CHIOS operation, record the raw coordinates for every relevant point.

**Coordinate convention (critical):**
- JAG3D X = Northing
- JAG3D Y = Easting

Record the following in the evidence template (field: **Baseline dynamic point coordinates**
and **Stable/reference points — before coordinates**):

| Point name | JAG3D X (Northing) before | JAG3D Y (Easting) before |
|---|---|---|
| VPW300(4,N,589) | | |
| VPW300(4,N,600) | | |
| VPW300(4,N,612) | | |
| VPW300-A (stable) | | |
| VPW300-B (stable) | | |

---

## 7. Load the VPW300 CHIOS Configuration

- In the JAG3D menu bar choose **Analysis > Load CHIOS configuration**.
- Navigate to and select the persisted VPW300 configuration:

```
JAG3D/resources/org/applied_geodesy/adjustment/network/chios/VPW300_chios_config.chios
```

Record the full absolute path in the evidence template
(field: **CHIOS configuration path**).

Expected result: an information dialog appears confirming the CHIOS project
configuration was loaded, listing the alignment name `VPW300`.

---

## 8. Run CHIOS Preview

- In the JAG3D menu bar choose **Analysis > CHIOS preview**.

Expected results:
- The preview completes without error.
- The CHIOS result table is populated with adjusted Easting and derived
  Northing for each dynamic point.
- The preview does not mutate raw coordinates: the JAG3D X and Y values of
  every point in the project are identical to the baseline recorded in step 6.

Record post-preview coordinates for each dynamic point to confirm no mutation
(field: **Post-preview dynamic point coordinates**):

| Point name | JAG3D X (Northing) post-preview | JAG3D Y (Easting) post-preview | Changed? |
|---|---|---|---|
| VPW300(4,N,589) | | | must be NO |
| VPW300(4,N,600) | | | must be NO |
| VPW300(4,N,612) | | | must be NO |

---

## 9. Inspect the CHIOS Result Table

- Locate the CHIOS result table in the JAG3D result pane.
- Verify that each dynamic point row shows:
  - Adjusted Easting (a value close to the raw JAG3D Y baseline);
  - Derived Northing computed from N = m·E + b̂ (the VPW300 straight-line model).

Take a screenshot of the CHIOS result table and record the file name in the
evidence template (field: **Screenshots**).

---

## 10. Run CHIOS Write Back

- In the JAG3D menu bar choose **Analysis > CHIOS writeback**.

Expected result: a confirmation/warning dialogue asks whether to write adjusted
CHIOS coordinates back to the network.

---

## 11. Confirm the Writeback Dialogue

- Read the dialogue text and verify it identifies the CHIOS operation.
- Confirm the writeback by clicking **OK** (or the confirming button).

Record the dialogue title and text in the evidence template.

---

## 12. Verify Dynamic Point Writeback

After the confirmed writeback, record updated coordinates for each dynamic point
(field: **Post-writeback dynamic point coordinates**):

| Point name | JAG3D X (Northing) post-writeback | JAG3D Y (Easting) post-writeback |
|---|---|---|
| VPW300(4,N,589) | | |
| VPW300(4,N,600) | | |
| VPW300(4,N,612) | | |

Verify the CHIOS writeback convention:
- JAG3D X = Northing derived from the straight-line model  
  (X = m · Y + b̂, where m = VPW300_M_AL and b̂ = estimated intercept)
- JAG3D Y = Easting from the CHIOS adjustment

The JAG3D X value must have changed from the baseline for at least one dynamic
point (the adjustment corrects the residual).

---

## 13. Verify Stable/Reference Points Unchanged

After writeback, confirm that the stable/reference points that anchor the CHIOS
alignment retain their pre-writeback coordinates exactly.

Record in the evidence template (field: **Stable/reference points — after coordinates**):

| Point name | JAG3D X after | JAG3D Y after | Unchanged? |
|---|---|---|---|
| VPW300-A (stable) | | | must be YES |
| VPW300-B (stable) | | | must be YES |

**stable/reference points remain unchanged** is a hard acceptance criterion.

---

## 14. Save the Project

- Choose **File > Save** to persist the written-back coordinates.

---

## 15. Close and Reopen — Verify Persistence

- Close the JAG3D project (**File > Close** or exit and relaunch).
- Reopen the same project file.
- Re-record coordinates for each dynamic point
  (field: **Post-reopen dynamic point coordinates**):

| Point name | JAG3D X post-reopen | JAG3D Y post-reopen | Matches post-writeback? |
|---|---|---|---|
| VPW300(4,N,589) | | | must be YES |
| VPW300(4,N,600) | | | must be YES |
| VPW300(4,N,612) | | | must be YES |

Persistence is confirmed when save, close, reopen yields coordinates identical
to the post-writeback values recorded in step 12.

---

## 16. Record Pass/Fail Decision

Complete all remaining fields in `stage10i_validation_record.md`:
- Screenshots list
- Defects found (or "None")
- Pass/fail decision
- Operator name and date

---

## Pass Criteria Summary

| Criterion | Required outcome |
|---|---|
| All 25 CHIOS gates | PASSED |
| Preview does not mutate raw coordinates | Confirmed |
| CHIOS result table populated | Confirmed |
| Confirmed writeback dialogue | OK clicked |
| Dynamic point writeback correct | JAG3D X = Northing, JAG3D Y = Easting |
| stable/reference points remain unchanged | Confirmed |
| Save, close, reopen persistence | Coordinates match |
