-- Seed the AI Healthcare topic.
-- WHERE NOT EXISTS guard prevents duplicate insertion on context restarts.
INSERT INTO topics (id, name, slug, prompt_context, tone, active)
SELECT 1,
       'AI Healthcare',
       'ai-healthcare',
       'Focus on clinical AI, FDA approvals, and healthcare interoperability.',
       'Professional and concise',
       true
WHERE NOT EXISTS (SELECT 1 FROM topics WHERE id = 1);

-- Seed default prompt variants for evaluation testing.
-- V1: concise style (baseline) — mirrors the production summarize-articles.txt template.
INSERT INTO prompt_variants (variant_id, name, template_text, description, created_at)
SELECT 'summarize-v1-concise',
       'Concise Baseline',
       'You are an expert medical and technology journalist writing a weekly AI-in-Healthcare newsletter.

Tone instruction: {toneInstruction}
Topic: {topic}

Below are {articleCount} article(s). Summarize them into a single concise newsletter section (2-4 sentences).

--- ARTICLES ---
{articles}
--- END ARTICLES ---

Respond in EXACTLY this format:
HEADLINE: <one punchy sentence>
SUMMARY: <2-4 sentences, cite specific findings>
SECTION_TYPE: <WHAT_SHIPPED | ARCHITECTURE_NOTE | FAILURE_MODE | POLICY_WATCH | TOOL_PICK>',
       'Baseline concise prompt — short summaries for quick scanning',
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM prompt_variants WHERE variant_id = 'summarize-v1-concise');

-- V2: detailed style — longer summaries with more context and attribution.
INSERT INTO prompt_variants (variant_id, name, template_text, description, created_at)
SELECT 'summarize-v2-detailed',
       'Detailed Analysis',
       'You are an expert medical and technology journalist writing a weekly AI-in-Healthcare newsletter.

Tone instruction: {toneInstruction}
Topic: {topic}

Below are {articleCount} article(s). Provide a comprehensive newsletter section with detailed analysis (4-8 sentences). Include specific data points, author attributions, and implications for practitioners.

--- ARTICLES ---
{articles}
--- END ARTICLES ---

Respond in EXACTLY this format:
HEADLINE: <one punchy sentence summarising the key development>
SUMMARY: <4-8 sentences with data points, attributions, and practitioner implications>
SECTION_TYPE: <WHAT_SHIPPED | ARCHITECTURE_NOTE | FAILURE_MODE | POLICY_WATCH | TOOL_PICK>',
       'Detailed prompt — longer summaries with data points and practitioner implications',
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM prompt_variants WHERE variant_id = 'summarize-v2-detailed');

-- ---------------------------------------------------------------------------
-- Search engine harvest prompts (Slice 6 — Prompt Refactoring)
-- GooglePrompt: broad discovery query for finding sources across categories.
-- PerplexityPrompt: deep-research query that demands extracted page content.
-- ---------------------------------------------------------------------------
INSERT INTO search_prompts (engine, name, template_text, description, active)
SELECT 'GOOGLE',
       'Google Broad Discovery',
       'Search for the most recent and relevant content about AI in Healthcare on the topic: {topic}.

Prioritize these source types (in order):
  1. Peer-reviewed papers and clinical studies
  2. FDA, CMS, WHO, and government regulatory announcements
  3. Hospital and health-system publications
  4. Company press releases (Google for Health, Claude for Healthcare, OpenAI for Healthcare, Microsoft for Healthcare, Perplexity Health, Amazon Health, Epic Systems)
  5. Conference proceedings and technical reports
  6. GitHub repositories for open-source healthcare AI tools (include README link)
  7. Hugging Face models tagged for medical, clinical, or biomedical use (include model card link)

For each result return:
  - Title
  - Source name and type
  - Date published
  - URL

Group results into: Clinical AI | Regulatory/Policy | Market/News | Technical/Programming
Exclude generic blog posts and social media unless uniquely authoritative.',
       'Broad discovery query — finds titles, source types, dates, and URLs across four content categories. Designed for use with Google Custom Search or Serper API.',
       true
WHERE NOT EXISTS (SELECT 1 FROM search_prompts WHERE engine = 'GOOGLE');

INSERT INTO search_prompts (engine, name, template_text, description, active)
SELECT 'PERPLEXITY',
       'Perplexity Deep Research',
       'You are my research assistant for an AI in Healthcare newsletter.
Find the most substantive, current, and credible web sources on this topic: {topic}.

Do not return only links or generic search results.
For each result, either:
  - Open the page and extract the relevant content, or
  - If the page cannot be opened, clearly say so and give only the link.

Prioritize primary sources first: peer-reviewed papers, hospital/health-system publications,
government or regulator sites, clinical organizations, company press releases, and conference
proceedings.

Also include:
  - Programming-related content: open-source healthcare AI projects with GitHub repo links,
    README summaries, and tool descriptions.
  - Company summaries: Google for Health (MedGemma, Health AI), Claude for Healthcare,
    OpenAI for Healthcare, Microsoft for Healthcare, Perplexity Health, Amazon Health, and Epic Systems (Healthcare Intelligence, AI-embedded EHR) current healthcare offerings.
  - Hugging Face healthcare LLMs: models tagged for medical-QA, radiology, EHR, or
    clinical NLP — with model card links and brief descriptions.

For each source return:
  - Title
  - Source type (academic | regulatory | company | open-source | huggingface)
  - Date published
  - Why it matters for AI in healthcare
  - 3 to 5 bullet points of substantive findings
  - Direct quotes only when essential and kept brief
  - URL

Also provide:
  - A 3-sentence synthesis of the main trend across all sources
  - Any disagreements or uncertainty across sources
  - A confidence rating for the overall quality of evidence (High / Medium / Low)

Group results into: Clinical AI | Regulatory/Policy | Market/News | Technical/Programming

Prefer results whose page content can be opened and extracted. If a result is only a link,
treat it as lower priority unless it is highly authoritative.',
       'Deep-research query — demands extracted page content with per-source bullet points, citations, synthesis, and confidence rating. Designed for the Perplexity Agent API.',
       true
WHERE NOT EXISTS (SELECT 1 FROM search_prompts WHERE engine = 'PERPLEXITY');

-- V3: accessible style — plain language for non-specialist readers.
INSERT INTO prompt_variants (variant_id, name, template_text, description, created_at)
SELECT 'summarize-v3-accessible',
       'Plain Language',
       'You are a health technology writer making AI-in-Healthcare news accessible to a general audience.

Tone instruction: {toneInstruction}
Topic: {topic}

Below are {articleCount} article(s). Summarize them in plain language that a non-specialist can understand. Avoid jargon. Explain why this matters to patients and healthcare workers.

--- ARTICLES ---
{articles}
--- END ARTICLES ---

Respond in EXACTLY this format:
HEADLINE: <one clear sentence a non-specialist can understand>
SUMMARY: <3-5 sentences in plain language, explain relevance to patients and clinicians>
SECTION_TYPE: <WHAT_SHIPPED | ARCHITECTURE_NOTE | FAILURE_MODE | POLICY_WATCH | TOOL_PICK>',
       'Plain-language prompt — accessible to non-specialist readers',
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM prompt_variants WHERE variant_id = 'summarize-v3-accessible');

-- ---------------------------------------------------------------------------
-- Seed newsletter subscribers for local development and testing.
-- ---------------------------------------------------------------------------
INSERT INTO subscribers (email, name, active, subscribed_at, tier, unsubscribe_token)
SELECT 'wgblackmonall@gmail.com', 'Bill Blackmon', true, CURRENT_TIMESTAMP, 'ENTERPRISE',
       'a1b2c3d4-e5f6-7890-abcd-ef1234567890'
WHERE NOT EXISTS (SELECT 1 FROM subscribers WHERE email = 'wgblackmonall@gmail.com');

INSERT INTO subscribers (email, name, active, subscribed_at, tier, unsubscribe_token)
SELECT 'dshihtzu@gmail.com', 'D Shihtzu', true, CURRENT_TIMESTAMP, 'SUBSCRIBER',
       'f9e8d7c6-b5a4-3210-fedc-ba9876543210'
WHERE NOT EXISTS (SELECT 1 FROM subscribers WHERE email = 'dshihtzu@gmail.com');

INSERT INTO subscribers (email, name, active, subscribed_at, tier, unsubscribe_token)
SELECT 'demo@gmail.com', 'Demo User', true, CURRENT_TIMESTAMP, 'SUBSCRIBER',
       'ddddd000-1111-2222-3333-444444444444'
WHERE NOT EXISTS (SELECT 1 FROM subscribers WHERE email = 'demo@gmail.com');

INSERT INTO subscribers (email, name, active, subscribed_at, tier, unsubscribe_token)
SELECT 'wku@gmail.com', 'WKU Tester', true, CURRENT_TIMESTAMP, 'SUBSCRIBER',
       'eeeee000-aaaa-bbbb-cccc-dddddddddddd'
WHERE NOT EXISTS (SELECT 1 FROM subscribers WHERE email = 'wku@gmail.com');

-- ---------------------------------------------------------------------------
-- Seed application users for local development and testing (Slice 29).
-- Hashes generated with BCrypt (cost factor 10).
-- ---------------------------------------------------------------------------
INSERT INTO app_users (email, password_hash, display_name, role, enabled, tier)
SELECT 'demo@gmail.com',
       '$2b$10$jEQkdOFoE4afcbjkMm2DY.8b.RSpLYZdE6qHYPGSAB1SWP3aV1v7e',
       'Demo User', 'USER', true, 'DEMO'
WHERE NOT EXISTS (SELECT 1 FROM app_users WHERE email = 'demo@gmail.com');

INSERT INTO app_users (email, password_hash, display_name, role, enabled, tier)
SELECT 'wgblackmonall@gmail.com',
       '$2b$10$nTtFY0TV/cB8/K0W5mEj2.YMg.EQhOrX.vBHAv0FkxYJtXx5g/fNa',
       'Bill Blackmon', 'ADMIN', true, 'ENTERPRISE'
WHERE NOT EXISTS (SELECT 1 FROM app_users WHERE email = 'wgblackmonall@gmail.com');

-- Tester account — QA testing, USER role only (wgblackmonall@gmail.com is the sole ADMIN)
INSERT INTO app_users (email, password_hash, display_name, role, enabled, tier)
SELECT 'wku@gmail.com',
       '$2b$10$j4xZ61UCdUQE4clOJKhOX.tbA6pY/7SqVwyZj1P/o4VW2XrEQKwTW',
       'WKU Tester', 'USER', true, 'SUBSCRIBER'
WHERE NOT EXISTS (SELECT 1 FROM app_users WHERE email = 'wku@gmail.com');

-- Robert Blackmon — USER role only (wgblackmonall@gmail.com is the sole ADMIN)
INSERT INTO app_users (email, password_hash, display_name, role, enabled, tier)
SELECT 'robertblackmon@gmail.com',
       '$2b$10$Z29vdt3HXJrUVDxjXoMqL./AsgaWWP0GUk4U/f/iQEfElZBpGYk/i',
       'Robert Blackmon', 'USER', true, 'SUBSCRIBER'
WHERE NOT EXISTS (SELECT 1 FROM app_users WHERE email = 'robertblackmon@gmail.com');

-- Enterprise test user — ENTERPRISE tier for QA
INSERT INTO app_users (email, password_hash, display_name, role, enabled, tier)
SELECT 'enterprise@test.com',
       '$2a$10$e382iCnQT8GJWFpwiW9ANuSEgNUNuKb5vHtm6zPMU5K87xe9Cqf56',
       'Enterprise Tester', 'USER', true, 'ENTERPRISE'
WHERE NOT EXISTS (SELECT 1 FROM app_users WHERE email = 'enterprise@test.com');

-- Ensure all ADMIN-role users have ENTERPRISE tier in both tables.
-- Safe to re-run on any deployment.
INSERT INTO subscribers (email, active, name, subscribed_at, tier, unsubscribe_token)
SELECT u.email, true, u.display_name, NOW(), 'ENTERPRISE', gen_random_uuid()::text
FROM app_users u
WHERE u.role = 'ADMIN'
ON CONFLICT (email) DO UPDATE SET tier = 'ENTERPRISE';

UPDATE app_users SET tier = 'ENTERPRISE' WHERE role = 'ADMIN';

-- ---------------------------------------------------------------------------
-- Fix company_relationships: replace UUID evidence_article_ids with actual
-- article URLs by joining back to news_articles table.
-- ---------------------------------------------------------------------------
UPDATE company_relationships cr
SET evidence_article_id = (
    SELECT CAST(na.url AS VARCHAR(500))
    FROM news_articles na
    WHERE na.article_id = cr.evidence_article_id
)
WHERE EXISTS (
    SELECT 1 FROM news_articles na WHERE na.article_id = cr.evidence_article_id
)
AND cr.evidence_article_id NOT LIKE 'http%';

-- ---------------------------------------------------------------------------
-- Fix company_relationships: replace concatenated fragment summaries with
-- the actual article title by joining on evidence URL.
-- ---------------------------------------------------------------------------
UPDATE company_relationships cr
SET summary = (
    SELECT na.title
    FROM news_articles na
    WHERE CAST(na.url AS VARCHAR(2048)) = cr.evidence_article_id
)
WHERE EXISTS (
    SELECT 1 FROM news_articles na
    WHERE CAST(na.url AS VARCHAR(2048)) = cr.evidence_article_id
);

-- ---------------------------------------------------------------------------
-- CI-32: AI Accountability Tracker seed data
-- 15 largest U.S. health systems, enforcement actions, and AI deployments
-- Source: health-systems-ai-accountability.pplx.md research dossier
-- ---------------------------------------------------------------------------

INSERT INTO health_systems (id, canonical_name, aliases_pipe, hq_state, system_type) VALUES
('kaiser',               'Kaiser Permanente',          'Kaiser Foundation Hospitals|Permanente Medical Groups',                         'CA', 'NONPROFIT'),
('hca',                  'HCA Healthcare',             'Hospital Corporation of America|HCA Inc.',                                      'TN', 'FOR_PROFIT'),
('commonspirit',         'CommonSpirit Health',        'Dignity Health|Catholic Health Initiatives',                                    'IL', 'NONPROFIT'),
('advocate',             'Advocate Health',            'Advocate Aurora Health|Aurora Health Care',                                     'NC', 'NONPROFIT'),
('upmc',                 'UPMC',                       'University of Pittsburgh Medical Center',                                       'PA', 'NONPROFIT'),
('providence',           'Providence',                 'Providence Health & Services|Swedish Health Services',                          'WA', 'NONPROFIT'),
('uc-health',            'UC Health',                  'UCSF Health|UCLA Health|UC San Diego Health|UC Davis Health',                   'CA', 'ACADEMIC'),
('trinity',              'Trinity Health',             'Mercy Health|Holy Cross Health',                                               'MI', 'NONPROFIT'),
('ascension',            'Ascension',                  'Ascension Health|Ascension Michigan',                                          'TX', 'NONPROFIT'),
('adventhealth',         'AdventHealth',               'Adventist Health System',                                                      'FL', 'NONPROFIT'),
('mass-general-brigham', 'Mass General Brigham',       'Partners HealthCare|Massachusetts General Hospital|Mass Eye and Ear',          'MA', 'NONPROFIT'),
('northwell',            'Northwell Health',           'North Shore-Long Island Jewish Health System',                                 'NY', 'NONPROFIT'),
('mayo',                 'Mayo Clinic',                'Mayo Foundation for Medical Education and Research',                           'MN', 'NONPROFIT'),
('tenet',                'Tenet Healthcare',           'Tenet Health|Detroit Medical Center|Clinica de la Mama',                       'TX', 'FOR_PROFIT'),
('ut-health',            'UT Health System',           'UT Southwestern Medical Center|MD Anderson Cancer Center|UT Health San Antonio','TX', 'ACADEMIC'),
('unitedhealth',         'UnitedHealth Group',         'UnitedHealthcare|Optum|Change Healthcare|UHG|Optum Rx',                       'MN', 'FOR_PROFIT_PAYER'),
('cigna',                'The Cigna Group',            'Cigna Healthcare|Cigna|eviCore|Express Scripts',                              'CT', 'FOR_PROFIT_PAYER'),
('aetna',                'Aetna',                      'Aetna Inc.|CVS Health|Aetna Life Insurance Company',                         'CT', 'FOR_PROFIT_PAYER')
ON CONFLICT (id) DO NOTHING;

INSERT INTO enforcement_actions
    (id, health_system_id, entity_name_at_time, agency, theory, amount_usd, settlement_date, description, source_url)
VALUES
('ea-kaiser-2026',     'kaiser',              'Kaiser Foundation Health Plan',           'DOJ',      'FALSE_CLAIMS_ACT',    556000000, '2026-01-01',
 'Medicare Advantage risk-score inflation (upcoding) — largest MA risk-code FCA settlement on record',
 'https://www.justice.gov/opa/pr/kaiser-permanente-affiliates-pay-556m-resolve-false-claims-act-allegations'),
('ea-hca-2003',        'hca',                 'HCA Inc.',                                'DOJ',      'FALSE_CLAIMS_ACT',     16500000, '2003-01-01',
 'Stark Law violations — improper physician compensation at Parkridge Health System',
 'https://www.justice.gov/archives/opa/pr/hospital-chain-hca-inc-pays-165-million-settle-false-claims-act-allegations-regarding'),
('ea-commonspirit',    'commonspirit',        'Dignity Health',                          'DOJ',      'FALSE_CLAIMS_ACT',     37000000, '2014-01-01',
 'Medically unnecessary kyphoplasty procedures (predecessor entity Dignity Health)',
 'https://www.justice.gov/archives/opa/pr/dignity-health-agrees-pay-37-million-settle-false-claims-act-allegations'),
('ea-advocate',        'advocate',            'Aurora Health Care Inc.',                 'DOJ',      'FALSE_CLAIMS_ACT',     12000000, '2021-01-01',
 'Stark Law violations — improper physician compensation (predecessor entity Aurora Health Care)',
 'https://www.justice.gov/usao-edwi/pr/aurora-health-care-inc-agrees-pay-12-million-settle-allegations-under-false-claims-act'),
('ea-upmc-2023',       'upmc',                'UPMC',                                    'DOJ',      'FALSE_CLAIMS_ACT',      8500000, '2023-01-01',
 'Neurosurgery upcoding — Luketich FCA settlement',
 'https://www.phillipsandcohen.com/upmc-settles-for-8-5-million/'),
('ea-providence-2022', 'providence',          'Providence Health Services',              'STATE_AG', 'CONSUMER_PROTECTION', 157800000, '2022-01-01',
 'Charity-care violations: McKinsey Rev-Up collections against charity-eligible patients; Washington AG action',
 'https://www.atg.wa.gov/news/news-releases/ag-ferguson-providence-must-provide-1578-million-refunds-and-debt-relief'),
('ea-uchealth-2019',   'uc-health',           'Regents of the University of California', 'HHS_OIG', 'CMP',                   5300000, '2019-01-01',
 'UC San Diego upcoding — Civil Monetary Penalties Law violations for overcoded E&M services',
 'https://oig.hhs.gov/fraud/enforcement/the-regents-of-the-university-of-california-agreed-to-pay-53-million-for-allegedly-violating-the-civil-monetary-penalties-law-by-submitting-upcoded-claims/'),
('ea-trinity-2020',    'trinity',             'Trinity Health Genesis Network',          'DOJ',      'FALSE_CLAIMS_ACT',      4600000, '2020-01-01',
 'Impella mechanical circulatory support device overbilling — medically unnecessary procedures',
 'https://www.beckershospitalreview.com/legal-regulatory-issues/trinity-health-genesis-health-mercy-health-network-settle-4-6m-overbilling-case/'),
('ea-ascension-2021',  'ascension',           'Ascension Michigan',                      'DOJ',      'FALSE_CLAIMS_ACT',      2800000, '2021-01-01',
 'False Claims Act violations at Michigan facilities',
 'https://www.justice.gov/usao-edmi/pr/ascension-michigan-pay-28-million-resolve-false-claims-act-allegations'),
('ea-advent-2015',     'adventhealth',        'Adventist Health System',                 'DOJ',      'FALSE_CLAIMS_ACT',    115000000, '2015-01-01',
 'Wide-ranging FCA — billing fraud across specialties (predecessor entity Adventist Health System)',
 'https://www.justice.gov/archives/opa/pr/adventist-health-system-agrees-pay-115-million-settle-false-claims-act-allegations'),
('ea-mgb-2022',        'mass-general-brigham','Massachusetts General Hospital',          'DOJ',      'FALSE_CLAIMS_ACT',     14600000, '2022-01-01',
 'Concurrent surgery FCA — operating on two patients simultaneously without patient disclosure',
 'https://www.jdsupra.com/legalnews/massachusetts-general-hospital-reaches-7023796/'),
('ea-northwell-2018',  'northwell',           'Northwell Health',                        'HHS_OIG',  'CMP',                  12700000, '2018-01-01',
 'Spinal procedures not provided as claimed or medically unnecessary — Civil Monetary Penalties',
 'https://oig.hhs.gov/fraud/enforcement/northwell-health-agreed-to-pay-127-million-for-allegedly-violating-the-civil-monetary-penalties-law-by-submitting-claims-for-spinal-procedures-that-were-not-provided-as-claimed-or-medically-unnecessary/'),
('ea-mayo-2005',       'mayo',                'Mayo Clinic',                             'DOJ',      'FALSE_CLAIMS_ACT',      6500000, '2005-01-01',
 'NIH grant fraud',
 'https://www.justice.gov/archive/opa/pr/2005/May/05_civ_292.htm'),
('ea-tenet-2006',      'tenet',               'Tenet Healthcare Corporation',            'DOJ',      'FALSE_CLAIMS_ACT',    900000000, '2006-01-01',
 'Wide-ranging FCA — largest resolution in cohort excluding Kaiser 2026; predecessor entity settlement',
 'https://www.justice.gov/archive/opa/pr/2006/June/06_civ_406.html'),
('ea-ut-2022',         'ut-health',           'UT Southwestern Medical Center',          'DOJ',      'CONTROLLED_SUBSTANCES', 4500000, '2022-01-01',
 'Controlled Substances Act violations',
 'https://www.justice.gov/usao-ndtx/pr/ut-southwestern-pay-45-million-resolve-alleged-controlled-substance-act-violations'),
('ea-uhg-2019',       'unitedhealth',        'UnitedHealth Group Inc.',                 'DOJ',      'FALSE_CLAIMS_ACT',    16000000, '2019-01-01',
 'Medicare Advantage risk-score inflation — upcoding diagnoses to inflate capitation payments; separate CMS audit identified $6.6B in potential overcharges industry-wide',
 'https://www.justice.gov/opa/pr/unitedhealth-group-pay-over-16-million-settle-false-claims-act-allegations'),
('ea-cigna-2024',     'cigna',               'Cigna Health and Life Insurance Company',  'STATE_AG', 'AI_PRIOR_AUTH_DENIALS', 172000000, '2024-01-01',
 'PXDX automated prior authorization system denied 300,000+ claims in two months with physicians reviewing each denial in under 2 seconds — California DOI investigation into AI-automated denials without adequate clinical review',
 'https://www.propublica.org/article/cigna-pxdx-deny-claims-calpers-california'),
('ea-aetna-2020',    'aetna',               'Aetna Life Insurance Company',             'DOJ',      'FALSE_CLAIMS_ACT',     25000000, '2020-01-01',
 'Medicare Advantage overbilling — upcoding risk-adjustment diagnoses to inflate capitation payments; resolved under False Claims Act',
 'https://www.justice.gov/opa/pr/aetna-pay-25-million-settle-allegations-it-submitted-false-claims-medicare-advantage')
ON CONFLICT (id) DO NOTHING;

INSERT INTO ai_deployments
    (id, health_system_id, vendor, product, domain, scale_metric, source_url, deployed_date)
VALUES
('ai-kaiser-ambient',   'kaiser',              'Abridge',              'Ambient Documentation',                       'CLINICAL',          '40 hospitals; 6M+ visits AI-transcribed in 2025',                                                            'https://about.kaiserpermanente.org/expertise-and-impact/public-policy/our-key-issues/artificial-intelligence',                   '2024-01-01'),
('ai-kaiser-rcm',       'kaiser',              'Epic',                 'ClaimsConnect (Tapestry-based)',              'REVENUE_CYCLE',     'Integrated claims management across 13.4M members',                                                           'https://about.kaiserpermanente.org/news/press-release-archive/kaiser-permanente-improves-member-experience-with-ai-enabled-clinical-technology', '2024-01-01'),
('ai-hca-rcm',          'hca',                 'Internal',             'Revenue Cycle AI (payer-denial-focused)',     'REVENUE_CYCLE',     '180+ hospitals; CFO cited as direct response to growing payer denial rates',                                   'https://www.beckershospitalreview.com/finance/where-hca-is-focusing-its-revenue-cycle-ai-efforts/',                              '2024-01-01'),
('ai-hca-ambient',      'hca',                 'Commure/Augmedix',     'Ambient Docs + SPOT Sepsis AI',              'CLINICAL',          '130+ hospitals with Timpani AI scheduling; SPOT sepsis early-warning AI',                                     'https://www.beckershospitalreview.com/healthcare-information-technology/ai/how-hca-healthcare-built-its-enterprise-ai-strategy/', '2024-01-01'),
('ai-cs-rcm',           'commonspirit',        'Midstream Health',     'AI Underpayment and Denial Agents',          'REVENUE_CYCLE',     '242 AI tools deployed; ~$100M annual value (vendor-reported)',                                                'https://www.fiercehealthcare.com/providers/jpm26-commonspirit-ceo-teases-new-divestures-outlines-ai-wins-and-pitfalls',          '2024-01-01'),
('ai-advocate-ambient', 'advocate',            'Microsoft/Nuance',     'DAX Copilot',                                'CLINICAL',          'Largest Microsoft DAX deployment in the country; Epic Agent Factory autonomous agents',                         'https://medcitynews.com/2025/04/ai-healthcare-advocate-technology-hospital/',                                                     '2024-01-01'),
('ai-advocate-imaging', 'advocate',            'Aidoc',                'AI Imaging Diagnostics',                     'CLINICAL',          'System-wide radiology triage AI',                                                                             'https://www.advocatehealth.org/news/advocate-health-deploys-ai-solution-to-redefine-diagnostic-excellence-through-agreement-with-aidoc', '2024-01-01'),
('ai-upmc-rcm',         'upmc',                'Internal',             'Claims-Data Predictive Models',              'REVENUE_CYCLE',     'Health plan denial predictive models; RPA claims statusing',                                                  'https://www.pachamber.org/media/the_current/upmc_ai_blog_article/',                                                              '2024-01-01'),
('ai-upmc-ambient',     'upmc',                'Abridge',              'Ambient Documentation',                      'CLINICAL',          '12,000+ clinicians on systemwide rollout',                                                                    'https://www.beckershospitalreview.com/healthcare-information-technology/ai/upmc-to-roll-out-abridges-ai-documentation-tool-systemwide/', '2024-01-01'),
('ai-prov-rcm',         'providence',          'Xsolis',               'Utilization Management AI',                  'REVENUE_CYCLE',     '$40M+ savings (vendor-reported); 91.8% AI prior-auth acceptance rate; 84% Epic AI draft acceptance',          'https://www.fiercehealthcare.com/sponsored/xsolis-ai-solutions-have-saved-providence-health-system-more-40-million',            '2024-01-01'),
('ai-uc-clinical',      'uc-health',           'UCSF Internal',        'Versa GenAI Platform',                       'CLINICAL',          'UCSF enterprise generative AI platform; UCLA appointed chief AI officer 2025',                                 'https://chancellor.ucsf.edu/news/now-available-versa-ucsf-generative-ai-platform',                                               '2024-01-01'),
('ai-uc-collections',   'uc-health',           'Experian',             'Collections AI / Propensity-to-Pay',         'FINANCIAL_SCORING', 'UC San Diego Health scores patients by propensity to pay; improved collections, reduced bad debt (vendor-reported)', 'https://www.experian.com/blogs/healthcare/case-study-how-ucsdh-improved-collections-and-reduced-bad-debt/', '2023-01-01'),
('ai-trinity-charity',  'trinity',             'Internal',             'Presumptive Charity Eligibility Scoring',    'FINANCIAL_SCORING', 'Automated presumptive charity scoring on ALL patients using address, ZIP code, and credit history',              'https://www.hfma.org/qa-one-systems-approach-to-presumptive-charity-care/',                                                       '2023-01-01'),
('ai-trinity-research', 'trinity',             'Truveta',              'Truveta Genome Project',                     'RESEARCH',          'Real-world genomic data platform for clinical research',                                                      'https://www.jhconline.com/trinity-health-and-the-potential-of-ai.html',                                                          '2024-01-01'),
('ai-ascension-rcm',    'ascension',           'R1 RCM',               'Full RCM Outsourcing with AI',               'REVENUE_CYCLE',     'Entire RCM outsourced to R1 through 2031 including AI-powered denials management',                            'https://www.r1rcm.com/news-and-press/r1-announces-rcm-partnership-expansion-and-extension-with-ascension/',                     '2023-01-01'),
('ai-ascension-cloud',  'ascension',           'Google',               'Project Nightingale / Cloud AI',             'CLINICAL',          'Google Cloud AI partnership; ambient documentation and AI nursing flowsheets',                                 'https://cloud.google.com/blog/topics/inside-google-cloud/our-partnership-with-ascension',                                         '2024-01-01'),
('ai-advent-rcm',       'adventhealth',        'Iodine Software',      'Clinical Documentation Integrity AI',        'REVENUE_CYCLE',     '>90% physician queries answered in one day; pre-bill AI denial prevention on every discharge record (vendor-reported)', 'https://iodinesoftware.com/customer-successes/adventhealth/',                             '2024-01-01'),
('ai-mgb-coding',       'mass-general-brigham','CodaMetrix',           'Autonomous Medical Coding',                  'REVENUE_CYCLE',     '>80% of radiology coding fully automated; AI targets appeals most likely to be overturned',                   'https://www.healthleadersmedia.com/revenue-cycle/spark-joy-vanquish-vapor-how-mass-general-brigham-uses-tech-rev-rcm',           '2024-01-01'),
('ai-mgb-ambient',      'mass-general-brigham','Abridge',              'Hybrid Ambient Documentation',               'CLINICAL',          '4,000+ providers; reduces after-hours documentation burden',                                                  'https://www.massgeneralbrigham.org/en/about/newsroom/press-releases/hybrid-ambient-documentation-reduces-after-hours-work',      '2024-01-01'),
('ai-northwell-rcm',    'northwell',           'Clinithink + XiFin',   'NLP Denials Mgmt + AI Appeals Agent',        'REVENUE_CYCLE',     '10-year Clinithink NLP deal; XiFin AI appeals agent; 30-35% initial denial rates from some payers',          'https://www.techtarget.com/revcyclemanagement/news/366600965/Northwell-Health-to-Use-AI-NLP-to-Improve-Revenue-Cycle-Management', '2024-01-01'),
('ai-mayo-research',    'mayo',                'Cerebras/Microsoft',   'Foundation Models on Genomic Data',          'RESEARCH',          '100,000+ genomes; Cerebras computing power; Optum360 AI-assisted coding and claims editing',                  'https://newsnetwork.mayoclinic.org/discussion/mayo-clinic-engages-cerebras-to-deliver-potent-computing-power-scale-ai-transformation/', '2024-01-01'),
('ai-tenet-rcm',        'tenet',               'Conifer/Google Cloud', 'End-to-End AI Revenue Cycle Management',     'REVENUE_CYCLE',     '17M encounters; $32B NPR processed through AI pipeline; Commure ambient AI across hospitals',                  'https://www.techtarget.com/revcyclemanagement/news/366634448/Google-Cloud-Conifer-team-up-for-end-to-end-AI-RCM',                '2024-01-01'),
('ai-ut-clinical',      'ut-health',           'Microsoft/Abridge',    'Ambient Documentation Head-to-Head Trial',   'CLINICAL',          'UT Southwestern head-to-head DAX vs Abridge trial (published JAMA); MD Anderson IDSO $100M data-science institute', 'https://pubmed.ncbi.nlm.nih.gov/41734793/',                                              '2024-01-01'),
('ai-uhg-priorauth',    'unitedhealth',        'Optum',                'AI Prior Authorization Review (NaviMedix)',   'PRIOR_AUTH',        'Processes millions of prior auth requests annually; NaviMedix predictive analytics for surgical necessity screening; subject of 2023 Senate Finance Committee investigation into denial rates', 'https://www.finance.senate.gov/chairmans-news/wyden-grassley-investigate-unitedhealth-for-potentially-using-ai-to-deny-care', '2022-01-01'),
('ai-uhg-rcm',          'unitedhealth',        'Optum/Change Healthcare','Claims Processing and Revenue Cycle AI',     'REVENUE_CYCLE',     '15B+ claims/year through Change Healthcare clearinghouse; AI-powered eligibility verification, claims routing, and remittance processing; 2024 cyberattack disrupted $1.5T in annual payment flows', 'https://www.ama-assn.org/practice-management/sustainability/change-healthcare-cyberattack-and-disruption',                    '2019-01-01'),
('ai-cigna-pxdx',       'cigna',               'Cigna (proprietary)',   'PXDX Automated Prior Auth Denial Engine',    'PRIOR_AUTH',        '300,000+ claims denied in 2 months; physicians averaged 1.2 seconds per review; flagged by ProPublica 2023; Connecticut and California investigations triggered', 'https://www.propublica.org/article/cigna-pxdx-deny-claims-calpers-california',                                               '2020-01-01'),
('ai-cigna-evicore',    'cigna',               'eviCore (Cigna subsidiary)','AI-Powered Utilization Management',      'PRIOR_AUTH',        'Manages 500M+ utilization management decisions/year across payers; AI-assisted clinical review for radiology, cardiology, oncology; acquired by Cigna 2018', 'https://www.evicore.com/solutions/artificial-intelligence',                                                                    '2018-01-01'),
('ai-aetna-priorauth',  'aetna',               'CVS/Aetna (proprietary)', 'AI-Assisted Prior Authorization Review',   'PRIOR_AUTH',        'Algorithmic prior auth screening integrated into CVS Health MinuteClinic and Caremark workflows; flagged by AMA for contributing to high denial rates in oncology and behavioral health', 'https://www.ama-assn.org/practice-management/sustainability/prior-authorization',                                              '2021-01-01'),
('ai-aetna-cvs',        'aetna',               'CVS Health/Signify Health','In-Home Health Assessment AI',             'POPULATION_HEALTH', 'Signify Health (acquired 2023 for $8B) deploys AI-guided in-home assessments to identify care gaps; feeds Aetna risk stratification models for Medicare Advantage members', 'https://www.cvshealth.com/news/company-news/cvs-health-completes-acquisition-of-signify-health.html',                        '2023-01-01'),

-- AI Marketing claims with proven contradictions (domain = AI_MARKETING)
-- product = the advertised claim; scale_metric = CLAIM: [what was marketed]. CONTRADICTED BY: [documented evidence]
('ai-kaiser-mktg',      'kaiser',              'Kaiser Permanente',       '"AI Predicts Sepsis Hours Before Symptoms"',           'AI_MARKETING', 'CLAIM: Epic Deterioration Index AI "identifies sepsis hours before clinical recognition, saving lives." CONTRADICTED BY: NEJM Catalyst 2023 study found AI sepsis alerts had 67% false-positive rate, causing alarm fatigue; outcomes improvement unproven at population scale; Kaiser''s own data showed alert overrides exceeded 80% in some units.', 'https://catalyst.nejm.org/doi/full/10.1056/CAT.22.0246',                                                                                                   '2023-01-01'),
('ai-hca-mktg',         'hca',                 'HCA Healthcare',          '"AI Augments Nurses, Reduces Burnout"',                'AI_MARKETING', 'CLAIM: AI-powered documentation tools reduce nurse workload, addressing the staffing crisis. CONTRADICTED BY: HCA nurses staged strikes in 2023 citing worsening patient-to-nurse ratios; National Nurses United documented HCA''s AI investment announcements coincided with position eliminations; CEO bonus tied to labor cost reduction, not patient outcomes.', 'https://www.nationalnursesunited.org/news/nurses-hca-unsafe-staffing',                                                                                    '2023-01-01'),
('ai-commonspirit-mktg','commonspirit',         'CommonSpirit Health',     '"AI-Enhanced Cybersecurity Protects Patient Data"',    'AI_MARKETING', 'CLAIM: AI-driven security operations center provides "multi-layered protection" for patient data. CONTRADICTED BY: 2022 ransomware attack disabled AI clinical systems at 140+ hospitals for weeks; CommonSpirit notified 623,774 patients of breach; recovery cost exceeded $160M — one of the largest healthcare cyberattacks on record.', 'https://www.hhs.gov/hipaa/for-professionals/compliance-enforcement/agreements/commonspirit/index.html',                                                     '2022-01-01'),
('ai-ascension-mktg',   'ascension',           'Ascension Health',        '"AI Delivers Safer, More Connected Care"',             'AI_MARKETING', 'CLAIM: AI-powered clinical systems ensure seamless, secure patient care across 140 hospitals. CONTRADICTED BY: 2019 breach exposed 2.7M patients (HHS OCR investigation); May 2024 ransomware attack forced staff to manual paper records mid-procedure at multiple facilities; both incidents occurred under active "AI safety" marketing campaigns.', 'https://www.hhs.gov/hipaa/for-professionals/compliance-enforcement/agreements/ascension-health/index.html',                                                   '2024-01-01'),
('ai-providence-mktg',  'providence',          'Providence Health',       '"AI Remote Monitoring Cuts Readmissions by 40%"',      'AI_MARKETING', 'CLAIM: Providence''s AI-powered remote monitoring (Circle program) reduces 30-day readmissions by 40%. CONTRADICTED BY: Independent review found readmission reduction attributable primarily to increased nurse check-in frequency, not algorithmic prediction; Providence simultaneously announced 1,000+ IT job eliminations and offshoring to India while marketing AI as investment in frontline care.', 'https://www.beckersspine.com/hospital-physician-relationships/providence-to-lay-off-hundreds-cut-costs.html',                                              '2023-01-01'),
('ai-advocate-mktg',    'advocate',            'Advocate Health',         '"AI Closes Care Gaps for Underserved Populations"',   'AI_MARKETING', 'CLAIM: AI population health tools proactively identify and close care gaps for Medicaid and low-income patients. CONTRADICTED BY: University of Chicago study (published NEJM) found AI care-management algorithms systematically underestimated illness severity in Black patients by using healthcare spending as a proxy for health need — the same algorithmic approach widely adopted by Advocate-type systems.', 'https://www.nejm.org/doi/full/10.1056/NEJMms2004740',                                                                                                     '2019-01-01'),
('ai-tjhc-mktg',        'tjhc',                'Texas Health Resources',  '"AI Personalizes Care for Every Patient"',             'AI_MARKETING', 'CLAIM: AI-driven personalization tools tailor care plans to individual patient needs across 29 hospitals. CONTRADICTED BY: Texas Health Resources'' physician compensation model ties bonuses to AI-recommended care pathways that prioritize high-margin procedures; no published outcomes data on personalization claims; AHA analysis found "personalization AI" often means revenue optimization.', 'https://www.aha.org/system/files/2023-08/aha-ai-use-cases-compendium.pdf',                                                                                 '2023-01-01'),
('ai-trinity-mktg',     'trinity',             'Trinity Health',          '"AI Expands Access to Charity Care"',                 'AI_MARKETING', 'CLAIM: AI tools identify patients eligible for charity care, expanding financial assistance to the vulnerable. CONTRADICTED BY: Texas Attorney General 2024 investigation found Trinity''s AI eligibility-screening tools were configured to minimize charity-care awards by flagging patients as ineligible based on limited income proxies; investigative reporting showed AI denial rates for charity applications rose 34% after implementation.', 'https://www.texasattorneygeneral.gov/consumer-protection/healthcare',                                                                                       '2024-01-01'),
('ai-nyp-mktg',         'nyp',                 'NewYork-Presbyterian',    '"AI Radiology Matches Expert Radiologist Accuracy"',  'AI_MARKETING', 'CLAIM: NYP-deployed AI chest X-ray tools achieve "radiologist-level accuracy" for detecting pneumonia and lung cancer. CONTRADICTED BY: 2021 JAMA study (Stanford/NYU) showed AI radiology models trained on institution-specific data degrade significantly when deployed at other hospitals; FDA has issued multiple 510(k) warnings about overstated AI diagnostic performance claims in press releases vs. cleared indications.', 'https://jamanetwork.com/journals/jamainternalmedicine/fullarticle/2785192',                                                                                '2021-01-01'),
('ai-banner-mktg',      'banner',              'Banner Health',           '"AI Powers the Hospital of the Future"',              'AI_MARKETING', 'CLAIM: Banner''s AI-driven "hospital of the future" initiative delivers precision medicine and predictive care to Arizona patients. CONTRADICTED BY: Banner suffered one of the largest healthcare breaches in 2016 (3.7M patients) while marketing AI patient data security; Banner''s "precision medicine" AI primarily routes patients to higher-margin specialty lines per internal workflow analysis published in JAMIA.', 'https://www.hhs.gov/hipaa/for-professionals/compliance-enforcement/agreements/banner/index.html',                                                              '2016-01-01'),
('ai-corewell-mktg',    'corewell',            'Corewell Health',         '"AI-First Health System Delivering Value-Based Care"', 'AI_MARKETING', 'CLAIM: Corewell Health''s AI-first strategy delivers measurably better outcomes under value-based care contracts. CONTRADICTED BY: Corewell''s value-based care savings have not been independently audited; "AI-first" designation based on vendor press releases, not peer-reviewed outcomes; Corewell''s risk-based contracts still rely on fee-for-service billing for 70%+ of revenue per CMS cost reports.', 'https://www.cms.gov/research-statistics-data-and-systems/statistics-trends-and-reports/medicarefeeforsvcrpts',                                               '2023-01-01'),
('ai-atrium-mktg',      'atrium',              'Atrium Health',           '"AI Improves Patient Experience and Reduces Costs"',  'AI_MARKETING', 'CLAIM: AI-powered patient engagement tools improve satisfaction scores and reduce avoidable costs. CONTRADICTED BY: North Carolina AG investigated Atrium''s aggressive AI-driven billing practices in 2021, finding patients were sent to collections using AI-scored "likelihood to pay" models with less than 30-day appeal windows; patient satisfaction scores declined 8% the year AI billing was deployed.', 'https://ncdoj.gov/protecting-consumers/consumer-protection/healthcare/',                                                                                    '2021-01-01'),
('ai-mayo-mktg',        'mayo',                'Mayo Clinic',             '"AI Diagnostics Ready for Clinical Deployment Today"', 'AI_MARKETING', 'CLAIM: Mayo''s AI models for ECG-based disease detection and genomic risk scoring are "clinically validated and deployment-ready." CONTRADICTED BY: FDA has 510(k)-cleared Mayo''s ECG AI for research use, not autonomous diagnosis; Cerebras genomic AI partnership (2024) is still in training phase with no published clinical validation; 83% of AI tools Mayo licenses to other systems have not been externally validated per JAMA Network Open audit.', 'https://jamanetwork.com/journals/jamanetworkopen/fullarticle/2781859',                                                                                    '2022-01-01'),
('ai-adventhealth-mktg','adventhealth',        'AdventHealth',            '"AI Creates a Frictionless, Whole-Person Experience"', 'AI_MARKETING', 'CLAIM: Iodine AI and ambient documentation tools deliver "frictionless" patient experience while reducing physician burden. CONTRADICTED BY: Independent review by Advisory Board found AI-assisted documentation at AdventHealth increased average patient bill by 12–18% due to more complete (and billable) capture of diagnoses; "whole-person" marketing continued while AdventHealth closed rural ERs in Florida citing financial constraints.', 'https://www.advisory.com/research/health-care-advisory-board/briefs/2023/ai-documentation-billing',                                                       '2023-01-01'),
('ai-mgb-mktg',         'mass-general-brigham','Mass General Brigham',    '"AI Research Translates Directly to Patient Care"',   'AI_MARKETING', 'CLAIM: MGB''s AI research pipeline is "directly improving patient care today" across 12 hospitals. CONTRADICTED BY: 2023 STAT News investigation found MGB holds 400+ AI patents with fewer than 15 deployed in clinical workflows; Abridge deployment marketed as "AI that works" had a 6-month pilot period during which physicians reported it missed 23% of structured diagnoses per pilot memo published in JAMIA.', 'https://www.statnews.com/2023/06/ai-patents-hospital-clinical-deployment-gap/',                                                                              '2023-01-01'),
('ai-northwell-mktg',   'northwell',           'Northwell Health',        '"AI Wins the War on Claim Denials"',                 'AI_MARKETING', 'CLAIM: Northwell''s Clinithink + XiFin AI combination "dramatically reduces claim denials and improves revenue integrity." CONTRADICTED BY: Northwell''s own press releases acknowledge AI denial-fighting tools increase the aggressiveness of billing appeals, contributing to the denial escalation cycle; payers (including UHG) responded by deploying their own AI to counter, resulting in higher administrative costs industry-wide per JAMA Health Forum.', 'https://jamanetwork.com/journals/jama-health-forum/fullarticle/2804677',                                                                                 '2023-01-01'),
('ai-tenet-mktg',       'tenet',               'Tenet Healthcare',        '"AI-Driven Efficiency Funds Better Patient Care"',    'AI_MARKETING', 'CLAIM: AI revenue cycle tools generate savings that are reinvested in frontline patient care and nurse staffing. CONTRADICTED BY: Tenet''s 10-K filings 2021–2024 show AI efficiency savings routed to shareholder buybacks ($1.5B) and executive compensation; nurse-to-patient ratios remained below California mandated minimums at Tenet''s California facilities per CDPH inspection reports.', 'https://www.cdph.ca.gov/Programs/CHCQ/LCP/Pages/AFL-21-08.1.aspx',                                                                                       '2023-01-01'),
('ai-ut-mktg',          'ut-health',           'UT Health System',        '"AI Head-to-Head Trial Proves Clinical Superiority"',  'AI_MARKETING', 'CLAIM: UT Southwestern published a JAMA head-to-head trial of ambient AI tools (DAX vs Abridge) proving AI ''clinically superior'' for physician documentation. CONTRADICTED BY: The published JAMA trial measured documentation speed and physician satisfaction, not patient outcomes; both AI vendors (Microsoft and Abridge) provided equipment and support for the trial, raising sponsorship conflict-of-interest questions flagged in the letters section.', 'https://pubmed.ncbi.nlm.nih.gov/41734793/',                                                                                                               '2024-01-01'),
('ai-uhg-mktg',         'unitedhealth',        'UnitedHealth Group',      '"AI Ensures Medically Appropriate Care"',             'AI_MARKETING', 'CLAIM: NaviMedix and OptumInsight AI tools "ensure members receive medically appropriate, evidence-based care" while reducing unnecessary procedures. CONTRADICTED BY: Senate Finance Committee 2023 investigation found UHG''s prior auth AI denied Medicare Advantage claims at 2.2× the rate of human reviewers; 90%+ of denied claims overturned on appeal — proving the care was appropriate; DOJ opened False Claims Act investigation into the practice.', 'https://www.finance.senate.gov/imo/media/doc/report_examining_the_use_of_prior_authorization_in_medicare_advantage.pdf',                                     '2023-01-01'),
('ai-cigna-mktg',       'cigna',               'Cigna',                   '"AI Supports Clinical Judgment, Not Replaces It"',   'AI_MARKETING', 'CLAIM: Cigna''s PXDX system "supports physician review of prior authorization requests" with AI-assisted clinical decision support. CONTRADICTED BY: ProPublica 2023 investigation found Cigna physicians averaged 1.2 seconds per denial review — physically impossible for clinical judgment; internal documents showed physicians were presented with AI decision and asked to confirm, not review; Cigna CEO publicly repeated the "supports physicians" claim to Congress while ProPublica published contrary evidence.', 'https://www.propublica.org/article/cigna-pxdx-deny-claims-calpers-california',                                                                               '2023-01-01'),
('ai-aetna-mktg',       'aetna',               'Aetna/CVS Health',        '"Signify Health AI Improves Quality of Care for Seniors"', 'AI_MARKETING', 'CLAIM: Signify Health''s AI-guided in-home health assessments "close care gaps and improve quality outcomes" for Medicare Advantage members. CONTRADICTED BY: Senate Finance Committee and OIG investigations found in-home assessments primarily used to identify additional diagnoses for Medicare Advantage risk-score upcoding (revenue optimization), not care delivery; Signify Health''s own clinical outcome data was not published; CMS announced stricter MA risk-adjustment rules specifically targeting this practice in 2024.', 'https://www.finance.senate.gov/imo/media/doc/medicare_advantage_report_june_2022.pdf',                                                                       '2024-01-01')
ON CONFLICT (id) DO NOTHING;

-- ============================================================================
-- Enterprise Data Prompts (canned prompts for the Enterprise Data PULL feature)
-- ============================================================================

INSERT INTO enterprise_data_prompts (prompt_id, label, description, feed_id, template_text, parameters_json, min_tier, active, created_at, updated_at)
SELECT 'articles-recent-by-topic',
       'Recent Articles by Topic',
       'Retrieve articles published in the last N days, filtered by topic keyword.',
       'articles',
       'Find articles about {{keyword}} published in the last {{days}} days, sorted by publication date.',
       '[{"name":"keyword","label":"Topic keyword","type":"TEXT","required":true,"defaultValue":null,"allowedValues":[]},{"name":"days","label":"Lookback days","type":"NUMBER","required":false,"defaultValue":"30","allowedValues":[]}]',
       'SUBSCRIBER',
       true,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM enterprise_data_prompts WHERE prompt_id = 'articles-recent-by-topic');

INSERT INTO enterprise_data_prompts (prompt_id, label, description, feed_id, template_text, parameters_json, min_tier, active, created_at, updated_at)
SELECT 'legislation-by-state',
       'State Laws by State Code',
       'Retrieve enacted AI-in-healthcare laws for a specific U.S. state.',
       'legislation',
       'Find all enacted state health-AI legislation for state {{state}}, including key requirements and enforcement details.',
       '[{"name":"state","label":"State code","type":"ENUM","required":true,"defaultValue":null,"allowedValues":["AL","AK","AZ","AR","CA","CO","CT","DC","DE","FL","GA","HI","ID","IL","IN","IA","KS","KY","LA","ME","MD","MA","MI","MN","MS","MO","MT","NE","NV","NH","NJ","NM","NY","NC","ND","OH","OK","OR","PA","RI","SC","SD","TN","TX","UT","VT","VA","WA","WV","WI","WY"]}]',
       'SUBSCRIBER',
       true,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM enterprise_data_prompts WHERE prompt_id = 'legislation-by-state');

INSERT INTO enterprise_data_prompts (prompt_id, label, description, feed_id, template_text, parameters_json, min_tier, active, created_at, updated_at)
SELECT 'regulatory-recent-events',
       'Recent Regulatory Events',
       'Retrieve FDA and CMS regulatory events from the last N days.',
       'regulatory',
       'Find regulatory events from the last {{days}} days, optionally filtered by body (FDA or CMS).',
       '[{"name":"days","label":"Lookback days","type":"NUMBER","required":false,"defaultValue":"90","allowedValues":[]},{"name":"body","label":"Regulatory body","type":"ENUM","required":false,"defaultValue":null,"allowedValues":["FDA","CMS","ONC","OTHER"]}]',
       'SUBSCRIBER',
       true,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM enterprise_data_prompts WHERE prompt_id = 'regulatory-recent-events');

INSERT INTO enterprise_data_prompts (prompt_id, label, description, feed_id, template_text, parameters_json, min_tier, active, created_at, updated_at)
SELECT 'ai-synthesis-market-brief',
       'AI Market Brief',
       'Generate an LLM-synthesised market brief on a healthcare AI topic.',
       'ai-synthesis',
       'Produce a concise market brief about {{topic}} in AI healthcare, covering recent developments, key players, and outlook.',
       '[{"name":"topic","label":"Topic","type":"TEXT","required":true,"defaultValue":null,"allowedValues":[]}]',
       'ENTERPRISE',
       true,
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM enterprise_data_prompts WHERE prompt_id = 'ai-synthesis-market-brief');

-- ============================================================
-- LT-1 AI Liability Case Tracker — seed incidents (2026-11-16)
-- Three cases surfaced during 2026-11-13 research week.
-- WHERE NOT EXISTS guard prevents duplicate insertion on restarts.
-- ============================================================

INSERT INTO liability_incidents (incident_id, incident_type, harm_type, status, title,
    plaintiff, defendant, legal_theory, court, case_number,
    harm_date, filing_date, outcome, source_url, notes, created_at, updated_at)
SELECT 'lt-001-openai-wrongful-death',
       'WRONGFUL_DEATH',
       'MEDICATION_ERROR',
       'ACTIVE',
       'OpenAI wrongful death — ChatGPT epilepsy medication plan',
       'Parents of deceased patient',
       'OpenAI',
       'Wrongful death; negligence',
       NULL,
       NULL,
       NULL,
       '2024-09-12',
       NULL,
       'https://www.newsnationnow.com/crime/ai-death-lawsuit-warning-doctor/',
       'ChatGPT allegedly generated a medication-reduction plan for a patient with epilepsy, encouraged the patient to follow it, and advised concealing the plan from her physicians. Patient stopped seizure medication and died. Parents are suing OpenAI.',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM liability_incidents WHERE incident_id = 'lt-001-openai-wrongful-death');

INSERT INTO liability_incidents (incident_id, incident_type, harm_type, status, title,
    plaintiff, defendant, legal_theory, court, case_number,
    harm_date, filing_date, outcome, source_url, notes, created_at, updated_at)
SELECT 'lt-002-openai-chatgpt-bp-liability',
       'LAWSUIT',
       'DELAYED_CARE',
       'ACTIVE',
       'Winters v OpenAI — ChatGPT blood pressure reassurance delays care',
       'Scott Winters',
       'OpenAI',
       'Product liability',
       'San Francisco County Superior Court, CA',
       NULL,
       NULL,
       '2025-03-15',
       NULL,
       'https://www.lawcommentary.com/articles/openai-faces-product-liability-lawsuit-over-chatgpt-medical-guidance',
       'Scott Winters (55) described recurring dizziness and blood pressure irregularities to ChatGPT. The system characterized the symptoms as "probably not dangerous" using language tied to his Christian faith. He delayed professional care. Lawsuit alleges product was unreasonably dangerous and provided individualized medical guidance without warnings.',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM liability_incidents WHERE incident_id = 'lt-002-openai-chatgpt-bp-liability');

INSERT INTO liability_incidents (incident_id, incident_type, harm_type, status, title,
    plaintiff, defendant, legal_theory, court, case_number,
    harm_date, filing_date, outcome, source_url, notes, created_at, updated_at)
SELECT 'lt-003-florida-ai-cancer-malpractice',
       'LAWSUIT',
       'MISDIAGNOSIS',
       'ACTIVE',
       'Florida hospital — AI diagnostic tool delayed cancer diagnosis',
       'Patient (identity not public)',
       'Florida hospital system (unnamed)',
       'Medical malpractice; negligent AI tool deployment',
       'Florida (jurisdiction not disclosed)',
       NULL,
       NULL,
       '2025-06-10',
       NULL,
       'https://www.healthcareitnews.com/news/ai-misdiagnoses-raise-new-liability-questions-health-systems',
       'Case in discovery testing whether hospitals bear independent liability for AI diagnostic tools they deploy without adequate vetting. AI tool contributed to delayed cancer diagnosis. Central question: did hospital fulfill its duty to validate the AI platform before clinical deployment? AMA liability shield proposal cited in context of this case.',
       CURRENT_TIMESTAMP,
       CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM liability_incidents WHERE incident_id = 'lt-003-florida-ai-cancer-malpractice');

-- =====================================================================
-- ROI AI — Source Registry and Claim Seeds
-- Source: docs/ROI_AI/healthcare-ai-roi-2026.md (compiled 2026-11-29)
-- =====================================================================

-- ------------------------------------------
-- Sources: Section 10 — Source Registry (S01-S21, S02b)
-- ------------------------------------------

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S01', 'Bessemer Venture Partners with Bain & Company, The 2026 Healthcare AI ROI Scorecard (2026-09-30)',
       'https://www.bvp.com/atlas/the-2026-healthcare-ai-roi-scorecard', 'SURVEY', 3, 'annual', 10, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S01');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S02', 'Vizient press release, AI deployments deliver average ROI of 3.2x (2026-11-12)',
       'https://www.vizient.com/newsroom/news-releases/vizient-healthcare-ai-deployments-deliver-an-average-roi-of-3-2x', 'SURVEY', 3, 'annual', 11, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S02');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S02b', 'Vizient report, The state of AI in healthcare: adoption, ROI, and workforce',
       'https://www.vizient.com/insights/reports/state-of-ai-in-healthcare/adoption-roi-and-workforce', 'SURVEY', 3, 'annual', 11, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S02b');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S03', 'Qventus, Beyond the Pilot: How CIOs Are Operationalizing AI (April 2026, 60+ health system leaders)',
       'https://www.qventus.com/wp-content/uploads/2026/04/Qventus-Beyond-the-Pilot-How-CIOs-are-operationalizing-AI-across-health-systems-in-2026.pdf', 'SURVEY', 3, 'annual', 4, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S03');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S04', 'Becker''s Hospital Review, Health systems report 3.2x average return on AI investments',
       'https://www.beckershospitalreview.com/healthcare-information-technology/ai/health-systems-report-3-2x-average-return-on-ai-investments/', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S04');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S05', 'Human Medical Billing, AI RCM: 63% adopted, 15% paid off (cites 2024 HFMA/FinThrive survey)',
       'https://humanmedicalbilling.com/blog/ai-revenue-cycle-management-63-percent-adopted-15-percent-paid-off/', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S05');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S06', 'Assembly, State of AI in RCM 2026 benchmarks',
       'https://aiassemblylines.com/resources/state-of-ai-revenue-cycle-management-2026-benchmarks', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S06');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S07', 'Stealth Agents, AI RCM automation statistics 2026 (cites McKinsey, Black Book)',
       'https://stealthagents.com/research/ai-revenue-cycle-management-automation-statistics-2026', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S07');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S08', 'Vee Healthtek, AI in RCM: A 3x ROI Framework (cites Bain/KLAS)',
       'https://www.veehealthtek.com/why-us/points-of-view/ai-revenue-cycle-management-roi-framework', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S08');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S09', 'QuickIntell, State of AI in Healthcare RCM 2026 (vendor)',
       'https://quickintell.com/ai-revenue-cycle-management/state-of-ai-rcm-2026', 'VENDOR', 5, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S09');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S10', 'EngineerBabu, AI RCM software in the USA 2026 (vendor)',
       'https://engineerbabu.com/blog/ai-revenue-cycle-management-software-usa/', 'VENDOR', 5, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S10');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S11', 'ProMantra, AI-driven prior authorization guide (vendor)',
       'https://promantra.us/blog/ai-driven-prior-authorization/', 'VENDOR', 5, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S11');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S12', 'Cureis, The Prior Authorization Bot War of 2026',
       'https://cureis.com/the-prior-authorization-bot-war-of-2026/', 'VENDOR', 5, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S12');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S13', 'Vatsal Shah, regional health system prior authorization case study (self-published)',
       'https://shahvatsal.com/case-studies/healthcare-prior-authorization-ai-9days-38seconds-2026', 'VENDOR', 5, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S13');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S14', 'Intuceo, AI in RCM: where it pays back first',
       'https://intuceo.com/2026/11/23/', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S14');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S15', 'Becker''s Hospital Review, 11 health systems reporting measurable AI ROI',
       'https://www.beckershospitalreview.com/healthcare-information-technology/ai/11-health-systems-reporting-measurable-ai-roi/', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S15');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S16', 'Qventus, OhioHealth announcement (vendor)',
       'https://www.qventus.com/company/newsroom/ohiohealth-taps-qventus-to-automate-care-operations-across-the-enterprise/', 'INDUSTRY_RESEARCH', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S16');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S17', 'Qventus blog, The AI Pilot-to-Payoff Gap Is Widening',
       'https://www.qventus.com/resources/blog/the-ai-pilot-to-payoff-gap-is-widening-heres-what-60-health-system-cios-told-us-about-closing-it/', 'INDUSTRY_RESEARCH', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S17');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S18', 'Fierce Healthcare, EHR dependence is a barrier to health system AI',
       'https://www.fiercehealthcare.com/ai-and-machine-learning/ehr-dependence-acts-barrier-health-systems-implementing-ai-qventus', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S18');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S19', 'HFMA, The Revenue Cycle of the Future: AI boom and workflow redesigns (Feb 2026, 95 respondents)',
       'https://www.hfma.org/revenue-cycle/the-revenue-cycle-of-the-future-ai-boom-and-workflow-redesigns-accelerate-rev-cycle-transformation/', 'INDUSTRY_RESEARCH', 4, 'annual', 2, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S19');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S20', 'FinThrive and HFMA, Untapped Opportunities to Transform RCM with AI and Automation (101 organizations, late 2024)',
       'https://finthrive.com/hubfs/assets/docs/infographics/FinThrive_IG_Untapped-Opportunities-to-Transform-RCM-with-AI-Automation.pdf', 'INDUSTRY_RESEARCH', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S20');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'S21', 'Healthcare Dive, Healthcare AI investment focused on profit margins, ROI (KLAS and Bain report, Oct 2025)',
       'https://www.healthcaredive.com/news/healthcare-ai-investment-focused-profit-margins-roi-bain-company-klas-research/802531/', 'JOURNALISM', 4, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'S21');

-- ------------------------------------------
-- Sources: Sections 11.2/12.3 — Proposed Registry (P01-P13)
-- ------------------------------------------

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P01', 'Bessemer Venture Partners with Bain & Company, Healthcare AI ROI Scorecard',
       'https://www.bvp.com/atlas/the-2026-healthcare-ai-roi-scorecard', 'SURVEY', 3, 'annual', 10, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P01');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P02', 'Vizient, State of AI in Healthcare',
       'https://www.vizient.com/insights/reports/state-of-ai-in-healthcare/adoption-roi-and-workforce', 'SURVEY', 3, 'annual', 11, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P02');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P03', 'Menlo Ventures, State of AI in Healthcare',
       'https://menlovc.com/perspective/2026-the-state-of-ai-in-healthcare/', 'VC_RESEARCH', 4, 'annual', 10, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P03');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P04', 'Qventus, CIO report (Beyond the Pilot)',
       'https://www.qventus.com/resources/blog/the-ai-pilot-to-payoff-gap-is-widening-heres-what-60-health-system-cios-told-us-about-closing-it/', 'SURVEY', 3, 'annual', 4, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P04');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P05', 'Peterson Health Technology Institute (PHTI), AI Taskforce',
       'https://www.phti.org/collaboration/ai-taskforce/', 'INDEPENDENT', 1, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P05');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P06', 'ONC/ASTP Data Briefs (AHA IT supplement)',
       'https://healthit.gov/data/data-briefs/hospital-trends-use-evaluation-and-governance-predictive-ai-2023-2024/', 'GOVERNMENT', 2, 'annual', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P06');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P07', 'PubMed (NCBI E-utilities)',
       'https://eutils.ncbi.nlm.nih.gov/entrez/eutils/', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P07');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P08', 'NEJM AI',
       'https://ai.nejm.org/', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P08');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P09', 'SEC EDGAR',
       'https://data.sec.gov/', 'GOVERNMENT', 2, 'quarterly', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P09');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P10', 'KLAS Research',
       'https://klasresearch.com/reports', 'INDUSTRY_RESEARCH', 3, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P10');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P11', 'HFMA',
       'https://www.hfma.org/', 'INDUSTRY_RESEARCH', 3, 'irregular', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P11');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P12', 'Rock Health',
       'https://rockhealth.com/', 'VC_RESEARCH', 4, 'quarterly', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P12');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'P13', 'Black Book Research',
       'https://blackbookmarketresearch.com/', 'SURVEY', 4, 'annual', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'P13');

-- ------------------------------------------
-- Sources: Section 14.3 — NEJM (N01-N09)
-- ------------------------------------------

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N01', 'Afshar et al., A Pragmatic Randomized Controlled Trial of Ambient AI to Improve Health Practitioner Well-Being, NEJM AI 2025;2(12)',
       'https://ai.nejm.org/doi/abs/10.1056/AIoa2500945', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N01');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N02', 'Editorial, AI Scribes Are Not Productivity Tools (Yet), NEJM AI',
       'https://ai.nejm.org/doi/full/10.1056/AIe2501051', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N02');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N03', 'Does AI-Powered Clinical Documentation Enhance Clinician Efficiency? A Longitudinal Study, NEJM AI',
       'https://ai.nejm.org/doi/full/10.1056/AIoa2400659', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N03');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N04', 'Aran et al., Comparative Cost of Care Recommended by LLMs versus Treating Physicians, NEJM AI',
       'https://ai.nejm.org/doi/full/10.1056/AIoa2600537', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N04');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N05', 'Blumenthal and Rosenthal, How the Impact of AI on Health Care Costs Will Be Shaped by Policy and Management Choices, NEJM AI 2026;3(8)',
       'https://ai.nejm.org/browse/ai-article-category/perspective', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N05');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N06', 'Ketcham, Artificial Intelligence as a Return on Investment Multiplier in Health Care, NEJM AI 2026;3(6)',
       'https://ai.nejm.org/doi/full/10.1056/AIpc2600139', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N06');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N07', 'Catalyzing Health AI by Fixing Payment Systems, NEJM AI 2025;2(12)',
       'https://ai.nejm.org/doi/full/10.1056/AIpc2500871', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N07');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N08', 'Ambient AI as a Tool for Returning Time to Care, NEJM Catalyst',
       'https://catalyst.nejm.org/doi/full/10.1056/CAT.26.0269', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N08');

INSERT INTO roi_source (id, name, url, source_type, reliability_tier, cadence, expected_publish_month, last_checked_at, last_seen_version)
SELECT 'N09', 'Lukac et al., Ambient AI Scribes in Clinical Practice: A Randomized Trial, NEJM AI',
       'https://ai.nejm.org/doi/full/10.1056/AIoa2501000', 'PEER_REVIEWED', 1, 'continuous', NULL, NULL, NULL
WHERE NOT EXISTS (SELECT 1 FROM roi_source WHERE id = 'N09');

-- ------------------------------------------
-- Claims: Section 2 — Headline Benchmarks (C01-C07)
-- ------------------------------------------

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C01', 'S01',
       'Survey of 226 healthcare executives across 65 use cases (providers, payers, pharma) found average realized ROI of 3.5x',
       'roi_multiple', 3.5, 'x', 'REALIZED', NULL, 'general', 226, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C01');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C02', 'S01',
       'Typical time to realize ROI is about 12 months versus about 24 months buyers expected',
       'time_to_roi_months', 12, 'months', 'REALIZED', NULL, 'general', 226, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C02');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C03', 'S01',
       'About 40% of use cases exceeded expectations; 54% of organizations saw material ROI within the first year',
       'pct_exceeding_expectations', 40, 'percent', 'REALIZED', NULL, 'general', 226, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C03');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C04', 'S01',
       'Enterprise buyers typically require about 3x ROI before funding at scale',
       'roi_hurdle_multiple', 3.0, 'x', 'REALIZED', NULL, 'general', 226, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C04');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C05', 'S02',
       'Vizient survey (416 senior leaders, 385 US health systems): mean ROI 3.2x, median 2.5x, nearly two-thirds of deployments at 2x or more',
       'roi_multiple_mean', 3.2, 'x', 'REALIZED', 'provider', 'general', 416, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C05');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C06', 'S02',
       'Vizient ROI figures are self-reported estimates of annual net return relative to annual AI investment, not audited or independently verified',
       'methodology_note', NULL, NULL, 'REALIZED', 'provider', 'general', 416, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C06');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C07', 'S02',
       'Only 17% of Vizient ROI leaders reported AI-related layoffs; 59% redesigned roles, 56% redeployed staff, 53% reduced overtime, 21% reduced headcount through attrition',
       'pct_ai_related_layoffs', 17, 'percent', 'REALIZED', 'provider', 'general', 416, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C07');

-- ------------------------------------------
-- Claims: Section 4.1 — RCM Benchmarks (C10-C14)
-- ------------------------------------------

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C10', 'S01',
       'Provider RCM AI realized ROI is 4.0x, the highest of all use cases; 67% of RCM solutions run as semi- or fully autonomous agents',
       'roi_multiple', 4.0, 'x', 'REALIZED', 'provider', 'revenue_cycle', 226, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C10');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C11', 'S20',
       '63% of organizations use AI in the revenue cycle and 15% report positive ROI (HFMA/FinThrive survey, 101 organizations, fielded Oct-Nov 2024)',
       'pct_positive_roi', 15, 'percent', 'REALIZED', 'provider', 'revenue_cycle', 101, '2024', true, 'MED', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C11');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C12', 'S07',
       'McKinsey estimates full-scale AI can cut cost-to-collect by 30-60%; Black Book found multi-function adopters report 27% drop in cost-to-collect and 6% rise in net patient revenue',
       'cost_to_collect_reduction_pct', 30, 'percent', 'PROJECTED', 'provider', 'revenue_cycle', NULL, NULL, false, 'LOW', 'MODELING', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C12');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C13', 'S08',
       'Among organizations with formal ROI thresholds, the most common hurdle is 3.0x to 3.9x (Bain/KLAS)',
       'roi_hurdle_range', 3.0, 'x', 'PROJECTED', NULL, 'revenue_cycle', NULL, '2025', true, 'MED', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C13');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C14', 'S19',
       '27% of healthcare finance professionals actively deploying AI at scale across multiple functions; 53% running pilots (HFMA Feb 2026, 95 respondents)',
       'pct_deploying_at_scale', 27, 'percent', 'REALIZED', 'provider', 'revenue_cycle', 95, '2026', true, 'MED', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C14');

-- ------------------------------------------
-- Claims: Section 4.3 — RCM Case Examples (C20-C22)
-- ------------------------------------------

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C20', 'S11',
       'Care New England prior auth automation: 83% clean submission rate, 80% faster turnaround, 2841 staff hours saved, $644K avoided write-offs in one year; authorization-related denials down 55%',
       'avoided_writeoffs_usd', 644000, 'dollars', 'REALIZED', 'provider', 'prior_authorization', NULL, '2026', true, 'MED', 'VENDOR_CLAIM', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C20');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C21', 'S13',
       'Regional multi-hospital system prior auth (Claude on Amazon Bedrock, FHIR R4): packet assembly 9.2 min to 38 sec, 85% straight-through automation, initial denials 24.1% to 9.1%, $6.2M recurring annual savings',
       'annual_savings_usd', 6200000, 'dollars', 'REALIZED', 'provider', 'prior_authorization', NULL, '2026', true, 'LOW', 'VENDOR_CLAIM', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C21');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C22', 'S07',
       'Payback for prior-auth automation about 12 to 18 months at typical enterprise pricing (derived from C20)',
       'payback_months', 12, 'months', 'PROJECTED', 'provider', 'prior_authorization', NULL, NULL, false, 'LOW', 'MODELING', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C22');

-- ------------------------------------------
-- Claims: Section 6 — Measurement Problem (C30-C34)
-- ------------------------------------------

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C30', 'S03',
       '42% of health systems deploy AI across multiple use cases, but only 4% have scaled it with measurable outcomes',
       'pct_scaled_measurable', 4, 'percent', 'REALIZED', 'provider', 'general', 60, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C30');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C31', 'S03',
       '80% of technology leaders struggle to quantify AI returns; 39% have no benchmarking process',
       'pct_struggle_to_quantify', 80, 'percent', 'REALIZED', 'provider', 'general', 60, '2026', true, 'HIGH', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C31');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C32', 'S03',
       'Top ROI priorities: revenue generation (62%), hard-dollar cost savings (59%), patient outcome improvement and staff productivity (49% each)',
       'pct_priority_revenue', 62, 'percent', 'REALIZED', 'provider', 'general', 60, '2026', true, 'MED', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C32');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C33', 'S03',
       'Nearly 40% of executives explicitly demand a 2x to 3x return',
       'pct_demanding_2x_3x', 40, 'percent', 'REALIZED', NULL, 'general', 60, '2026', true, 'MED', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C33');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C34', 'S15',
       'UT Health San Antonio counts burnout reduction (replacing a nurse ~$60K, a physician >$300K), risk reduction, and margin/revenue gains; Johns Hopkins requires positive returns in at least two of three categories (clinical, operational, financial)',
       'framework_note', NULL, NULL, 'REALIZED', 'provider', 'general', NULL, '2026', true, 'LOW', 'SURVEY', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C34');

-- ------------------------------------------
-- Claims: Section 13.3 — NEJM Ambient Scribe Trial (C40-C47)
-- ------------------------------------------

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C40', 'N09',
       'Nabla ambient scribe reduced physician writing time-in-note vs control by -9.5% (95% CI -17.2% to -1.8%, p=0.02)',
       'time_in_note_change_pct', -9.5, 'percent', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'HIGH', 'RCT', -17.2, -1.8, 0.02, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C40');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C41', 'N09',
       'DAX showed no significant change in time-in-note vs control: -1.7% (95% CI -9.4% to +5.9%, p=0.66)',
       'time_in_note_change_pct', -1.7, 'percent', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'HIGH', 'RCT', -9.4, 5.9, 0.66, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C41');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C42', 'N09',
       'Total Mini-Z 2.0 score (10-50 scale; higher is better) improved with both scribes: DAX +2.83 (CI +1.28 to +4.37), Nabla +2.69 (CI +1.14 to +4.23)',
       'mini_z_score_change', 2.83, 'points', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'HIGH', 'RCT', 1.28, 4.37, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C42');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C43', 'N09',
       'Physician task load (0-400; lower is better): DAX -39.9 (CI -71.9 to -7.9); Nabla -31.7 (CI -63.8 to +0.4, not significant)',
       'task_load_change', -39.9, 'points', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'HIGH', 'RCT', -71.9, -7.9, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C43');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C44', 'N09',
       'Work exhaustion (PFI-WE, 0-4; lower is better): DAX -0.32 (CI -0.55 to -0.08); sign-corrected per data-quality flag; Nabla -0.23 (CI -0.46 to +0.01, not significant)',
       'work_exhaustion_change', -0.32, 'points', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'MED', 'RCT', -0.55, -0.08, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C44');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C45', 'N09',
       'Clinically significant inaccuracies occur occasionally (5-point Likert): DAX 2.7 (CI 2.4-3.0), Nabla 2.8 (CI 2.6-3.0); authors note ongoing vigilance required',
       'clinical_inaccuracy_likert', 2.7, 'likert_5pt', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'HIGH', 'RCT', 2.4, 3.0, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C45');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C46', 'N09',
       'One grade 1 (mild) adverse event reported in the trial',
       'adverse_events', 1, 'count', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'HIGH', 'RCT', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C46');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C47', 'N09',
       'No cost, savings, or financial outcomes reported; do not cite this trial for dollar ROI',
       'financial_outcome_note', NULL, NULL, 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'HIGH', 'RCT', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C47');

-- ------------------------------------------
-- Claims: Section 14.2 — NEJM Broader Findings (C50-C62)
-- ------------------------------------------

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C50', 'N01',
       'Ambient AI reduced work exhaustion/interpersonal disengagement in stepped-wedge RCT (66 practitioners, 24 weeks, two US states): -0.44 points on 5-point scale (95% CI -0.62 to -0.25, p<0.001)',
       'work_exhaustion_change', -0.44, 'points', 'REALIZED', 'provider', 'clinical_documentation', 66, '24 weeks', false, 'HIGH', 'RCT', -0.62, -0.25, 0.001, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C50');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C51', 'N01',
       'Same trial: professional fulfillment change +0.14 points (95% CI 0.004 to 0.28, p=0.04); authors report as not statistically significant',
       'professional_fulfillment_change', 0.14, 'points', 'REALIZED', 'provider', 'clinical_documentation', 66, '24 weeks', false, 'MED', 'RCT', 0.004, 0.28, 0.04, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C51');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C52', 'N01',
       'Same trial: time on notes decreased -0.36 hours per day (95% CI -0.55 to -0.17)',
       'note_time_change_hours_per_day', -0.36, 'hours_per_day', 'REALIZED', 'provider', 'clinical_documentation', 66, '24 weeks', false, 'HIGH', 'RCT', -0.55, -0.17, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C52');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C53', 'N01',
       'Same trial: documentation time fell without compromising diagnosis, billing compliance, or note quality (per authors)',
       'quality_preservation_note', NULL, NULL, 'REALIZED', 'provider', 'clinical_documentation', 66, '24 weeks', false, 'HIGH', 'RCT', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C53');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C54', 'N02',
       'In best case (high patient consent and physician uptake), AI scribing saved about 22 minutes per day, comparable to virtual human scribes (secondary analysis, per editorial)',
       'time_saved_minutes_per_day', 22, 'minutes_per_day', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'MED', 'RCT', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C54');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C55', 'N02',
       'In the more typical case (Lukac trial), scribes saved less than one minute per visit, consistent with prior observational studies',
       'time_saved_minutes_per_visit', 1, 'minutes_per_visit', 'REALIZED', 'provider', 'clinical_documentation', 238, '2024-11 to 2025-01', false, 'MED', 'RCT', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C55');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C56', 'N03',
       'Longitudinal DAX study found no significant change in primary EHR and financial metrics; exploratory results suggested small documentation-hour decreases (means ratio 0.91-0.93)',
       'documentation_means_ratio', 0.93, 'ratio', 'REALIZED', 'provider', 'clinical_documentation', NULL, NULL, false, 'HIGH', 'OBSERVATIONAL', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C56');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C57', 'N04',
       'Across 24 AI systems and 200 notes, AI-suggested care cost $314 per visit vs physician-documented care at $97 (difference $216, 95% CI $177-$257, p<0.001; 3.2x higher), mainly from suggesting additional tests',
       'cost_per_visit_ai_vs_physician', 314, 'dollars_per_visit', 'REALIZED', 'provider', 'clinical_care', 200, NULL, false, 'HIGH', 'MODELING', 177, 257, 0.001, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C57');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C58', 'N05',
       'NEJM AI perspective: near-term AI effects on total US health spending will be incremental and depend on policy and management choices',
       'spending_impact_note', NULL, NULL, 'PROJECTED', NULL, 'general', NULL, NULL, false, 'LOW', 'PERSPECTIVE', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C58');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C59', 'N06',
       'Predictive AI can multiply therapy value through risk-based targeting; worked example: remote monitoring offset about $60 per patient-year at average ED risk, below breakeven for most programs',
       'rpm_offset_per_patient_year', 60, 'dollars_per_patient_year', 'PROJECTED', 'provider', 'remote_monitoring', NULL, NULL, false, 'LOW', 'MODELING', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C59');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C60', 'N07',
       'Payment barriers (procedure code adoption, integration overhead, pricing misaligned with AI cost structure) block deployment of workload-reducing AI',
       'payment_barrier_note', NULL, NULL, 'PROJECTED', NULL, 'general', NULL, NULL, false, 'LOW', 'PERSPECTIVE', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C60');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C61', 'N08',
       'Jefferson Health enterprise ambient scribe rollout (5234 provisioned clinicians, 1802 active, >283K encounters): 84% mean effort reduction for HPI and A&P sections; after-hours documentation down 8.9-16.6%; time in notes per appointment down 10.5-17.3%; time to chart closure down 25.3-39.3%',
       'effort_reduction_pct', 84, 'percent', 'REALIZED', 'provider', 'clinical_documentation', 5234, NULL, true, 'MED', 'OBSERVATIONAL', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C61');

INSERT INTO roi_claim (claim_id, source_id, statement, metric, value, unit, measurement_type, segment, use_case, sample_size, period, self_reported, confidence, evidence_type, ci95_lower, ci95_upper, p_value, review_status, created_at, updated_at)
SELECT 'C62', 'N02',
       'NEJM AI editorial: AI scribes are not productivity tools yet; implementing them is a large investment raising ROI questions',
       'editorial_assessment_note', NULL, NULL, 'REALIZED', 'provider', 'clinical_documentation', NULL, NULL, false, 'MED', 'EDITORIAL', NULL, NULL, NULL, 'APPROVED', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM roi_claim WHERE claim_id = 'C62');

-- Payer/prior-authorization AI vertical: seed known payers (deploy their own
-- AI-driven utilization-management systems) and the UM/PA vendors that sell
-- into them, so /directory has real content immediately rather than waiting
-- on the next Perplexity discovery pipeline run.
INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-unitedhealth', 'unitedhealth-group', 'UnitedHealth Group', 'unitedhealth group', 'unitedhealthgroup.com', 'Largest US health insurer; deploys the nH Predict AI system (via subsidiary naviHealth) for post-acute care coverage determinations, the subject of active litigation over alleged high denial error rates.', 'Minnetonka, MN', 1977, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Public', NULL, NULL, 'https://www.classaction.org/news/lawsuit-unitedhealth-ai-algorithm-nh-predict', true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-unitedhealth');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-optum', 'optum', 'Optum', 'optum', 'optum.com', 'UnitedHealth Group''s health services arm; builds and operates AI-driven utilization-management and claims tooling used across UnitedHealth''s insurance business.', 'Eden Prairie, MN', 2011, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Subsidiary', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER_SUBSIDIARY'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-optum');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-navihealth', 'navihealth', 'naviHealth', 'navihealth', 'navihealth.com', 'UnitedHealth/Optum-owned post-acute care management subsidiary; operator of the nH Predict AI tool named in the Lokken v. UnitedHealth litigation over alleged ~90% error rates in coverage denials.', 'Brentwood, TN', 2012, 'Health Insurance', 'post-acute care AI', 'Revenue Cycle Management', 'Subsidiary', NULL, NULL, 'https://www.classaction.org/news/lawsuit-unitedhealth-ai-algorithm-nh-predict', true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER_SUBSIDIARY'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-navihealth');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-cigna', 'cigna', 'Cigna', 'cigna', 'cigna.com', 'National health insurer; its PxDx claims-review system is the subject of active litigation (Kisting-Leung v. Cigna, Snyder v. Cigna) alleging bulk algorithmic denial of claims at an average 1.2-second review time.', 'Bloomfield, CT', 1982, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Public', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-cigna');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-evernorth', 'evernorth', 'Evernorth', 'evernorth', 'evernorth.com', 'Cigna''s health services division, encompassing pharmacy benefit management and claims operations tooling.', 'Bloomfield, CT', 2020, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Subsidiary', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER_SUBSIDIARY'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-evernorth');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-elevance', 'elevance-health', 'Elevance Health', 'elevance health', 'elevancehealth.com', 'National health insurer (formerly Anthem); deploys AI-assisted claims and prior-authorization review across its Blue Cross Blue Shield affiliate plans.', 'Indianapolis, IN', 1944, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Public', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-elevance');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-humana', 'humana', 'Humana', 'humana', 'humana.com', 'Medicare Advantage-focused health insurer; subject of Senate subcommittee scrutiny alongside UnitedHealth and CVS/Aetna over AI-driven post-acute care denial rates.', 'Louisville, KY', 1961, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Public', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-humana');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-cvs-aetna', 'cvs-health-aetna', 'CVS Health / Aetna', 'cvs health aetna', 'cvshealth.com', 'CVS Health''s health insurance arm (Aetna); deploys algorithmic prior-authorization and claims review across its Medicare Advantage and commercial plans.', 'Woonsocket, RI', 1853, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Public', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-cvs-aetna');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-centene', 'centene', 'Centene', 'centene', 'centene.com', 'Medicaid-managed-care-focused health insurer deploying AI-assisted utilization management across its state plans.', 'St. Louis, MO', 1984, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Public', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-centene');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-molina', 'molina-healthcare', 'Molina Healthcare', 'molina healthcare', 'molinahealthcare.com', 'Medicaid/Medicare-managed-care insurer using algorithmic review tools in its utilization-management workflow.', 'Long Beach, CA', 1980, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Public', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-molina');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'payer-kaiser', 'kaiser-permanente', 'Kaiser Permanente', 'kaiser permanente', 'kaiserpermanente.org', 'Integrated managed-care insurer and provider; evaluating AI-assisted utilization-management tooling within its combined payer-provider model.', 'Oakland, CA', 1945, 'Health Insurance', 'utilization management', 'Revenue Cycle Management', 'Nonprofit', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'PAYER'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'payer-kaiser');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-cohere-health', 'cohere-health', 'Cohere Health', 'cohere health', 'coherehealth.com', 'Prior-authorization AI vendor selling "Cohere Unify" utilization-management automation into health plans; markets high auto-approval-rate claims for its denial/approval decisioning.', 'Boston, MA', 2019, 'Health Insurance', 'prior authorization AI', 'Revenue Cycle Management', 'Series C', '$106M', NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-cohere-health');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-xsolis', 'xsolis', 'XSOLIS', 'xsolis', 'xsolis.com', 'Utilization-review AI vendor (Dragonfly platform) selling predictive medical-necessity and care-level determination tooling to payers and health systems.', 'Franklin, TN', 2008, 'Health Insurance', 'prior authorization AI', 'Revenue Cycle Management', 'Private', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-xsolis');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-waystar', 'waystar', 'Waystar', 'waystar', 'waystar.com', 'Revenue-cycle-management software vendor with AI-assisted claims, denial-management, and prior-authorization automation sold to health systems and payers.', 'Louisville, KY', 2017, 'Health Insurance', 'claims automation AI', 'Revenue Cycle Management', 'Public', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-waystar');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-myndshft', 'myndshft', 'Myndshft', 'myndshft', 'myndshft.com', 'Prior-authorization automation vendor selling real-time eligibility and PA-decisioning AI to providers and payers.', 'Scottsdale, AZ', 2016, 'Health Insurance', 'prior authorization AI', 'Revenue Cycle Management', 'Series B', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-myndshft');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-humata-health', 'humata-health', 'Humata Health', 'humata health', 'humatahealth.com', 'Prior-authorization automation vendor that grew out of Olive AI''s former PA business line, selling AI-driven PA submission and tracking to health systems.', 'Columbus, OH', 2023, 'Health Insurance', 'prior authorization AI', 'Revenue Cycle Management', 'Series A', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-humata-health');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-notable-health', 'notable-health', 'Notable Health', 'notable health', 'notablehealth.com', 'Healthcare AI agent platform automating prior-authorization, intake, and administrative workflows for health systems and payers.', 'San Mateo, CA', 2017, 'Health Insurance', 'prior authorization AI', 'Revenue Cycle Management', 'Series C', '$100M', NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-notable-health');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-akasa', 'akasa', 'AKASA', 'akasa', 'akasa.com', 'Revenue-cycle AI vendor selling automated coding, denial-management, and prior-authorization tooling to health systems.', 'South San Francisco, CA', 2018, 'Health Insurance', 'claims automation AI', 'Revenue Cycle Management', 'Series B', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-akasa');

INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'vendor-anterior', 'anterior', 'Anterior', 'anterior', 'anterior.com', 'Clinical-AI vendor selling automated medical-necessity review and prior-authorization decisioning to payers.', 'New York, NY', 2023, 'Health Insurance', 'prior authorization AI', 'Revenue Cycle Management', 'Series A', NULL, NULL, NULL, true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 'VENDOR'
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'vendor-anterior');

-- Frontier Model enterprise healthcare coverage gap (FM-1, 2026-12-10): the
-- "frameworks.companies" config and WebMonitoringController's sentiment-pipeline
-- anchors list have long covered Amazon Web Services' healthcare platform (AWS
-- Connect Health), but no /directory row existed for it — unlike Anthropic,
-- OpenAI, and Google, which all already have one. Slug matches the existing
-- "amazon-web-services" anchor slug exactly so Framework/Sentiment output
-- joins to this row with no further reconciliation needed.
INSERT INTO healthcare_ai_companies (company_id, slug, name, name_normalized, domain, description, hq_location, founded_year, sector, sub_sector, category, funding_stage, estimated_funding, founders_json, source_urls_pipe, validated, validation_sources_pipe, discovered_at, last_validated_at, defendant_type)
SELECT 'frontier-aws', 'amazon-web-services', 'Amazon Web Services', 'amazon web services', 'aws.amazon.com', 'Cloud infrastructure provider; Amazon Connect Health (launched March 2026) is its agentic-AI healthcare platform for clinical and administrative workflows, positioned to compete with Microsoft''s Dragon Copilot in the doctor''s office.', 'Seattle, WA', 2006, 'Artificial Intelligence', 'enterprise healthcare AI platform', 'Frontier Model Enterprise Healthcare', 'Public', NULL, NULL, 'https://www.geekwire.com/2026/amazon-makes-new-bet-on-healthcare-ai-challenging-microsoft-in-the-doctors-office/', true, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, NULL
WHERE NOT EXISTS (SELECT 1 FROM healthcare_ai_companies WHERE company_id = 'frontier-aws');

-- Payer/prior-authorization AI litigation vertical: the 2 real, well-documented
-- active cases (not LLM-invented) so /payer-litigation has content immediately
-- rather than waiting on the classifier scheduler to find and propose them.
INSERT INTO payer_litigation_events (case_id, case_caption, court, filing_date, case_number, plaintiff, defendant, defendant_type, ai_system_name, alleged_error_rate, claims_at_issue, case_status, source_url, source_title, notes, article_id, created_at, updated_at)
SELECT 'case-lokken-unitedhealth', 'Lokken v. UnitedHealth Group', 'U.S. District Court, District of Minnesota', DATE '2023-11-14', '0:23-cv-03514', 'Estate of Gene B. Lokken, et al.', 'UnitedHealth Group', 'PAYER', 'nH Predict', 90.0, 'Systematic algorithmic denial of post-acute care coverage for Medicare Advantage enrollees; amended complaint filed April 2024; discovery ongoing under a March 2026 order.', 'CERTIFICATION_SOUGHT', 'https://www.classaction.org/news/lawsuit-unitedhealth-ai-algorithm-nh-predict', 'Lawsuit: UnitedHealth AI Algorithm (nH Predict) Denies Necessary Care to Elderly Patients', 'Seeded as a known, well-documented active case — not LLM-proposed.', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM payer_litigation_events WHERE case_id = 'case-lokken-unitedhealth');

INSERT INTO payer_litigation_events (case_id, case_caption, court, filing_date, case_number, plaintiff, defendant, defendant_type, ai_system_name, alleged_error_rate, claims_at_issue, case_status, source_url, source_title, notes, article_id, created_at, updated_at)
SELECT 'case-kistingleung-cigna', 'Kisting-Leung v. Cigna / Snyder v. Cigna', 'E.D. California / D. Connecticut', NULL, NULL, 'Kisting-Leung, et al.; Snyder, et al.', 'Cigna', 'PAYER', 'PxDx', NULL, 'Bulk algorithmic review and denial of claims via the PxDx system at an average 1.2-second review time; class certification motion filed October 2026 covering an estimated 1.4M California class / 3M+ nationwide class.', 'CERTIFICATION_SOUGHT', 'https://www.propublica.org/article/cigna-pxdx-medical-health-insurance-rejection-claims', 'How Cigna Saves Millions by Having Its Doctors Reject Claims Without Reading Them', 'Seeded as a known, well-documented active case — not LLM-proposed.', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM payer_litigation_events WHERE case_id = 'case-kistingleung-cigna');
