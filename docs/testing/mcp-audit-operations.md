# Operate tenant-scoped audit lookup and retention

2026-11-01. CWTM-114. Locally verified and awaiting review; not activated or
migrated in the retained pilot/soak. The interface is an operator CLI/service,
not a new end-user screen, MCP tool or public management endpoint.

## Access and private configuration

Use a current native Telemetra tenant-administrator access token. The service
calls the configured platform `/api/auth/user` on every invocation and derives
tenant/user IDs; customer, system, public and incomplete-auth principals are
rejected. Knowing another tenant's request or plan ID does not grant access.

Set the CWTM-113 audit environment privately: `TELEMETRA_MCP_ENABLED=true`,
`TELEMETRA_MCP_AUDIT_ENABLED=true`, `TELEMETRA_MCP_AUDIT_DATABASE_URL` and
`TELEMETRA_URL` (trusted platform HTTPS origin). Migrate explicitly using
`node tools/audit.mjs migrate`; never migrate automatically on startup. This
migration adds retention-plan and maintenance-receipt tables to the separate
MCP audit schema. No retained database is migrated by QA.

Use distinct DB identities/connections:

| Operation | Required schema/table privileges |
| --- | --- |
| Audit ingestion | Schema USAGE; events INSERT |
| Tenant lookup | Schema USAGE; events SELECT |
| Preview/purge | Schema USAGE; events SELECT/DELETE; retention_plans SELECT/INSERT/UPDATE; maintenance_actions INSERT |
| Migration | Separate schema/object owner; do not use this identity for runtime/support |

Minimal lookup and maintenance privileges were tested with temporary NOLOGIN
roles. Environment-specific role accounts, secret delivery and deployment remain
CWTM-116. Event UPDATE remains prohibited. DB identities are trusted operational
credentials: application-native authentication and fixed tenant predicates enforce
the tenant boundary; these privileges alone are not per-tenant database RLS.

## Query a support case

Keep request files owner-only. Tokens belong in stdin/private files, not command
arguments, chat messages or shared logs. From the MCP package directory:

```sh
node tools/audit.mjs query < /secure/private/audit-query.json
```

Example JSON (replace the token and select the appropriate UTC epoch-ms window):

```json
{
  "accessToken": "<native tenant-admin token>",
  "input": {"fromTs": 1793491200000, "toTs": 1793577600000, "limit": 25}
}
```

`fromTs` is inclusive and `toTs` exclusive; the maximum window is 31 days.
Optional filters: `requestId`, `correlationId`, `tool`, `outcome`, `kind`; IDs must
be UUIDs and tool/outcome/kind values must be documented fixed categories.
Limit is 1–100. Tenant/user selection, SQL, URLs and unknown properties reject.

Results contain existing redacted audit metadata, `hasNext` and `nextCursor`.
For another page, use the same filters/limit plus that cursor. Cursors are bound
to tenant and filters and are pagination state, not authorization credentials.
Ordering is ascending timestamp/event UUID. Concurrent ingestion/retention can
change later pages; this is not a snapshot export. Every page reauthenticates and
repeats the tenant predicate. Anonymous/unattributed events are excluded, including
initial receipt records without verified tenant attribution. A foreign request
ID returns no events rather than disclosing another tenant's records.

## Explicit retention preview and purge

There is **no default retention duration**. The policy owner must set an approved
integer `TELEMETRA_MCP_AUDIT_RETENTION_DAYS` (1–3650) and explicitly enable
`TELEMETRA_MCP_AUDIT_MAINTENANCE_ENABLED=true`. The range is a configuration bound,
not a recommended/contractual policy. Query does not require maintenance enabled.
Use the maintenance DB identity separately from ingestion/lookup credentials.

Preview request: `{"accessToken":"<native tenant-admin token>","input":{}}`.

```sh
node tools/audit.mjs preview < /secure/private/audit-preview.json
```

Preview does not delete events. It persists a plan containing actor, tenant,
configured days, cutoff, eligible count and 15-minute expiry. Review the returned
cutoff/count. The count is an estimate at preview time, not a locked snapshot.

To execute one reviewed batch, supply the returned `planId`, `batchSize` (1–1000,
default 100) and explicit confirmation:

```json
{
  "accessToken": "<native tenant-admin token>",
  "input": {
    "planId": "<UUID from preview>",
    "batchSize": 100,
    "confirmation": "purge-expired-audit"
  }
}
```

```sh
node tools/audit.mjs purge < /secure/private/audit-purge.json
```

Only own-tenant events strictly older than cutoff are eligible; events at cutoff,
newer events, foreign-tenant events and unattributed events survive. The service
reauthenticates, locks the plan and validates actor/tenant, expiry, current policy
and cutoff. One transaction deletes at most the batch size, consumes the plan and
inserts an immutable maintenance receipt. Receipt-write failure rolls back both
deletion and plan use. A consumed/expired/foreign/policy-changed plan rejects;
request a new preview for another batch. Competing plans can select overlapping
rows and delete fewer than their batch limit; there is no unbounded automatic loop.

Deletion is permanent in the live audit table. A backup may still contain older
events; backup expiry/restore and legal-hold requirements need their own approved
policy. Do not treat retention as deletion from every copy. Maintenance plans and
receipts are retained separately; this command does not purge them. Unattributed
platform-event retention and administrative access auditing need deployment-level
policy/roles; no global customer-facing purge authority is introduced here.
If execution is interrupted after commit, investigate its durable receipt before
starting further batches; retrying a consumed plan cannot delete again.

## Safe errors and verification

- `ACCESS_DENIED`: token/account/role is not eligible; verify the native admin
  identity and configured platform origin.
- `AUDIT_INVALID_ARGUMENTS`: fix filters/cursor/confirmation; no caller scope or SQL.
- `AUDIT_RETENTION_DISABLED`: approved policy or explicit maintenance enablement is
  missing/invalid; do not invent a policy to bypass it.
- `AUDIT_PREVIEW_INVALID`: obtain a new preview using the same authorized actor.
- `AUDIT_UNAVAILABLE`: DB permissions/availability/transaction failed safely;
  inspect safe operator diagnostics. No raw DB error or token is returned.

Reports/query outputs contain account UUID metadata. Use approved support
channels and never include the input token. Real QA command (platform root):

```sh
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/audit-operations-qa.mjs --run
```

It authenticates real dedicated fixture tenant admins/customer, seeds only random
schema data, uses temporary NOLOGIN roles and cleans up its schema/roles. It does
not migrate/purge retained audit data or change the soak. Safe ignored report:
`telemetra-ext/target/live/mcp-audit-operations-report.json`.
