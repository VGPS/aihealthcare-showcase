---
title: Claim Records, NEJM AI and NEJM Catalyst Findings on Healthcare AI Returns
compiled: 2026-11-29
companion_to: healthcare-ai-roi-2026.md, roi-nejm-ai-ambient-scribe-trial.md
purpose: Independent, peer-reviewed counterweight to survey and vendor ROI figures. Claude Code should merge these records into the claim store and reconcile IDs with existing claims.
read_depth: Abstracts and search excerpts only, except the Lukac trial (full text, see its own file). Verify against full articles before external quoting.
---

# NEJM AI Findings on Healthcare AI Returns

## 1. Summary

The NEJM evidence mostly does not support a clear financial return for AI documentation tools yet. It shows burnout benefits, modest or mixed time savings, and a cost risk from clinical LLMs. Use it as the independent tier against the 3x to 4x survey and vendor figures.

## 2. Claim records

Evidence types: `rct` randomized trial, `observational`, `modeling`, `perspective` (argument, not data), `editorial`.
All results are measured (not self-reported surveys of ROI), except where the outcome itself is a clinician survey scale, noted below.

| ID | Claim | Value | Type | Conf. | Source |
|---|---|---|---|---|---|
| C50 | Ambient AI reduced work exhaustion/interpersonal disengagement (stepped-wedge RCT, 66 practitioners, 24 weeks, two US states) | -0.44 points on a 5-point scale (95% CI -0.62 to -0.25; p<0.001). Outcome is a clinician survey scale. | rct | HIGH | N01 |
| C51 | Same trial: professional fulfillment change | +0.14 points (95% CI 0.004 to 0.28; p=0.04), reported by the authors as not a significant increase | rct | MED | N01 |
| C52 | Same trial: time on notes decreased | -0.36 hours per day (95% CI -0.55 to -0.17) | rct | HIGH | N01 |
| C53 | Same trial: documentation time fell without compromising diagnosis, billing compliance, or note quality (per authors) | qualitative | rct | HIGH | N01 |
| C54 | In the best case (high patient consent and physician uptake) AI scribing saved about 22 minutes per day, comparable to virtual human scribes (secondary analysis, per editorial) | ~22 min/day | rct (secondary) | MED | N02 |
| C55 | In the more typical case (Lukac trial) scribes saved less than one minute per visit, consistent with prior observational studies (per editorial) | <1 min/visit | rct | MED | N02 |
| C56 | A longitudinal study of DAX found no statistically significant change in primary electronic health record and financial metrics; exploratory results suggested small documentation-hour decreases with high usage (means ratio 0.93, 95% CI 0.88 to 0.98), with low-volume clinicians (0.91, 0.83 to 0.99), and with family medicine clinicians (0.91, 0.85 to 0.98). Authors conclude the tool did not make clinicians as a group more efficient. | MR 0.91 to 0.93 (exploratory) | observational | HIGH (abstract) | N03 |
| C57 | Across 24 AI systems and 200 deidentified outpatient and ED notes, AI-suggested care cost more than physicians' documented care: 20 general-purpose systems averaged $314 per visit vs $97 (difference $216, 95% CI $177 to $257; p<0.001; 3.2x), mainly from suggesting tests the physician had not ordered. Based on text notes, not live care. | $314 vs $97 per visit | modeling | HIGH (abstract) | N04 |
| C58 | NEJM AI perspective: near-term AI effects on total US health spending will be incremental and depend on policy and management choices | n/a | perspective | LOW (argument) | N05 |
| C59 | NEJM AI policy corner: predictive AI can multiply therapy value through risk-based targeting. Worked example: remote monitoring offset about $60 per patient-year at average ED risk, below breakeven for most programs. Modeling argument, not measured. | ~$60/patient-year | modeling | LOW | N06 |
| C60 | NEJM AI policy corner: payment barriers (procedure code adoption, integration overhead, pricing misaligned with AI cost structure) block deployment of workload-reducing AI | n/a | perspective | LOW (argument) | N07 |
| C61 | Jefferson Health enterprise ambient scribe rollout (NEJM Catalyst; 5,234 provisioned clinicians, 1,802 active, >283,000 ambulatory encounters): 84% mean effort reduction for history-of-present-illness and assessment-and-plan sections; after-hours documentation down 8.9% and 16.6% across two cohorts; time in notes per appointment down 10.5% and 17.3%; time to chart closure down 25.3% and 39.3%. Observational, single system. | see left | observational | MED | N08 |
| C62 | NEJM AI editorial: AI scribes "are not productivity tools (yet)"; implementing them is a large investment raising ROI questions | n/a | editorial | MED | N02 |

Data notes:
- C51: the source lists p=0.04 with a confidence interval whose lower bound is 0.004, yet calls the result nonsignificant. Treat as borderline and check the full article.
- C56 and C57 come from abstracts only.
- C61 is an NEJM Catalyst case report, a lower evidence tier than NEJM AI trials, and may involve organizational self-reporting.

## 3. Source registry additions

| ID | Source | URL |
|---|---|---|
| N01 | Afshar et al., A Pragmatic Randomized Controlled Trial of Ambient AI to Improve Health Practitioner Well-Being, NEJM AI 2025;2(12) | https://ai.nejm.org/doi/abs/10.1056/AIoa2500945 |
| N02 | Editorial, AI Scribes Are Not Productivity Tools (Yet), NEJM AI | https://ai.nejm.org/doi/full/10.1056/AIe2501051 |
| N03 | Does AI-Powered Clinical Documentation Enhance Clinician Efficiency? A Longitudinal Study, NEJM AI | https://ai.nejm.org/doi/full/10.1056/AIoa2400659 |
| N04 | Aran et al., Comparative Cost of Care Recommended by Large Language Models versus Treating Physicians, NEJM AI | https://ai.nejm.org/doi/full/10.1056/AIoa2600537 |
| N05 | Blumenthal and Rosenthal, How the Impact of AI on Health Care Costs Will Be Shaped by Policy and Management Choices, NEJM AI 2026;3(8) | https://ai.nejm.org/browse/ai-article-category/perspective |
| N06 | Ketcham, Artificial Intelligence as a Return on Investment Multiplier in Health Care, NEJM AI 2026;3(6) | https://ai.nejm.org/doi/full/10.1056/AIpc2600139 |
| N07 | Catalyzing Health AI by Fixing Payment Systems, NEJM AI 2025;2(12) | https://ai.nejm.org/doi/full/10.1056/AIpc2500871 |
| N08 | Ambient AI as a Tool for Returning Time to Care, NEJM Catalyst | https://catalyst.nejm.org/doi/full/10.1056/CAT.26.0269 |
| N09 | Lukac et al., Ambient AI Scribes in Clinical Practice: A Randomized Trial (see roi-nejm-ai-ambient-scribe-trial.md, claims C40 to C47) | https://ai.nejm.org/doi/full/10.1056/AIoa2501000 |

## 4. Implications for the app

1. Show NEJM-sourced claims in an "independent evidence" tier, separate from self-reported survey ROI.
2. Display the gap explicitly: surveys report about 3x to 4x realized ROI, while randomized evidence shows burnout benefits and small or vendor-specific time savings with no financial effect measured.
3. Flag clinical LLM use cases with a cost-risk note (C57): added testing can raise cost rather than lower it.
4. When ingesting claims, store evidence_type so that perspective and modeling records are never displayed as measured results.
5. Search NEJM AI on a schedule (monthly) for new trials and economic evaluations; no source-tier claim should be added without reading the full abstract at minimum.

## 5. Proposed record shape additions

```json
{
  "claim_id": "C52",
  "evidence_type": "rct",
  "metric": "note_time_change_hours_per_day",
  "value": -0.36,
  "ci_95": [-0.55, -0.17],
  "sample_size": 66,
  "period": "24 weeks",
  "self_reported": false,
  "confidence": "HIGH",
  "source_id": "N01"
}
```
