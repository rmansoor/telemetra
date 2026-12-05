# MCP remote authorization — resource-server spike

2026-10-29. CWTM-101 (MCP-SP2), followed by CWTM-72 (MCP-S2).
Status: handler plus local Keycloak/HTTPS development integration verified;
not a public production authorization service. Existing stdio entry point unchanged.

## Decision and user flow

Use a separately deployed commercial MCP resource server, with an explicitly
configured external OAuth authorization server. Existing Telemetra OIDC login
does not turn the platform into an OAuth authorization server. Start with
pre-registered clients, authorization code + S256 PKCE, exact redirect URIs and
user consent at the authorization server. No dynamic registration, arbitrary
issuer discovery, service accounts or email-based identity matching in this slice.

1. Client discovers the canonical protected resource and authorization server.
2. User authenticates and consents at the configured authorization server.
3. An explicitly provisioned grant binds issuer + subject + client ID + resource
   to an existing Telemetra tenant/user and a server-held user credential reference.
   Grant provisioning must require an authenticated administrative workflow and
   user consent; no grant is created implicitly on first access.
4. The authorization server issues a short-lived MCP access token, never a
   Telemetra API key. Client sends it only in `Authorization: Bearer`.
5. Resource server verifies signature/claims and resolves the current grant for
   every HTTP request and again immediately before executing a data tool.
6. Secret resolver supplies that grant's existing user API key, never the incoming
   MCP token. `/api/auth/user` must match the grant's exact user/tenant before
   any data route. Existing P2 checks remain authoritative on every read.

The original spike used injected signing keys, grants and secrets. Follow-on
[grant storage](mcp-grant-storage.md) now supplies a PostgreSQL repository,
encrypted credentials and an authenticated proposal/owner-approval service/CLI.
A separate [Keycloak development harness](mcp-keycloak-integration.md) now adds
loopback HTTPS listeners, real code/PKCE/consent and trusted JWKS rotation.
Default stdio/package startup adds no network listener. Public deployment and
operational release requirements remain CWTM-72/CWTM-109 work.

## Resource and token profile

Canonical resource: deployment-configured exact HTTPS URL ending `/api/mcp`, e.g.
`https://mcp.example.com/api/mcp`. No query, fragment, userinfo, trailing slash or
request/forwarded-header inference. This is also the exact single-string `aud`.
Issuer is an exact configured HTTPS URL. Production issuer/JWKS discovery must
be fetched only from deployment-approved URLs over validated TLS with bounded
timeouts/body/cache and controlled key refresh. Token `jku`/`x5u` never select
verification keys. The spike uses an injected trusted local JWKS, not discovery.

Prototype JWT profile: RS256 only, protected `typ=at+jwt`, valid signature,
required `iss`, `sub`, `aud`, `exp`, `iat`, `jti`, `client_id`, `grant_id` and
integer `grant_version`. `sub`/client are nonempty bounded opaque strings, not
email/tenant hints. Grant/jti are UUIDs. Client ID must be explicitly allowed.
`iat` cannot be future; `exp > iat`, lifetime <=300 seconds. No clock grace.
Unknown/wrong issuer/resource, ID tokens, algorithm substitution, expired tokens
and missing/malformed claims fail `401 invalid_token` without echoing details.
Unrelated platform JWT/API keys are not valid remote MCP credentials.

Grant fields: id, issuer, subject, clientId, resource, userId, tenantId, enabled,
expiresAt (epoch seconds), version, scopes, credentialRef. Persisted enabled,
expiry, identity/resource/client/version must match. Missing/deleted/disabled
grant rejects. Resolve failures fail closed. Scope is the intersection of token
and current grant, never the union. Require `telemetra:devices:read` for access;
telemetry tools additionally require `telemetra:telemetry:read`. No write scope.
Missing read scope yields `403 insufficient_scope` with required scope metadata.
Identity/resource/client fields must be immutable in the future repository:
rebinding requires a new grant ID, never editing another user's existing grant.
Credential rotation must increment version. The prototype snapshots user/tenant/
credential reference to reject changes between verification and execution; it
does not enforce database write constraints on its injected test store. The new
PostgreSQL repository independently enforces immutable identity/scopes/expiry,
owner approval, permanent revocation and monotonic credential versions.

Token expiry or key rotation/revocation stops new requests. Grant disable/delete,
scope reduction, expiry or version increment takes effect on subsequent requests
and pre-execution rechecks. Version increment invalidates all earlier tokens for
that grant; new tokens require the current version. No refresh token is accepted
by the resource server. Refresh/consent/token issuance are authorization-server
responsibilities. Short JWT lifetime bounds external identity-provider revocation
latency; immediate provider logout revocation is not claimed without introspection
or a verified event mechanism. Grant revocation remains independently immediate
for subsequent checks. Already authorized in-flight responses may complete.

## HTTP and isolation

Serve only `/api/mcp` and
`/.well-known/oauth-protected-resource/api/mcp`. Metadata is public, static and
contains canonical resource, one allowed issuer, bearer header support and the
two read scopes. Missing credentials give a challenge with `resource_metadata`.
Do not advertise authorization-server metadata that this process does not own.

Validate request URL origin and Host against configuration before auth/body work.
Do not trust X-Forwarded-* or forwarded identity headers. A production ingress
must sanitize them and preserve the canonical Host. Reject any supplied Origin
unless it exactly matches a configured HTTPS origin; absent Origin is allowed
for native clients. No wildcard, null origin, cookie auth or credentialed CORS.
Allowed browser origins receive explicit CORS and Vary headers, including safe
preflight. Reject unexpected methods, session IDs and query strings; no bearer
in URL. JSON POST only, max 64 KiB input and bounded read deadline. SDK owns JSON-
RPC/protocol validation. All discovery/list/call requests require authentication.

Use stateless per-request SDK instances, including legacy stateless fallback;
never reuse another user's server/session. Grant-local tool scopes filter the
catalog as well as deny direct calls. Recheck grant before data reads. No SSE
subscriptions or background work. Process budgets must not reset on every
request or token rotation. One 4-concurrent/60-per-minute process budget covers
all users, grant rechecks and secret loading without an unbounded per-user cache.
Production still requires fair per-grant quotas, HTTP/auth request limits and
bounded distributed quota storage.
No credentials or raw claims enter tool responses/errors/audit records.

## Delivery and remaining scope

Current work: design, token/grant verification prototype, fetch-shaped authenticated
SDK transport prototype and controlled security tests. No new core hooks or
default base features. No external OAuth/client configuration is changed.

Before a remote pilot: actual issuer/client configuration and PKCE/consent proof,
durable grant administration with authenticated user approval and encrypted secret
storage, trusted JWKS loader/rotation, secure listener/proxy deployment, redacted
HTTP audit, expiry/disable/revocation integration, real supported client tests,
rollback and TLS/Origin/load evidence. CWTM-109 still gates production release.

## Test and source mapping

The spike must use cryptographically signed tokens, not a fake `verified=true`.
Test valid reads, bad signature/algorithm/typ/issuer/audience/expiry/client/claims,
scope intersection, grant disable/expiry/version change, identity mismatch,
hostile Origin/Host/query/session/payload, no token forwarding and cross-user
stateless requests. Controlled fixtures are distinct from real IdP/live API proof.
See `docs/testing/mcp-test-plan.md` and `docs/verification/mcp-server.md`.

Original design based on local Telemetra API/P2 and public primary sources:

- [MCP authorization, current revision](https://modelcontextprotocol.io/specification/2026-07-28/basic/authorization)
- [MCP transports](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports)
- [RFC 8707 resource indicators](https://www.rfc-editor.org/rfc/rfc8707)
- [RFC 9728 protected resource metadata](https://www.rfc-editor.org/rfc/rfc9728)
- [JOSE library and JWT verification](https://github.com/panva/jose)
- Official SDK 2.4.0 installed public type declarations for bearer auth and
  `createMcpHandler`; no upstream ThingsBoard/PE code or artifacts consulted.
