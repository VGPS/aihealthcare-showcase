SELECT 'frontier_claims' t, company c, count(*) FROM frontier_claims WHERE lower(regexp_replace(company, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm') GROUP BY company
UNION ALL
SELECT 'liability_incidents', defendant, count(*) FROM liability_incidents WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm') GROUP BY defendant
UNION ALL
SELECT 'payer_litigation_events', defendant, count(*) FROM payer_litigation_events WHERE lower(regexp_replace(defendant, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm') GROUP BY defendant
UNION ALL
SELECT 'deal_signals(company)', company_name, count(*) FROM deal_signals WHERE lower(regexp_replace(company_name, '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm') GROUP BY company_name
UNION ALL
SELECT 'deal_signals(counterparty)', counterparty_name, count(*) FROM deal_signals WHERE lower(regexp_replace(coalesce(counterparty_name,''), '[^a-z0-9]+', ' ', 'gi')) IN ('aws','amazon','amazon web services','amazon aws','amazon connect health','amazon health','aws health','openai','open ai','nvidia','ibm') GROUP BY counterparty_name;
