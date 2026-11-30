---
title: Claim Extraction, NEJM AI Ambient AI Scribe Randomized Trial
compiled: 2026-11-29
companion_to: healthcare-ai-roi-2026.md
purpose: Peer-reviewed, independent-tier evidence for the ROI doc. Claude Code should merge as a new source (suggested ID P08a or S19) and add the claims below to the claim store.
---

# NEJM AI: Ambient AI Scribes in Clinical Practice: A Randomized Trial

- Authors: Paul J Lukac, William Turner, Sitaram Vangala, Aaron T Chin, Joshua Khalili, Ya-Chen Tina Shih, Catherine Sarkisian, Eric M Cheng, John N Mafi
- Published: 2025-11-26 in NEJM AI (DOI 10.1056/AIoa2501000)
- URL: https://ai.nejm.org/doi/full/10.1056/AIoa2501000
- Source tier: peer-reviewed randomized trial (highest evidence tier in the registry)
- Read from the full text page (not paywalled). Figures below are from that page as extracted; verify against the PDF before quoting externally.

## 1. Why it matters for ROI

The trial measures time and wellbeing, not money. It reports **no cost, savings, or other financial findings**. It therefore does not support a dollar ROI claim for ambient scribes. It does give rigorous evidence on the operational benefit (documentation time) that vendor ROI claims rely on.

## 2. Study design

| Item | Value |
|---|---|
| Design | Parallel, three-group pragmatic randomized clinical trial |
| Period | Nov 4, 2024 to Jan 3, 2025 |
| Participants | 238 outpatient physicians, 14 specialties |
| Randomization | 1:1:1, covariate-constrained (time-in-note, baseline burnout, clinic days per week) |
| Arms | Microsoft DAX Copilot, Nabla, usual-care control |
| Visit use | DAX used in 33.5% of 24,696 visits; Nabla in 29.5% of 23,653 visits |

## 3. Claims (proposed claim records)

| ID | Claim | Value | Conf. | Notes |
|---|---|---|---|---|
| C40 | Nabla reduced physician writing time-in-note versus control | -9.5% (95% CI -17.2% to -1.8%, p=0.02) | HIGH | Primary outcome (log writing time-in-note) |
| C41 | DAX showed no significant change in time-in-note versus control | -1.7% (95% CI -9.4% to +5.9%, p=0.66) | HIGH | Primary outcome |
| C42 | Total Mini-Z 2.0 score (10 to 50 scale; higher is better) improved with both scribes | DAX +2.83 (+1.28 to +4.37); Nabla +2.69 (+1.14 to +4.23) | HIGH | Secondary; needs larger confirmation |
| C43 | Physician task load (0 to 400; lower is better) | DAX -39.9 (-71.9 to -7.9); Nabla -31.7 (-63.8 to +0.4, not significant) | HIGH | Secondary |
| C44 | Work exhaustion (PFI-WE, 0 to 4; lower is better) | DAX reported as 0.32 (CI -0.55 to -0.08); Nabla -0.23 (-0.46 to +0.01, not significant) | MED | See data-quality flag below |
| C45 | Clinically significant inaccuracies occur "occasionally" (5-point Likert) | DAX 2.7 (2.4 to 3.0); Nabla 2.8 (2.6 to 3.0) | HIGH | Authors: occasional inaccuracies require ongoing vigilance |
| C46 | One grade 1 (mild) adverse event reported | 1 | HIGH | |
| C47 | No cost, savings, or financial outcomes reported | n/a | HIGH | Do not cite this trial for dollar ROI |

Data-quality flag (C44): the page lists the DAX PFI-WE estimate as +0.32 while its confidence interval (-0.55 to -0.08) is entirely negative. This is most likely a sign error in the extracted text (the estimate is probably -0.32). Store as MED confidence and confirm against the PDF.

## 4. Limitations and interpretation

- Only one vendor (Nabla) showed a significant time-in-note reduction; the DAX result was not significant. Do not generalize "ambient scribes cut documentation time" to all vendors.
- The authors say the burnout, task load, and exhaustion findings need confirmation in larger, multicenter trials.
- Scribes were used in about 30 to 34% of visits, so effects reflect partial use.
- The page does not provide a full limitations section; check the PDF.
- Relevance to the ROI doc: this is independent evidence that supports the Peterson Health Technology Institute finding that scribes reduce burnout while financial return is unclear, and it is consistent with the NEJM AI SAIL 2025 review noting mixed efficiency evidence.

## 5. Suggested record shape

```json
{
  "claim_id": "C40",
  "statement": "Nabla ambient scribe reduced physician writing time-in-note vs control",
  "metric": "time_in_note_change_pct",
  "value": -9.5,
  "ci_95": [-17.2, -1.8],
  "p_value": 0.02,
  "unit": "percent",
  "measurement_type": "realized",
  "segment": "provider",
  "use_case": "clinical_documentation",
  "sample_size": 238,
  "period": "2024-11-04/2025-01-03",
  "self_reported": false,
  "confidence": "HIGH",
  "source_url": "https://ai.nejm.org/doi/full/10.1056/AIoa2501000"
}
```

Note: primary time-in-note is system-measured (EHR audit data); the secondary wellbeing outcomes are physician survey responses.
