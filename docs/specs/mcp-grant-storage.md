# Persistent MCP grants and encrypted credentials

2026-10-29. CWTM-110, dependency of CWTM-72; production gate CWTM-109 remains open.
Original implementation, extension-only. No baseline migration, feature, listener
or existing identity-provider/client configuration is changed by this increment.

## Operation and scope

Use PostgreSQL in a separate `telemetra_mcp` schema, with explicit migration
command and parameterized queries. Grant and credential changes share one DB
transaction/connection. Reads do not cache permissions or credentials. Persist
issuer/subject/client/resource/user/tenant identity immutably, grant version,
pending/active/revoked status, expiry, approved scopes, proposer and approver.
Fresh proposals have no usable credential and cannot authorize MCP calls.

Administrative proposal requires a current authenticated tenant-admin platform
account. Verify the target persisted user through the platform API: same tenant,
non-public tenant admin or customer user. Approval requires the target user's
current platform token and an existing native API key that authenticates as that
same user/tenant. Record approval only after both credentials are independently
verified. This supplies an authenticated explicit approval service/CLI workflow;
it does not replace the external OAuth authorization-server consent screen.
No implicit user creation, email linkage, token issuance or self-service key
creation is provided. Restricted users can approve with an administrator-issued
key; their read-only API restriction is not widened.

Proposal identity fields/scopes/expiry cannot be edited. A different identity or
broader scope requires a new proposal/approval. Versioned credential rotation
requires the same user's authentication and a verified replacement key; it
increments version and changes credential reference atomically, rejecting stale
compare-and-set versions. Revoke by owner or same-tenant admin is permanent,
increments version and deletes encrypted credentials transactionally. No re-enable.
Old credential references stop resolving after rotation/revoke. Revocation does
not revoke the underlying platform key, which may serve other legitimate uses.
Pending expiry and total lifetime are bounded; inspection returns metadata only.

## Encryption and constraints

AES-256-GCM via Node crypto, fresh random 96-bit IV and 128-bit authentication
tag per encryption. Keyring is supplied outside PostgreSQL/source through the
operator's secret environment; one active key ID plus retained decryption keys.
Require exact 32-byte keys and safe bounded key IDs. Never auto-generate a master
key in application startup or store it beside ciphertext. Missing/wrong key,
modified ciphertext/tag/IV or swapped context fails closed with a generic error.
AAD binds format version, grant ID, tenant ID, user ID, grant version and random
credential reference. No plaintext native key, platform token or MCP bearer is
stored or returned by management operations/logs. Runtime secret resolution alone
decrypts, after a fresh active/unexpired grant check and matching reference.

DB checks/triggers enforce immutable identity/proposal fields, valid lifecycle,
monotonic version and approved-owner identity. Row locks serialize approve/rotate/
revoke. Grant + credential + metadata-only lifecycle event are committed together;
event failure rolls back the mutation. DB owner/superuser can bypass controls;
production must separate migration, management and read-only runtime roles.
This increment does not claim tamper-proof compliance audit or full role hardening.

## Delivery and tests

Standalone service/repository and explicit CLI, no management HTTP routes/UI or
automatic migrations. CLI reads secret-bearing request JSON from stdin, never
command-line args, and emits only safe metadata/errors. Require explicit feature
enablement and DB/keyring configuration. HTTPS platform API normally required;
explicit loopback HTTP is for retained local QA only. Migration is an operator
action; failure does not alter existing platform tables.

Test encryption tampering/context swap/key rotation; actual PostgreSQL persistence
across repository instances, immutable identity/lifecycle SQL, stale/concurrent
rotation, revoked secret denial and transaction rollback. Test authenticated admin,
owner approval, wrong-user/key and cross-tenant denial. Integrate persistent grants
and encrypted secrets with the signed-token MCP handler and verify current grant
revocation. Use only a disposable QA schema and preserve existing identities.

Not in scope: public listener, real IdP/PKCE/browser consent, master-key KMS/HSM,
automated re-encryption, backup/HA certification, frontend grant management,
production release or complete durable request/compliance audit.

Primary sources: [node-postgres transactions](https://node-postgres.com/features/transactions),
[Node crypto](https://nodejs.org/docs/latest-v22.x/api/crypto.html),
[PostgreSQL 17 triggers](https://www.postgresql.org/docs/17/sql-createtrigger.html),
local Apache Telemetra user/key APIs and the original MCP remote authorization spec.
No upstream ThingsBoard 4.4+/PE source/artifacts used.
