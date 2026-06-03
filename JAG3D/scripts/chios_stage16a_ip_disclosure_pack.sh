#!/usr/bin/env bash
# CHIOS Stage 16A IP disclosure pack helper.
#
# Prints:
#   - current branch and commit
#   - tags at HEAD
#   - full gate command
#   - IP invention disclosure report path
#   - code feature summary path
#   - disclosure evidence index path
#   - attorney questions checklist path
#   - Stage 15A audit path
#   - Stage 15B reconciliation path
#   - Stage 15C numerical validation path
#   - Stage 15D demo guide path
#   - Stage 15E release README path
#   - statement that this is not legal advice
#   - statement that attorney review is required before public disclosure or filing
set -eu

SCRIPT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
JAG3D_DIR=$(CDPATH= cd -- "$SCRIPT_DIR/.." && pwd)
ROOT_DIR=$(CDPATH= cd -- "$JAG3D_DIR/.." && pwd)

cd "$ROOT_DIR"

IP_DIR=org/applied_geodesy/adjustment/network/chios/ip
RES_DIR=JAG3D/resources/org/applied_geodesy/adjustment/network/chios

echo "==========================================="
echo "  CHIOS STAGE 16A IP DISCLOSURE PACK"
echo "==========================================="
echo ""

echo "--- Git state ---"
echo "Branch : $(git rev-parse --abbrev-ref HEAD 2>/dev/null || echo '(unknown)')"
echo "Commit : $(git rev-parse HEAD 2>/dev/null || echo '(unknown)')"
TAGS=$(git tag --points-at HEAD 2>/dev/null || true)
if [ -z "$TAGS" ]; then
    echo "Tags   : (none at HEAD)"
else
    echo "Tags   : $TAGS"
fi
echo ""

echo "--- Gate command ---"
echo "  bash JAG3D/scripts/run_chios_stage16a_all_gates.sh"
echo "  Expected: ALL 49 CHIOS GATES PASSED"
echo ""

echo "--- IP invention disclosure report ---"
echo "  Resource path : ${IP_DIR}/STAGE16A_CHIOS_INVENTION_DISCLOSURE.md"
echo "  File path     : ${RES_DIR}/ip/STAGE16A_CHIOS_INVENTION_DISCLOSURE.md"
echo ""

echo "--- Code feature summary ---"
echo "  Resource path : ${IP_DIR}/STAGE16A_CODE_FEATURE_SUMMARY.md"
echo "  File path     : ${RES_DIR}/ip/STAGE16A_CODE_FEATURE_SUMMARY.md"
echo ""

echo "--- Disclosure evidence index ---"
echo "  Resource path : ${IP_DIR}/STAGE16A_DISCLOSURE_EVIDENCE_INDEX.md"
echo "  File path     : ${RES_DIR}/ip/STAGE16A_DISCLOSURE_EVIDENCE_INDEX.md"
echo ""

echo "--- Attorney questions checklist ---"
echo "  Resource path : ${IP_DIR}/STAGE16A_PATENT_ATTORNEY_QUESTIONS.md"
echo "  File path     : ${RES_DIR}/ip/STAGE16A_PATENT_ATTORNEY_QUESTIONS.md"
echo ""

echo "--- Stage 15A audit ---"
echo "  File path     : ${RES_DIR}/audit/STAGE15A_TECHNICAL_AUDIT.md"
echo ""

echo "--- Stage 15B Panos reconciliation ---"
echo "  File path     : ${RES_DIR}/audit/STAGE15B_PANOS_THEORY_RECONCILIATION.md"
echo "  Checklist     : ${RES_DIR}/audit/STAGE15B_PANOS_REVIEW_CHECKLIST.md"
echo ""

echo "--- Stage 15C numerical validation ---"
echo "  File path     : ${RES_DIR}/audit/STAGE15C_NUMERICAL_VALIDATION.md"
echo ""

echo "--- Stage 15D demo guide ---"
echo "  File path     : ${RES_DIR}/demo/STAGE15D_CHIOS_DEMO_GUIDE.md"
echo ""

echo "--- Stage 15E release README ---"
echo "  File path     : ${RES_DIR}/release/STAGE15E_RELEASE_README.md"
echo ""

echo "--- VPW300 artefacts ---"
echo "  Config path   : ${RES_DIR}/VPW300_chios_config.chios"
echo "  Fixture path  : ${RES_DIR}/vpw300_fixture.csv"
echo ""

echo "--- Legal notice ---"
echo "  THIS IS NOT LEGAL ADVICE."
echo "  This pack is an internal invention disclosure for attorney review only."
echo "  It is not a patent filing and makes no legal conclusions about"
echo "  patentability, ownership, novelty, or freedom to operate."
echo ""
echo "  ATTORNEY REVIEW IS REQUIRED BEFORE ANY PUBLIC DISCLOSURE OR FILING DECISION."
echo ""

echo "==========================================="
echo "  END OF CHIOS STAGE 16A IP DISCLOSURE PACK"
echo "==========================================="
