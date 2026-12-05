# Keycloak MCP development integration

2026-10-30. CWTM-111, contributes to CWTM-72; CWTM-109 production gate stays open.
User authorized dedicated Keycloak administrator/user creation and execution.

## Behavior and conditions of satisfaction

Use an isolated local Keycloak instance/realm, dedicated `mcp-admin` realm
administrator and `mcp-user` account, and pre-registered public MCP client.
Corresponding dedicated local Telemetra tenant-admin and restricted customer-user
accounts are explicit bindings, not email adoption. The user has two assigned
devices and one hidden device. Keep existing Keycloak/SSO realms, clients and
accounts unchanged. Save generated credentials only in ignored owner-only files.

Authorization code with exact loopback callback, S256 PKCE and consent required;
password and client-credentials flows disabled on the MCP client. Real Keycloak
claims use an explicitly selected Keycloak token profile: RS256, access-token
header `typ=JWT`, payload `typ=Bearer`, opaque `jti`, `azp` as client ID,
exact single MCP audience and custom per-client
grant ID/version user-attribute mappers. This profile is deployment-configured,
never automatically detected from an unverified header. Default strict at+jwt/
client_id profile remains unchanged. ID tokens (`typ=ID`) are rejected. User
attributes backing grants must be administrator-managed, not editable by users.

Use HTTPS Keycloak/MCP loopback listeners and a generated local development CA.
Node clients trust that exact CA; no global TLS disable. Platform's existing
HTTP loopback QA backend is reached only through an explicit development HTTPS
bridge. Do not present this bridge or development certificates as production TLS.
No external DNS, public port or production rollout.

Trusted JWKS loader uses only configured HTTPS URL, optional exact issuer
discovery with pinned metadata/JWKS URL equality, no redirects, bounded body/time,
finite cache and unknown-kid refresh cooldown. Never use token jku/x5u to fetch
keys. Verify real Keycloak key rotation and old-key removal after cache refresh.

Persist approved grant/native key through existing PostgreSQL/AES-GCM storage.
Keycloak realm-admin is unrelated to Telemetra authority: current API user/tenant
and P2 remain decisive. Test both identities, all read tools, hidden-device denial,
invalid PKCE, wrong issuer/audience/type/client/grant, grant revocation and hostile
Origin/Host. Record actual browser vs HTTP-form vs SDK evidence accurately.

## Scope and implementation plan

Dedicated fixture setup, public Keycloak client/scopes/mappers, generated local
credentials/certificates, HTTPS server adapter, bounded trusted JWKS loader,
explicit Keycloak claim profile, PKCE/callback harness and real-provider checks.
Retain reusable accounts/realm/grants for user validation; temporary negative-test
changes are restored. No silent changes to existing SSO or broad TLS bypass.

Conditions: Jira CWTM-111 lists eight numbered acceptance conditions covering
accounts, PKCE/consent, grant binding, HTTPS/JWKS rotation, scoped reads, denials,
separate evidence and updated docs. This spec is written before implementation.

Out of scope: public deployment, real customer domains/certificates, Entra/Okta
certification, KMS/HA/load certification and complete request/compliance audit.

## Session lifecycle acceptance (2026-10-31)

Exercise the actual Codex MCP client separately from SDK and GUI evidence. Keep
the retained restricted-user grant and device assignments unchanged. Disposable
provider identities may bind separate owner-approved grants to that same
platform user; revoke those grants and delete the identities after verification.

Observe real wall-clock expiry without advancing a verifier clock. Fixed-token
clients must fail after expiry and immediately after grant revocation, including
clients already connected before the change. The retained OAuth client must
continue reading its two devices after more than the maximum 300-second token
lifetime, both on its existing connection and a new Codex process. Native client
logout must prevent a new saved-credential connection; restore the QA user login.

Provider logout must reject refresh, but immediate invalidation of an issued
self-contained access token is not required by this design. Test and document
its remaining validity until expiry; grant revocation supplies immediate denial
at subsequent server authorization checks. Native client logout alone makes no
promise about bearer copies in other running clients or provider offline sessions.
Codex's optional offline-access consent remains confined to the explicit local
client setup; production offline-session policy is a separate deployment decision.

Sources: public [Keycloak admin guide](https://www.keycloak.org/docs/latest/server_admin/index.html),
[Keycloak Admin REST](https://www.keycloak.org/docs-api/latest/rest-api/index.html),
[JOSE remote JWKS](https://github.com/panva/jose/blob/main/docs/jwks/remote/functions/createRemoteJWKSet.md),
official Node 22 HTTPS/crypto APIs and original MCP authorization/storage specs.
No upstream ThingsBoard 4.4+/PE sources/artifacts used.

## Multi-day Codex soak acceptance (2026-11-01)

Run an explicit 72-hour actual Codex CLI/file-store soak with five-minute checks.
Use a disposable issuer/client/grant and isolated credentials; preserve the saved
pilot login and assignments. Keep one client alive and also test a fresh process
with the same stored OAuth state. Each checkpoint verifies four permitted tools,
exact two-device scope and three hidden-device denials. No model turns or
telemetry writes are needed. Access tokens retain the pilot's normal lifetime;
there is no verifier/provider clock advancement or automatic fresh OAuth login.

Persist a secret-free atomic report and flushed JSONL checkpoints outside Git.
Use a detached local worker, bounded calls and explicit status/pause/resume/stop
commands. Resume reuses saved OAuth state without persisting a login password.
A restart, failed check, clock jump or missed observation resets continuous
qualification; downtime cannot earn a pass. Heartbeat and stale-worker detection
must distinguish ongoing work from an interrupted run. Stop/completion revokes
the disposable grant, deletes its realm and removes isolated credentials. Pause
retains those bounded fixtures for resume. Smoke runs cannot certify multi-day
qualification. Keep Jira pending until actual duration and cleanup pass.
