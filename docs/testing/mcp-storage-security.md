# MCP secrets, roles, rotation and recovery runbook

2026-11-25. CWTM-116. Follow the [deployment guide](mcp-production.md) first.
No retained deployment or production credential is changed by fixture QA.

## Provision identities and secrets

After explicit owner migrations, review and apply
`telemetra-ext/mcp-server/sql/004-production-roles.sql` as database administrator.
It runs transactionally, creates NOLOGIN groups, rejects unsafe preexisting groups
and resets table/column ACLs before granting the intended privileges. Rerun after
schema migrations; it does not grant access to arbitrary future tables. Inspect
existing PUBLIC privileges, group memberships, database ownership and default
privileges in the target installation before accepting the policy.

| Identity/group | Intended access |
| --- | --- |
| Dedicated migration/restore owner | Own the MCP schemas; explicit maintenance only |
| mcp_grant_read | SELECT grants and encrypted credentials |
| mcp_grant_manage | Propose/approve/rotate/revoke grants, insert/delete credentials, append grant events |
| mcp_key_rotation | SELECT grants/credentials; UPDATE only key_id, iv, ciphertext, tag |
| mcp_audit_insert | INSERT audit events only |
| mcp_audit_read | SELECT audit events only |
| mcp_audit_purge | SELECT/DELETE audit events; create/consume plans; INSERT immutable receipts |
| mcp_backup | SELECT the two schemas' tables/sequences only |

Provision separate NOSUPERUSER/NOCREATEDB/NOCREATEROLE/NOREPLICATION/NOBYPASSRLS
SCRAM logins through your database administrator's secret workflow. Grant each
login only its one group, CONNECT to the intended database, and TLS-required
pg_hba access. Do not grant schema ownership, group administration or membership
in other groups. Audit all direct and inherited grants; group policy cannot undo
unrelated privileges on an existing login. Restrict database CREATE/TEMP and
network access according to site policy. Backup is trusted to read encrypted
credentials and audit metadata, so its account and archive remain sensitive.

Provision runtime config mode 0600 and a separate `keyring.json` mode 0600 in a
private directory readable only by the service UID. Choose
`grants.keyringFile: "/run/secrets/mcp/keyring.json"`; do not also supply inline
`keyring`. The JSON shape is `activeKeyId` plus `keys`, mapping immutable key IDs
to base64-encoded 32-byte random keys. Generate values in your approved secret
workflow and write them directly to the private file; never print them. Inline
keyrings remain supported for existing private configs, but the example uses a
separate mounted keyring. Invalid permissions/keyring fail startup safely.

The serving config uses mcp_grant_read and mcp_audit_insert logins only. Give
management, rotation, migration and backup operations separate private mount
directories and short-lived process access. The production image contains no
maintenance command entrypoints. Back up key escrow independently from the
DB/archive, with access control, approval history and tested recovery. Do not
include secret values in process arguments, container environment, logs or tickets.
A path and an opaque key ID are safe operational metadata.

## Rotate a master encryption key

1. Inventory existing credential key IDs using the rotation identity. Record the
   current config/image versions and make an encrypted backup with separately
   escrowed backup/grant keys. Check that every existing row's key is retained.
2. Add a newly generated key under a new ID. Keep all old keys. Distribute the
   combined decrypt keyring to every serving instance first, then restart and
   verify scoped reads/readiness. Set the new active ID in management and rotation
   keyrings so future credentials use it. Do not reuse an existing ID for new bytes.
3. Quiesce grant management during bulk rewrap. Run the reviewed maintenance image
   with a private config containing the mcp_key_rotation login and the combined
   keyring, explicitly overriding its default migration command:

   ```sh
   docker run --rm --read-only --cap-drop ALL --security-opt no-new-privileges:true \
     --mount type=bind,source=/absolute/private/rotation-secrets,target=/run/secrets/mcp,readonly \
     -e TELEMETRA_MCP_ENABLED=true \
     -e TELEMETRA_MCP_CONFIG_FILE=/run/secrets/mcp/config.json \
     telemetra-mcp-maintenance:review node tools/production-rewrap.mjs
   ```

4. Each invocation commits up to 100 rows and logs only the completed count.
   Repeat until zero; check key-ID counts in the database. A failed invocation
   rolls back that batch; previously committed batches remain usable with the
   combined keyring. Investigate missing/corrupt keys without dumping ciphertext
   or secrets. Restart with the new-key-only runtime keyring only after inventory
   and scoped reads pass. Record the operator/action in deployment audit history.
5. During rollback retain both keys and rewrap with the previous active ID, then
   verify reads before removing the newer key from a serving instance. Do not
   destroy old keys until no live row, rollback artifact or retained backup needs
   them. Archive expiry and key escrow retirement must be coordinated explicitly.

Master rewrap leaves grant versions/permissions unchanged. Native API-key rotation
is different: use the existing approved user management flow, verify the new
credential and revoke the old native credential through its platform owner.
Grant rotation increments its version; clients need the corresponding fresh token.
Never rebind issuer/subject/user/tenant or widen scopes to recover from a failure.

## Encrypted backup and restore

Use trusted PostgreSQL 17 `pg_dump -Fc --no-owner --no-acl` restricted to
`telemetra_mcp` and `telemetra_mcp_audit` under mcp_backup. Supply connection
credentials with a private pg_service/pgpass file and `sslmode=verify-full` plus
the approved CA, not connection URLs/passwords in CLI arguments. Schema dumps do
not include cluster roles; preserve reviewed role policy separately. Inspect exit
status and safe warnings. Keep temporary plaintext archives on an encrypted,
private ephemeral filesystem with umask 077. The archive still contains sensitive
audit metadata even though native credentials are encrypted.

Seal the trusted archive with the offline helper and a separate private file
containing one base64-encoded random 32-byte backup key:

```sh
node tools/backup-envelope.mjs seal /private/archive.dump /private/archive.enc /private/backup.key
node tools/backup-envelope.mjs open /private/archive.enc /private/recovery.dump /private/backup.key
```

These paths are relative to an explicit maintenance working directory or its
mounted private files; use absolute filesystem paths as shown. The helper is in
the maintenance image. It refuses archives above 256 MiB and existing output
files. Use an approved streaming backup system for larger datasets; this helper
has bounded in-memory processing. Wrong key/tampering fails without creating
plaintext output. It is not a remote backup service or a scheduler.

Keep the encrypted archive and an integrity/version/key-ID catalog in the approved
backup store; escrow the backup key separately, and preserve the grant keyring
needed at the snapshot time. Delete private plaintext work files after verified
sealing/restoration using the host's approved ephemeral-volume cleanup process.
Never transfer keys with archives. Retention/location/RPO/RTO are site approvals.

For recovery, isolate a NEW database from serving clients. Authenticate the archive
first, review its trusted origin, then run `pg_restore --single-transaction
--no-owner --no-acl` with the restore identity. A PostgreSQL archive executes source
SQL; encryption authenticates possession of a key, not the safety of its source.
Reapply migrations only if compatible with the saved version, then role policy
and separately provisioned logins. Restore the matching grant keyring, verify
certificate trust, schema/grant/audit integrity and scoped reads. Missing old
keys must fail closed; do not issue replacement grants silently.

Before routing any client, reconcile post-snapshot grant revocations, native-key
rotations and provider account changes from the authoritative operational record.
A restored snapshot can contain formerly approved keys that were later revoked.
Validate readiness and user scope after reconciliation. Keep the old deployment
isolated until the recovery decision is approved. This isolated exercise does not
replace the full deployment rollback rehearsal tracked in CWTM-119.

## Reproduce verification

```sh
ui-ngx/target/node/node --test telemetra-ext/mcp-server/test/*.test.mjs
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/storage-security-qa.mjs --run
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/production-qa.mjs --run
```

Build both QA images as described in the deployment guide. All fixture secrets,
TLS certificates, databases and containers are disposable. Reports under ignored
`telemetra-ext/target/live/` contain check names, outcomes and cleanup only.
