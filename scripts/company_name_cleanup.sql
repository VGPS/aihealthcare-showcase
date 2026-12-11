-- One-time cleanup: canonicalize free-text company names already persisted
-- before CompanyAliasResolver existed (2026-12-11). Matches the same alias
-- groups as CompanyAliasResolver.java. Idempotent — safe to re-run.
BEGIN;

-- Amazon Web Services family
UPDATE frontier_claims SET company = 'Amazon Web Services'
  WHERE lower(regexp_replace(company, '[^a-z0-9]+', ' ', 'gi')) IN
    ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health')
  AND company <> 'Amazon Web Services';

UPDATE liability_incidents SET defendant = 'Amazon Web Services'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN
    ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health')
  AND defendant <> 'Amazon Web Services';

UPDATE payer_litigation_events SET defendant = 'Amazon Web Services'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN
    ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health')
  AND defendant <> 'Amazon Web Services';

UPDATE deal_signals SET company_name = 'Amazon Web Services'
  WHERE lower(regexp_replace(company_name, '[^a-z0-9]+', ' ', 'gi')) IN
    ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health')
  AND company_name <> 'Amazon Web Services';

UPDATE deal_signals SET counterparty_name = 'Amazon Web Services'
  WHERE lower(regexp_replace(counterparty_name, '[^a-z0-9]+', ' ', 'gi')) IN
    ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health')
  AND counterparty_name <> 'Amazon Web Services';

-- OpenAI
UPDATE frontier_claims SET company = 'OpenAI'
  WHERE lower(regexp_replace(company, '[^a-z0-9]+', ' ', 'gi')) IN ('openai','open ai')
  AND company <> 'OpenAI';

UPDATE liability_incidents SET defendant = 'OpenAI'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN ('openai','open ai')
  AND defendant <> 'OpenAI';

UPDATE payer_litigation_events SET defendant = 'OpenAI'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN ('openai','open ai')
  AND defendant <> 'OpenAI';

UPDATE deal_signals SET company_name = 'OpenAI'
  WHERE lower(regexp_replace(company_name, '[^a-z0-9]+', ' ', 'gi')) IN ('openai','open ai')
  AND company_name <> 'OpenAI';

UPDATE deal_signals SET counterparty_name = 'OpenAI'
  WHERE lower(regexp_replace(counterparty_name, '[^a-z0-9]+', ' ', 'gi')) IN ('openai','open ai')
  AND counterparty_name <> 'OpenAI';

-- NVIDIA
UPDATE frontier_claims SET company = 'NVIDIA'
  WHERE lower(regexp_replace(company, '[^a-z0-9]+', ' ', 'gi')) = 'nvidia'
  AND company <> 'NVIDIA';

UPDATE liability_incidents SET defendant = 'NVIDIA'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) = 'nvidia'
  AND defendant <> 'NVIDIA';

UPDATE payer_litigation_events SET defendant = 'NVIDIA'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) = 'nvidia'
  AND defendant <> 'NVIDIA';

UPDATE deal_signals SET company_name = 'NVIDIA'
  WHERE lower(regexp_replace(company_name, '[^a-z0-9]+', ' ', 'gi')) = 'nvidia'
  AND company_name <> 'NVIDIA';

UPDATE deal_signals SET counterparty_name = 'NVIDIA'
  WHERE lower(regexp_replace(counterparty_name, '[^a-z0-9]+', ' ', 'gi')) = 'nvidia'
  AND counterparty_name <> 'NVIDIA';

-- IBM
UPDATE frontier_claims SET company = 'IBM'
  WHERE lower(regexp_replace(company, '[^a-z0-9]+', ' ', 'gi')) = 'ibm'
  AND company <> 'IBM';

UPDATE liability_incidents SET defendant = 'IBM'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) = 'ibm'
  AND defendant <> 'IBM';

UPDATE payer_litigation_events SET defendant = 'IBM'
  WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) = 'ibm'
  AND defendant <> 'IBM';

UPDATE deal_signals SET company_name = 'IBM'
  WHERE lower(regexp_replace(company_name, '[^a-z0-9]+', ' ', 'gi')) = 'ibm'
  AND company_name <> 'IBM';

UPDATE deal_signals SET counterparty_name = 'IBM'
  WHERE lower(regexp_replace(counterparty_name, '[^a-z0-9]+', ' ', 'gi')) = 'ibm'
  AND counterparty_name <> 'IBM';

COMMIT;
