#!/usr/bin/env bash
# CHIOS Stage 10H - manual GUI validation checklist.
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
ROOT_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/../.." && pwd)
LAUNCH_SCRIPT="$ROOT_DIR/JAG3D/scripts/run_chios_stage10h_jag3d_gui.sh"
SAMPLE_CONFIG="${TMPDIR:-/tmp}/chios-stage10h-vpw300-config.chios"

cat > "$SAMPLE_CONFIG" <<'EOF'
CHIOS_PROJECT_CONFIG_V1
alignments=1
ALIGNMENT
name=VPW300
malSlope=-1.5326389678759692
intercept=703835.6769979534
fixedPierNum=0.0
expansionGap=1.0
END_ALIGNMENT
END_CHIOS_PROJECT_CONFIG
EOF

cat <<EOF
CHIOS Stage 10H manual GUI validation

Launch command:
  $LAUNCH_SCRIPT

Sample explicit CHIOS configuration written to:
  $SAMPLE_CONFIG

Operator steps:
  1. Start JAG3D with the launch command above.
  2. Open a JAG3D project containing VPW300 CHIOS dynamic points, for example point names VPW300(4,N,589), VPW300(4,N,600), and VPW300(4,N,612).
  3. Record the current raw point coordinates for:
     - dynamic CHIOS points: JAG3D X is Northing, JAG3D Y is Easting;
     - stable/reference points used by the network;
     - ordinary non-CHIOS direction and distance observations.
  4. In the menu bar, choose Analysis > Load CHIOS configuration.
  5. Select this file:
     $SAMPLE_CONFIG
  6. Expected result: an information dialog says the CHIOS project configuration loaded and lists alignment VPW300.
  7. In the menu bar, choose Analysis > CHIOS preview.
  8. Expected result: preview succeeds, the CHIOS result table is populated, and no raw point coordinates have changed yet.
  9. Inspect the CHIOS result table and verify each dynamic point shows adjusted Easting and derived Northing values.
  10. In the menu bar, choose Analysis > CHIOS writeback.
  11. Expected result: a confirmation dialog asks to write adjusted CHIOS coordinates.
  12. Confirm the writeback.
  13. Verify every written dynamic CHIOS point preserves the convention:
      - JAG3D X equals the displayed derived Northing;
      - JAG3D Y equals the displayed adjusted Easting.
  14. Verify stable/reference points retain their pre-writeback coordinates.
  15. Verify ordinary non-CHIOS observations retain their pre-writeback values and standard deviations.
  16. Close the project without saving if this was only a validation run.
EOF
