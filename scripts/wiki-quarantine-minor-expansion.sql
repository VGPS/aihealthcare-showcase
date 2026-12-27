-- Quarantine every live wiki page whose faithfulness_status is MINOR_EXPANSION.
-- Written 2026-12-27. NOT YET RUN. Run on EC2 (RDS is private), one transaction.
--
--   psql ... -v ON_ERROR_STOP=1 -f wiki-quarantine-minor-expansion.sql
--
-- Nothing is hard-deleted: every row is copied into the existing wiki_quarantine_* tables
-- first, then removed from the live tables and from vector_store. news_articles is never
-- touched. Restore = copy the rows back (page, refs, revisions, contradictions, vectors).
-- Expected counts on 2026-12-27: 450 pages, 1288 refs, 1937 revisions, 23 contradictions,
-- 450 vectors. The script aborts (ROLLBACK) if the page count differs.

BEGIN;

CREATE TEMP TABLE q_slugs ON COMMIT DROP AS
SELECT slug FROM wiki_pages WHERE faithfulness_status = 'MINOR_EXPANSION';

DO $$
BEGIN
  IF (SELECT count(*) FROM q_slugs) <> 450 THEN
    RAISE EXCEPTION 'expected 450 MINOR_EXPANSION pages, found %', (SELECT count(*) FROM q_slugs);
  END IF;
END $$;

INSERT INTO wiki_quarantine_pages
  (slug, content_markdown, created_at, page_type, related_slugs, revision, tags, title,
   updated_at, last_embedded_revision, faithfulness_note, faithfulness_status, quarantined_at, reason)
SELECT p.slug, p.content_markdown, p.created_at, p.page_type, p.related_slugs, p.revision, p.tags,
       p.title, p.updated_at, p.last_embedded_revision, p.faithfulness_note, p.faithfulness_status,
       now(), 'MINOR_EXPANSION: prose goes beyond its sources; only GROUNDED pages are live (2026-12-27)'
FROM wiki_pages p JOIN q_slugs s ON s.slug = p.slug;

INSERT INTO wiki_quarantine_refs (id, article_id, excerpt, harvested_on, page_slug, source_name)
SELECT r.id, r.article_id, r.excerpt, r.harvested_on, r.page_slug, r.source_name
FROM wiki_source_refs r JOIN q_slugs s ON s.slug = r.page_slug;

INSERT INTO wiki_quarantine_revisions (id, compiled_at, content_markdown, page_slug, revision)
SELECT v.id, v.compiled_at, v.content_markdown, v.page_slug, v.revision
FROM wiki_page_revisions v JOIN q_slugs s ON s.slug = v.page_slug;

INSERT INTO wiki_quarantine_contradictions
  (id, detected_at, new_claim, new_source_ids, page_slug, prior_claim, prior_source_ids)
SELECT c.id, c.detected_at, c.new_claim, c.new_source_ids, c.page_slug, c.prior_claim, c.prior_source_ids
FROM wiki_contradictions c JOIN q_slugs s ON s.slug = c.page_slug;

INSERT INTO wiki_quarantine_vectors (id, content, metadata, embedding)
SELECT v.id, v.content, v.metadata, v.embedding
FROM vector_store v
WHERE v.metadata->>'type' = 'wiki_page' AND v.metadata->>'slug' IN (SELECT slug FROM q_slugs);

DELETE FROM vector_store
WHERE metadata->>'type' = 'wiki_page' AND metadata->>'slug' IN (SELECT slug FROM q_slugs);
DELETE FROM wiki_contradictions   WHERE page_slug IN (SELECT slug FROM q_slugs);
DELETE FROM wiki_page_revisions   WHERE page_slug IN (SELECT slug FROM q_slugs);
DELETE FROM wiki_source_refs      WHERE page_slug IN (SELECT slug FROM q_slugs);
DELETE FROM wiki_pages            WHERE slug      IN (SELECT slug FROM q_slugs);

-- Verify before COMMIT: live = 155, none MINOR_EXPANSION left.
SELECT faithfulness_status, count(*) FROM wiki_pages GROUP BY 1;
SELECT count(*) AS wiki_vectors_left FROM vector_store WHERE metadata->>'type' = 'wiki_page';

COMMIT;
