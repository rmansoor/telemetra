# MCP production storage security

2026-11-25. CWTM-116; release gate CWTM-109 remains open.

Use separate NOLOGIN PostgreSQL privilege groups with individually provisioned
SCRAM login identities: grant reader, grant management, master-key rewrap, audit
INSERT, audit lookup, audit purge and backup. Migration/restore uses a distinct
schema owner unavailable to the serving process. Runtime never migrates. Tenant
and actor authorization remains application enforced; these service roles are
not per-tenant SQL isolation or protection from a compromised privileged operator.

The chosen deployment secret store for this package is a host-provisioned private
read-only directory, with a separate keyring file and per-operation directories.
Only runtime read/insert credentials and its decrypt keyring reach the serving
mount. Migration, rotation, backup identities and backup-encryption key are kept
outside that mount. Managed vault integration and host access approval remain
site-specific work; no vault deployment is claimed.

Master-key rotation re-encrypts bounded batches in one transaction, using existing
AES-256-GCM grant-bound AAD. It never changes grant identity, approved scopes,
version, credential reference or native credential. Native-key replacement still
uses the approved management flow, increments grant version and invalidates the
old reference. Invalid ciphertext aborts the full rewrap batch. Keep old decrypt
keys during rollout/rollback and while any retained backup needs them.

Back up the two schemas with PostgreSQL custom archives under a read-only backup
identity; independently seal the archive using a versioned AES-256-GCM envelope.
The offline helper authenticates before writing plaintext, bounds archives to
256 MiB and refuses output overwrite. Backup keys are separate from grant keys.
Restore trusted archives into a fresh isolated database using a migration/restore
identity and a single transaction. Reapply role policy and reconcile post-snapshot
revocations/rotations before admitting clients; snapshots can resurrect old grants.
No archive is automatically restored or copied off-host.

[Operator runbook](../testing/mcp-storage-security.md) ·
[Verification](../verification/mcp-storage-security.md).

Sources: PostgreSQL [privileges](https://www.postgresql.org/docs/17/sql-grant.html)
and [consistent custom archives](https://www.postgresql.org/docs/17/app-pgdump.html),
Node [authenticated encryption](https://nodejs.org/docs/latest-v22.x/api/crypto.html).
