# CHIOS Stage 10I — Validation Evidence Record

Complete all fields during the manual validation session described in
`stage10i_manual_validation.md`. Leave no field blank; write "N/A" only if
a field genuinely does not apply.

---

## Session Identity

| Field | Value |
|---|---|
| **Date** | |
| **Operator name** | |
| **Branch** | |
| **Commit hash** | |
| **Tag** | |
| **Gate output file path** | |

---

## Environment

| Field | Value |
|---|---|
| **OS / platform** | |
| **Java version** (`java -version`) | |
| **JavaFX lib path** | |
| **GUI launch command** | |
| **CHIOS configuration path** | |
| **JAG3D project path** | |

---

## Baseline Dynamic Point Coordinates (before any CHIOS operation)

Record from the JAG3D point coordinate table (JAG3D X = Northing, JAG3D Y = Easting).

| Point name | JAG3D X (Northing) | JAG3D Y (Easting) |
|---|---|---|
| VPW300(4,N,589) | | |
| VPW300(4,N,600) | | |
| VPW300(4,N,612) | | |

---

## Stable/Reference Points — Before Coordinates

| Point name | JAG3D X (Northing) | JAG3D Y (Easting) |
|---|---|---|
| VPW300-A | | |
| VPW300-B | | |

---

## Post-Preview Dynamic Point Coordinates

Record after running **Analysis > CHIOS preview**.  
These must be identical to baseline (preview does not mutate raw coordinates).

| Point name | JAG3D X (Northing) | JAG3D Y (Easting) | Changed from baseline? |
|---|---|---|---|
| VPW300(4,N,589) | | | |
| VPW300(4,N,600) | | | |
| VPW300(4,N,612) | | | |

---

## Post-Writeback Dynamic Point Coordinates

Record after confirming **Analysis > CHIOS writeback**.

| Point name | JAG3D X (Northing) | JAG3D Y (Easting) |
|---|---|---|
| VPW300(4,N,589) | | |
| VPW300(4,N,600) | | |
| VPW300(4,N,612) | | |

---

## Stable/Reference Points — After Coordinates

| Point name | JAG3D X (Northing) | JAG3D Y (Easting) | Unchanged from baseline? |
|---|---|---|---|
| VPW300-A | | | |
| VPW300-B | | | |

---

## Post-Reopen Dynamic Point Coordinates

Record after **File > Save**, close JAG3D, reopen project.  
These must match the post-writeback values exactly.

| Point name | JAG3D X (Northing) | JAG3D Y (Easting) | Matches post-writeback? |
|---|---|---|---|
| VPW300(4,N,589) | | | |
| VPW300(4,N,600) | | | |
| VPW300(4,N,612) | | | |

---

## Screenshots

List each screenshot file captured during validation (include full path or relative path
within the evidence folder):

| Step | File name | Description |
|---|---|---|
| Configuration load dialog | | |
| Post-preview CHIOS result table | | |
| Writeback confirmation dialog | | |
| Post-writeback point coordinates | | |
| Post-reopen point coordinates | | |

---

## Defects Found

List any defects observed during this validation session.
Write "None" if the session passed without incident.

| # | Step | Description | Severity |
|---|---|---|---|
| 1 | | | |

---

## Pass/Fail Decision

| Criterion | Result (PASS / FAIL / N/A) |
|---|---|
| All 25 CHIOS gates passed | |
| Preview does not mutate raw coordinates | |
| CHIOS result table populated correctly | |
| Writeback confirmation dialog shown | |
| Dynamic points written back with correct convention | |
| stable/reference points remain unchanged | |
| Save, close, reopen: coordinates persist | |
| **Overall decision** | |

---

## Operator Signature

I confirm that I executed the steps in `stage10i_manual_validation.md` and that
the evidence recorded above is accurate.

| Field | Value |
|---|---|
| **Name** | |
| **Date** | |
