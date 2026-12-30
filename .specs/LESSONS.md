# LESSONS - auto-maintained by scripts/lessons.py

> Machine-owned. Do NOT hand-edit. Changes are overwritten on the next `lessons.py` write.
> Canonical state lives in `.specs/lessons.json`. Edit lessons only via the script.
> promote_threshold=2 distinct features · window_days=45 · quarantine_threshold=2

## Confirmed (load these at Plan/Checks)

Corroborated across multiple features. Safe to apply as guidance.

_none_

## Candidates (under observation - do NOT load as guidance yet)

Seen once or not yet corroborated. Tracked, not trusted.

### L-001 - Revert only the failed item state on optimistic rollback so concurrent mutations never overwrite sibling items.
- signal: `ac_gap` · recurrence: 1 feature(s) · scope: `frontend-store` · harmful: 0
- features: 14-shopping-lists
- evidence: shopping-lists-store.service.ts:258 (frontend-store)
- last seen: 2026-12-30T15:48:07Z

### L-002 - Annotate every JAX-RS request body parameter with @NotNull alongside @Valid so null bodies return HTTP 400 instead of 500.
- signal: `ac_gap` · recurrence: 1 feature(s) · scope: `backend-rest` · harmful: 0
- features: 14-shopping-lists
- evidence: ShoppingListResource.java:97 (backend-rest)
- last seen: 2026-12-30T15:48:07Z

### L-003 - Reject over-scaled monetary inputs in backend domain validators instead of silently rounding when the frontend rejects them.
- signal: `ac_gap` · recurrence: 1 feature(s) · scope: `domain-validation` · harmful: 0
- features: 14-shopping-lists
- evidence: ShoppingListItem.java:219 (domain-validation)
- last seen: 2026-12-30T15:48:07Z

## Quarantined (failed when applied - ignore)

A confirmed lesson that recurred alongside failure. Kept for the maintainer to review.

_none_
