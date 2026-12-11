SELECT s.page_slug, s.article_id, a.title, a.url, a.source_name
FROM wiki_source_refs s
JOIN news_articles a ON a.article_id = s.article_id
WHERE s.page_slug IN ('hipaa-llm-vendor-compliance','ai-tension-healthcare-patent-fda-hipaa');
