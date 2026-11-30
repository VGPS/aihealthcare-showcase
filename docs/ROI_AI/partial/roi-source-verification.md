---
title: Verification of Candidate ROI Data Sources
compiled: 2026-11-29
companion_to: roi-pipeline-source-tracking.md, healthcare-ai-roi-2026.md
purpose: Records the result of checking each "unverified candidate" source. Claude Code should merge the registry rows into the source table (Section 2 of the pipeline doc) and apply the corrections in Section 4.
---

# Verification of Candidate Sources

Verified means the source page or documentation was read on 2026-11-29. "Access" notes whether a pipeline can pull it automatically.

## 1. Summary

| ID | Source | Verified | Type | Machine access | Usable for ROI claims? |
|---|---|---|---|---|---|
| P07 | PubMed (NCBI E-utilities) | Yes | Peer-reviewed index | Free API | Yes, for peer-reviewed outcomes; ROI-specific studies are sparse |
| P08 | NEJM AI (via NEJM) | Yes | Peer-reviewed journal | Licensed connector; search returns excerpts | Yes, for rigorous trials and methodology; few direct ROI figures |
| P09 | SEC EDGAR | Yes | Government filings | Free API, 10 req/sec | Yes, for audited vendor and provider financials |
| P10 | KLAS Research | Yes | Industry research | Mostly paywalled; some free | Partly; headline findings via press and free reports |
| P11 | HFMA (with FinThrive, Solventum) | Yes | Industry surveys | Some free PDFs, some gated | Yes, for revenue cycle adoption and ROI |
| P12 | Rock Health | Yes | VC funding research | Public web pages | Funding only, not ROI |
| P13 | Black Book Research | Yes | Survey research | Press releases; reports paid | Low-medium; method is vendor-satisfaction ranking |
| P14 | McKinsey (30 to 60% cost-to-collect) | Not located | Consultancy | n/a | Original not found; treat as secondary only |
| n/a | RSC (Royal Society of Chemistry) | Checked, excluded | Chemistry journals | Connector available | No. Out of scope (chemistry and materials) |

## 2. Details per source

### P07 PubMed (NCBI E-utilities)
- Base URL: `https://eutils.ncbi.nlm.nih.gov/entrez/eutils/`. Covers the Entrez system (38 databases).
- Limits: 3 requests per second without an API key, 10 per second with one. Run large jobs on weekends or 9 PM to 5 AM Eastern.
- Register a `tool` name and developer `email` with NCBI, and send both on every request. Unregistered heavy traffic may be blocked.
- Source: https://www.ncbi.nlm.nih.gov/books/NBK25497/
- Pipeline note: use a narrow query (for example "return on investment" AND "artificial intelligence" with date filters) and store PMIDs as the stable ID.

### P08 NEJM AI (via the NEJM connector)
Search results from NEJM returned three relevant NEJM AI articles. Only search excerpts were read, not full texts, so treat these as pointers to read before extracting claims.
- Ambient AI Scribes in Clinical Practice: A Randomized Trial. Primary outcome was documentation time; compared two vendors against a control; study period Nov 4, 2024 to Jan 3, 2025. https://ai.nejm.org/doi/full/10.1056/AIoa2501000
- Artificial Intelligence as a Return on Investment Multiplier in Health Care. A perspective arguing risk-based targeting of therapies raises realized ROI; includes a worked example (remote patient monitoring cost offset about $60 per patient-year at average risk). It is a modeling argument, not a measured result. https://ai.nejm.org/doi/full/10.1056/AIpc2600139
- The Moment AI Arrived in the Clinic: SAIL 2025 Year in Review. Notes mixed efficiency evidence for AI scribes (one large longitudinal study found no significant documentation-time or revenue-per-visit gain) and calls for frameworks to assess economic impact. https://ai.nejm.org/doi/full/10.1056/AIp2500788
- Takeaway: NEJM supplies rigorous evidence on clinical AI and a useful check on vendor ROI claims. It rarely publishes headline ROI multiples.

### P09 SEC EDGAR
- Free access; data APIs at data.sec.gov (JSON submissions and XBRL).
- Fair access: maximum 10 requests per second across all your machines, and a declared `User-Agent` header with company name and contact email (for example `Company admin@domain.com`). Missing or default user agents can get 403 errors.
- Sources: https://www.sec.gov/edgar/searchedgar/accessing-edgar-data.htm and https://www.sec.gov/about/developer-resources
- Pipeline note: use for audited statements by public vendors and providers (10-K, earnings releases). Customer ROI statements in earnings calls remain management claims.

### P10 KLAS Research
- Report pages are public but data are gated. Provider-organization employees can create a free account; others need a paid plan. https://klasresearch.com/reports
- Relevant reports seen: Healthcare AI Update 2025 (3,370 respondents from 1,742 organizations; a perception report that cites ROI validation as a gating factor, reported by Becker's: https://www.beckershospitalreview.com/healthcare-information-technology/innovation/where-healthcare-is-really-using-ai-in-2025-klas/); ROI Validations series (vendor-focused, for example Suki 2026); and Healthcare IT Investment: AI Moves from Pilot to Production, with Bain & Company (Oct 2025; https://www.healthcaredive.com/news/healthcare-ai-investment-focused-profit-margins-roi-bain-company-klas-research/802531/).
- Caution: ROI Validations reports spotlight vendors chosen for high customer satisfaction, so they are not neutral samples.
- Pipeline note: use free summaries and press coverage; do not scrape gated data.

### P11 HFMA (with FinThrive and Solventum)
Three distinct surveys exist and were being conflated:
1. HFMA and FinThrive, fielded Oct to Nov 2024, 101 organizations: 63% use AI or automation in the revenue cycle; 15% report positive ROI. https://finthrive.com/hubfs/assets/docs/infographics/FinThrive_IG_Untapped-Opportunities-to-Transform-RCM-with-AI-Automation.pdf
2. HFMA and Solventum, fielded May 16 to June 2, 2025, 272 executives. https://www.hfma.org/revenue-cycle/ai-and-automation-in-revenue-cycle-research/
3. HFMA Revenue Cycle of the Future survey, Feb 2026, 95 finance professionals: 27% actively deploying AI at scale across multiple functions, 53% running pilots. https://www.hfma.org/revenue-cycle/the-revenue-cycle-of-the-future-ai-boom-and-workflow-redesigns-accelerate-rev-cycle-transformation/
- HFMA also reproduces the McKinsey 30 to 60% cost-to-collect projection in item 3 (secondary).

### P12 Rock Health
- Quarterly and annual funding reports, public. Examples: H1 2026 digital health funding $7.4B across 244 deals (https://rockhealth.com/insights/h1-2026-funding-and-market-overview-durable-roots-shifting-routes/); Q3 2026 $3.7B across 114 deals, $11.1B year to date (https://rockhealth.com/insights/q3-2026-market-update-crystallizing-fifteen-years-of-digital-health/); 2025 full year $14.2B (https://rockhealth.com/insights/2025-year-end-digital-health-funding-overview-a-tale-of-two-markets/).
- Use for market context only. It does not measure ROI.

### P13 Black Book Research
- Surveyed 1,303 stakeholders (Aug 2024 to Feb 2025) for its "AI in Healthcare Finance: 2025 Market Review". https://blackbookmarketresearch.com/blog/black-book-research-releases-first-industry-wide-evaluation-of-ai-driven-revenue-cycle-management-solutions
- Publishes vendor ranking surveys (for example top AI-powered RCM platforms, survey of over 1,300 leaders, Feb 2026, per Becker's). Press releases are distributed via paid wire services.
- The 27% cost-to-collect reduction and 6% revenue lift attributed to Black Book in the main doc were seen only through a secondary summary. Not confirmed at the Black Book source.

### P14 McKinsey
- The 30 to 60% cost-to-collect reduction and "3 to 5x returns within 24 months" claims appear only in secondary sources (a vendor blog and HFMA). The original McKinsey publication was not located.
- Action: keep as LOW confidence, mark "projection, not measured", and look for the original before reuse.

### RSC (excluded)
The Royal Society of Chemistry connector was available but covers chemistry, materials, and pharmaceutical science, so it was not used for this ROI research. It could matter later only for drug-discovery chemistry.

## 3. Proposed registry rows

```csv
id,name,url,source_type,reliability_tier,cadence,machine_access
P07,PubMed (NCBI E-utilities),https://eutils.ncbi.nlm.nih.gov/entrez/eutils/,peer_reviewed_index,1,continuous,free API (3 rps; 10 with key)
P08,NEJM AI,https://ai.nejm.org/,peer_reviewed_journal,1,continuous,licensed connector
P09,SEC EDGAR,https://data.sec.gov/,government_filings,2,quarterly,free API (10 rps; declared User-Agent)
P10,KLAS Research,https://klasresearch.com/reports,industry_research,3,irregular,mostly gated
P11,HFMA,https://www.hfma.org/,industry_survey,3,irregular,partly free
P12,Rock Health,https://rockhealth.com/,vc_research,4,quarterly,public web (funding context only)
P13,Black Book Research,https://blackbookmarketresearch.com/,survey,4,annual,press releases
```

## 4. Corrections to earlier documents

1. In the main doc, claim C11 attributes "63% use AI, about 27% at scale, about 15% positive ROI" to the 2024 HFMA/FinThrive survey of 101 organizations. Only the 63% and 15% come from that survey. The 27% at-scale figure comes from the separate Feb 2026 HFMA survey of 95 professionals. Split C11 into two claims with different sources, sample sizes, and dates.
2. Do not describe the 15% positive-ROI figure as current. It is from late 2024 data.
3. Black Book (27% and 6%) and McKinsey claims remain secondary; keep them LOW until the originals are located.
4. Use the KLAS and Bain report ("AI Moves from Pilot to Production") as the origin for the "3.0x to 3.9x common hurdle" statement currently sourced through a vendor blog (S08), and locate the report to confirm the figure.
