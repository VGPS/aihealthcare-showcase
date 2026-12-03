# Slice LT-2 — Defendant Type, Authorized-Scope Field, Public Disclaimer

> Status: Implemented 2026-12-03
> Builds on LT-1 (AI Liability Incident Tracker).

## Origin

Feedback from a LinkedIn AI Governance contact reviewing the public `/liability`
registry. Five suggestions were made; three were accepted for implementation
(the other two — state AG/medical board regulator values, and a MEDIUM-tier
re-review workflow — were judged either already supported by the existing
free-text `court` field or out of scope for this slice; see conversation log).

## Scope

1. **Defendant type.** The `defendant` field was free text only, with no
   structured distinction between a vendor, a health system, and an individual
   clinician — despite clinician-level accountability being a real and
   distinct liability pattern from vendor liability. Added a `DefendantType`
   enum (`VENDOR`, `HEALTH_SYSTEM`, `INDIVIDUAL_CLINICIAN`, `OTHER`) as a new
   nullable field on `LiabilityIncident`, filterable on the public registry
   the same way `incidentType`/`harmType`/`status` already are.

2. **Authorized-scope field.** Added `authorizedScope` (nullable `String`) —
   what the deploying organization claimed the AI was authorized to do. Even
   "unknown" is a meaningful signal: most of the registry's existing categories
   (Documentation Trap, Delayed Care) are authorization failures that look like
   model failures. This field surfaces the upstream authorization gap directly
   on each incident record.

3. **Public disclaimer.** Added a visible disclaimer block at the top of
   `/liability` stating: (a) this registry indexes public filings and is not
   itself a legal determination of liability, and (b) confidential settlements
   never reaching a public filing mean the registry is a floor, not a ceiling,
   on actual incident volume.

## Explicitly deferred (from the same feedback)

- **State AG / medical board regulator values** — not implemented as a
  structured field. The existing `court` field is free text and already
  accepts any regulator description; no schema change needed unless/until a
  filterable regulator-type breakdown is wanted.
- **MEDIUM-tier re-review workflow** — the LLM classifier already gates on
  `confidence` (HIGH/MEDIUM proceed to `PENDING_REVIEW`, LOW is dropped), but
  confidence is not persisted on the incident and there is no scheduled
  re-review job. Deferred: a scheduled re-review cron is a heavier addition
  than this slice's budget, and the existing `PENDING_REVIEW` → human-approval
  gate already prevents unconfirmed records from reaching the public page
  unreviewed.

## Implementation (follows the CT-2 field-addition precedent — no Flyway,
`ddl-auto: update`, nullable columns only, no `data.sql` change needed)

| Layer | File | Change |
|---|---|---|
| domain | `DefendantType.java` | new enum |
| domain | `LiabilityIncident.java` | +2 nullable fields appended at end of record |
| infrastructure/persistence | `LiabilityIncidentEntity.java` | +2 `@Column`s |
| infrastructure/persistence | `LiabilityIncidentAdapter.java` | `toEntity`/`toDomain` mapping, truncate constant |
| infrastructure/ai | `LiabilityClassificationAdapter.java` | extended `ClassificationResponse` DTO |
| infrastructure/ai | `prompts/liability-classify.txt` | extraction instructions for both new fields |
| web | `LiabilityTrackerController.java` | new `@RequestParam`s on `add()`/`update()`, threaded through `approve()` |
| web | `LiabilityController.java` | `defendantType` filter param + model attributes |
| templates | `liability-admin.html`, `liability-edit.html` | new form fields |
| templates | `liability-public.html` | disclaimer block, defendant-type filter pills, authorized-scope detail field |
| tests | 4 existing Liability test files + new `DefendantTypeTest.java` | constructor arity fixes + new-field assertions |

## Why these three, in this order

Disclaimer and authorized-scope are pure additive changes with zero migration
risk and immediate credibility/narrative payoff. Defendant type requires the
same ripple (record → entity → adapter → controllers → templates → tests) as
the other two, so it was done in the same pass rather than a separate slice.
