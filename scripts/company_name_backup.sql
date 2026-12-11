-- One-time pre-cleanup backup: dump rows that will be touched by
-- company_name_cleanup.sql. Idempotent, read-only.
\copy (SELECT id, company FROM frontier_claims WHERE lower(regexp_replace(company, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm')) TO '/tmp/company_cleanup_backups/frontier_claims_20261211.csv' WITH CSV HEADER

\copy (SELECT incident_id, defendant FROM liability_incidents WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm')) TO '/tmp/company_cleanup_backups/liability_incidents_20261211.csv' WITH CSV HEADER

\copy (SELECT case_id, defendant FROM payer_litigation_events WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm')) TO '/tmp/company_cleanup_backups/payer_litigation_events_20261211.csv' WITH CSV HEADER

\copy (SELECT signal_id, company_name, counterparty_name FROM deal_signals WHERE lower(regexp_replace(company_name, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm') OR lower(regexp_replace(coalesce(counterparty_name,''), '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm')) TO '/tmp/company_cleanup_backups/deal_signals_20261211.csv' WITH CSV HEADER
