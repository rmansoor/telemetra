# Tenant-scoped MCP audit lookup and retention

2026-11-01. CWTM-114; production roles CWTM-116; release gate CWTM-109.

Lookup authenticates a native platform access token on every invocation, requires
an existing non-public tenant administrator, and derives tenant/user UUIDs from
that response. Tenant/user selection, raw SQL and arbitrary filters are rejected.
Customer/system/public/MFA identities cannot use this administrative workflow.
There is no new MCP tool or public management listener/UI in this slice.

Query requires an inclusive start/exclusive end window of at most 31 days;
optional request/correlation UUID, fixed tool/outcome/kind and limit 1–100. Stable
ascending time/UUID keyset pagination returns a filter/tenant-bound cursor, not
an authorization credential. Every SQL page repeats the derived tenant predicate.
Unattributed events are excluded, even if a caller knows their request ID.

Retention has no default period. An operator must explicitly configure days and
enable maintenance, using a separate privileged DB connection. Preview stores a
15-minute single-use plan bound to actor, tenant, current policy and cutoff.
Purge requires that plan plus explicit confirmation, reauthenticates the actor,
revalidates expiry/policy/cutoff, locks the plan and deletes at most 1,000 eligible
own-tenant events strictly older than cutoff in one transaction. A durable purge
receipt and consumed plan commit atomically with deletion; failure rolls back all.
A new preview is required for another batch. No background/scheduled purge occurs.

Maintenance-plan/receipt tables are not deleted by event retention. Their policy,
global unattributed-event maintenance, legal hold/backups and production DB-role
provisioning require deployment/compliance decisions under CWTM-116/CWTM-109.
This is tenant-attributed event retention, not a universal compliance policy.

Validate strict inputs, fresh authorization, foreign-tenant IDs/cursors/plans,
boundary timestamps, pagination, plan expiry/replay/policy change, bounded batches,
concurrent purge, transaction rollback and redaction. Use a random audit schema
and disposable seeded events; do not migrate or purge retained audit/soak data.
