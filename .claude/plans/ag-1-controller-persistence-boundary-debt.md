# AG-1 — Controller → Persistence Boundary Debt (Evaluation)

> Status: **evaluation only — no code changed by this doc.** Surfaced as a side effect
> of the arch-guard sweep run against the PAY-1/platform-stats changeset (2026-12-06).
> Filed as its own slice per standing instruction to track pre-existing debt separately
> rather than silently fixing or silently ignoring it.

## Finding 1 — `web/controller/*` importing `infrastructure/persistence/*` directly

`docs/architecture.md`'s dependency rule: `web → application + api` — web must never import
raw JPA entities/repositories from `infrastructure/persistence`. The arch-guard check has a
"documented known-debt" list it treats as pre-existing and doesn't fail on. Re-verified by
direct grep (not just trusting the agent's first pass) — **13 controllers** total currently
violate the rule, **4 of which are undocumented** (not on the known-debt list anywhere):

| Controller | Status | Imports |
|---|---|---|
| `HomeController.java` | **undocumented** | `HealthcareAiCompanyEntity`, `HealthcareAiCompanyRepository`, `StateLawEntity`, `StateLawRepository`, `WikiPageIndexView`, `WikiPageRepository` |
| `SeoController.java` | **undocumented** | `HealthcareAiCompanyEntity`, `HealthcareAiCompanyRepository`, `StateLawEntity`, `StateLawRepository`, `TrendSnapshotEntity`, `TrendSnapshotRepository`, `WikiPageEntity`, `WikiPageRepository` |
| `StateLawController.java` | **undocumented** | `HealthcareAiCompanyEntity`, `HealthcareAiCompanyRepository`, `WikiPageIndexView`, `WikiPageRepository` |
| `PublicCompanyController.java` | **undocumented** (missed by the first arch-guard pass — found via direct grep while drafting this doc) | `StateLawEntity`, `StateLawRepository`, `WikiPageIndexView`, `WikiPageRepository` |
| `AdminWikiGapController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository`, `WikiGapItemEntity`, `WikiGapRunEntity` |
| `CompanyProfileController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository` |
| `LegalTimelineController.java` | documented known-debt | `PayerLitigationEventEntity`, `PayerLitigationEventRepository`, `RegulatoryEventEntity`, `RegulatoryEventRepository` |
| `SentimentDashboardController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository` |
| `WebMonitoringController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository`, `PageContentHashEntity`, `PageContentHashRepository` |
| `WikiGapAnalysisController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository`, `WikiGapItemEntity`, `WikiPageEntity`, `WikiPageRepository` |
| `WikiController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository`, `WikiContradictionEntity`, `WikiContradictionRepository`, `WikiPageEntity`, `WikiPageIndexView`, `WikiPageRepository`, `WikiPageRevisionEntity`, `WikiPageRevisionRepository` |
| `WatchlistController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository` |
| `WikiCompilationController.java` | documented known-debt | `NewsArticleEntity`, `NewsArticleRepository`, `WikiDeduplicationService` |

### Why this happened (likely root cause, not verified against commit history)

Every one of these is a **read-only query need that has no existing outbound port method** —
e.g. "give me the wiki page count for the SEO sitemap," "give me the 5 most recent state law
changes for the homepage." The path of least resistance for a one-off dashboard/SEO read is
to autowire the JPA repository straight into the controller rather than add a new method to
an existing port (or create a new one) purely to satisfy the architecture boundary. The
`HealthcareAiCompanyPort`/`ArticleStoragePort.countAll()` additions in the platform-stats
slice are the *correct* version of this pattern — a port method added because the domain
layer needed it, not a bypass.

### Remediation options (pick one, not scoped/decided yet)

1. **Full remediation** — add the missing outbound port methods (e.g.
   `WikiPageQueryPort.countAll()`, `StateLawPort.findRecent(n)`, etc.) and route all 13
   controllers through them instead of the repository. Correct, but non-trivial: ~13 files,
   touches `WikiQueryPort`, a new `StateLawPort` method, `TrendSnapshotPort` (if one exists —
   not confirmed), plus `HealthcareAiCompanyPort`. Real risk of scope creep since some of
   these reads (e.g. SEO sitemap generation) may need repository-level queries (`findAll`,
   pagination, projections) that don't map cleanly onto the existing domain-facing port
   methods without adding query-specific methods that only a controller would ever call —
   i.e. some "violations" may be reads so UI/SEO-specific that a port method would just be a
   pass-through with no other caller, which arguably defeats the purpose of the boundary.
2. **Document and freeze** — formally add all 13 to the arch-guard's known-debt list (the
   check spec apparently already has 9 of them; this would bring it current) with a rule that
   **no new controller may be added to the list** — any future violation blocks the PR. Zero
   code risk, stops the bleeding, defers the cleanup.
3. **Targeted remediation** — fix only the 4 undocumented ones (`HomeController`,
   `SeoController`, `StateLawController`, `PublicCompanyController`) now, since those are
   actively-trafficked public-facing pages (home, SEO sitemap, state law registry, company
   directory) where a boundary leak is more consequential than the 9 already-accepted
   admin/wiki-internal tools, and leave the documented 9 for a later full-remediation pass.

**Recommendation:** Option 3, then option 2 for the remaining 9 — lowest risk/effort ratio,
closes the newest and highest-traffic gaps first, and stops new undocumented debt from
accumulating without requiring a large all-at-once refactor.

---

## Finding 2 — Java Streams usage (re-evaluated as **not actually debt**)

The arch-guard check's own spec still enforces "no Streams in production code" as a hard
rule, and a full-project grep turns up dozens of pre-existing `.stream()`/`.parallelStream()`
calls across `domain/service`, `infrastructure/*`, and `web/controller/*`.

However: **`docs/CONVENTIONS.md` Section 3 (updated 2026-09-02) already supersedes this.**
Streams are explicitly permitted in new code going forward; existing `for` loops are not
required to be retroactively converted, and the convention explicitly says not to convert an
existing loop to a stream as a drive-by change while touching nearby code.

**Conclusion: no remediation needed.** The only action item is a documentation fix — the
arch-guard check definition (wherever its "no Streams" rule is defined/described) should be
updated to either (a) drop the rule entirely since CONVENTIONS.md supersedes it, or (b)
scope it to flag only files with **zero** existing streams that introduce a *first* stream
pre-2026-09-02 pattern — which is moot, since the rule's entire purpose was pre-convention-
change discipline that convention change already retired. Recommend simply removing "no
Streams" from the arch-guard check list and noting the supersession in this doc for anyone
who finds the discrepancy later.

---

## Next step

Not scheduled. This doc exists so the decision (and the 4 newly-found undocumented
violations) aren't lost. Pick it up as its own slice when there's appetite for either
Option 3 (targeted fix) or Option 2 (freeze + document) above.
