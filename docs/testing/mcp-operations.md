# MCP operations runbook: disable, rollback and incidents

For operators of the production MCP runtime (CWTM-119). Every procedure here is
exercised by `telemetra-ext/mcp-server/tools/operations-qa.mjs --run` on fresh
disposable fixtures (its own PostgreSQL container, TLS, issuer and backend). It
never touches a retained deployment. Results go to the owner-only
`telemetra-ext/target/live/mcp-operations-report.json`.

Last verified: 2026-12-05, 8/8 checks passed (extension `main` after 0.2.0).

## Principles

- **MCP is off by default.** The runtime starts only with
  `TELEMETRA_MCP_ENABLED=true` and a valid configuration.
- **Fail closed.** If the grant database, the audit store or the platform is
  unavailable, the runtime stops serving tool data and reports not-ready.
  Liveness stays up so orchestrators don't restart-loop it.
- **Disable is not revocation.** Disabling stops all access. It leaves grants
  and audit records untouched, so re-enabling restores access for grants that
  are still approved and unexpired.
- **Revocation is final.** A revoked grant cannot be re-approved; its encrypted
  credential is deleted. No restart, rollback or migration restores it.
- **Schema changes are forward-only and additive.** Migrations use
  `IF NOT EXISTS`, run in one transaction under an advisory lock, and are safe
  to re-run. There are no down-migrations; never restore an older schema over
  a newer one.

## Disable MCP

1. Stop the runtime (for the container: `docker stop -t 10 <container>`; the
   entrypoint handles SIGTERM).
2. Set `TELEMETRA_MCP_ENABLED=false`, or remove it, so it can't start again by
   accident.
3. Confirm the listener is closed and the readiness endpoint no longer answers.

**What to expect.** Open client sessions fail on their next call. Grants and
audit records are unchanged. *Verified: "Disable" check.*

**To cut off a specific user or agent** (rather than everyone), revoke their
grant instead. It takes effect on the next call of an open session, without a
restart. *Verified: "Revocation" check.*

## Re-enable MCP

1. Set `TELEMETRA_MCP_ENABLED=true` and start the runtime.
2. Wait for `GET /health/ready` to return 200.

**What to expect.** Clients with an approved, unexpired grant and token work
again. Revoked or expired grants stay refused. *Verified: "Re-enable" check.*

## Upgrade

1. Take a backup (see the [storage security runbook](mcp-storage-security.md)).
2. Run the maintenance image to apply migrations. It opens no listener.
3. Start the new runtime image and wait for readiness.

**If the migration fails or is skipped**, the runtime refuses to start: it
never serves from an unmigrated or partly migrated schema. A failed migration
rolls back as one transaction. Fix the cause and re-run the maintenance image.
*Verified: "Upgrade failure" check.*

## Roll back an upgrade

1. Stop the new runtime.
2. Start the previous runtime image with its previous configuration and keyring.
3. Don't restore an older database backup to undo a migration. Schema changes
   are additive, so the previous image runs against the newer schema.

**What to expect.** Revoked grants stay revoked, and deleted credentials stay
deleted. Re-running migrations changes nothing. *Verified: "Migrations" and
"Rollback" checks.*

Restoring a database backup is a separate, deliberate recovery action, not part
of an application rollback. It can bring back grants revoked after the backup
was taken: after a restore, re-apply those revocations from the audit record.

## Incidents

| Situation | What the runtime does | Operator action |
|---|---|---|
| Grant/audit database down | Not ready (503), tool data refused, liveness kept | Restore the database; the runtime recovers on its own at the next probe. *Verified: "Database outage" check* |
| Audit write failing | Tool data suppressed (`AUDIT_UNAVAILABLE`), not ready | Fix the audit store; readiness recovers (CWTM-113/115 evidence) |
| Platform/backend unreachable | Not ready, data gated | Restore the platform; recovers on its own (CWTM-115 evidence) |
| Suspected credential compromise | — | Revoke affected grants, rotate the keyring (rewrap), and review audit records |
| Need to stop everything now | — | Disable MCP (above) |

Audit records are preserved through outages, disables, restarts and rollbacks.

## Run the verification

```sh
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/operations-qa.mjs --run
```

Requires Docker. Uses a random free port and a disposable PostgreSQL container,
and removes both afterwards. Safe to run alongside the soak and the QA instance.

## Checks

1. Upgrade failure (schema not migrated) stops startup before the listener opens.
2. Migrations are additive and idempotent; re-running leaves the schema unchanged.
3. Default-off: without `TELEMETRA_MCP_ENABLED=true` the runtime refuses to start.
4. Disable closes the listener and refuses existing clients; grants and audit unchanged.
5. Re-enable restores access only for still-approved grants.
6. Revocation takes effect on the next call and deletes the encrypted credential.
7. Rollback doesn't restore a revoked grant or its ciphertext; it can't be re-approved.
8. Database outage fails closed and recovers automatically; audit records preserved.
