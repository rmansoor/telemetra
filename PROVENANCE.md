# Provenance

This file records where the Telemetra source comes from and why it is safe to
distribute commercially. Keep it current: every change to the baseline or to the
upstream relationship gets an entry here.

## Baseline

| Item | Value |
|---|---|
| Upstream project | ThingsBoard Community Edition, https://github.com/thingsboard/thingsboard |
| Upstream tag | `v4.3.1.7` |
| Upstream commit | `6590991200068ad8c3a6f4ebdba37272df2e0b1a` (2026-10-22) |
| Upstream license at that commit | Apache License 2.0 |
| `LICENSE` SHA-256 at that commit | `c1b9df1275e769f3dbab000d1e457a2d4b0f28eb5da6c77e48dc37eeba202ed7` |
| Fork branch | `product/main`, created from the tag above |

## Why this baseline

ThingsBoard relicensed the platform from version 4.4.0 (upstream commit
`31936b09d2`, 2026-09-28) under the Business Source License 1.1. Under that
license, free commercial production use is limited to 100 devices on one server
and requires the ThingsBoard logo and a vendor-issued license key. Each 4.4+
version only becomes Apache 2.0 four years after its release.

`v4.3.1.7` is the latest upstream release published under Apache 2.0, so it is
the newest code we can modify, rebrand and sell without those limits.

## Rules that follow from this

1. **Nothing from upstream 4.4.0 or later enters this repository.** No merges,
   no cherry-picks, no copied snippets, no ported UI assets. See
   [docs/CLEAN_ROOM.md](docs/CLEAN_ROOM.md).
2. Fixes from the upstream `lts-4.3` branch may be taken only after checking
   that the commit's tree still carries the Apache 2.0 `LICENSE` (compare the
   SHA-256 above). Record each one in the log below.
3. Upstream SPDX headers stay on upstream files. Our own files use
   `license-header-telemetra.txt`.
4. The ThingsBoard name and logo are not used in the product. `NOTICE` names
   the origin of the code; that is the only intended use.

## Change log against the baseline

| Commit subject | Why |
|---|---|
| Remove the Community Grant enrollment flow | Reverts upstream `84220d92ed`, `fde6809287`, `ad83124299`, `b844395c32`. The flow contacted license.thingsboard.io and could download and run a remote binary. |
| Disable vendor update checks by default | The update checker sent an instance id to updates.thingsboard.io every hour. Now off by default, with a configurable server. |
| Rebrand user-facing surfaces to a configurable brand | Trademark compliance. Brand lives in `brand/brand.json`. |
| Publish Docker images to ghcr.io/rmansoor/telemetra | Our own registry. |
| Add provenance, clean-room policy and Phase 0 docs | This file and its companions. |
| Add CI, SBOM and vulnerability scanning | See `.github/workflows/telemetra-*`. |
| Add optional UI extension hooks for tenant branding | Original design in `docs/specs/tenant-branding.md`; observable branding, optional providers/routes/menu entries, accessible logo labels and tenant-aware browser titles. Commercial implementation remains in a separate checkout; no upstream 4.4+ or PE code used. Hook inventory: `docs/extensions.md`. |
| Add optional tenant-login presentation and routing hooks | Original design in `docs/specs/tenant-login-branding.md`, decisions 010–013. An optional login-brand stream styles the existing login form; a route marker preserves OAuth-client loading. Credential/MFA handling stays in the existing flow. Publication, public lookup and alias migration live in the separate extension; no upstream 4.4+ or PE material used. |

## Upstream fixes taken from lts-4.3

| Upstream commit | Date taken | License verified | Notes |
|---|---|---|---|
| (none yet) | | | |

### P2 draft device-group management (2026-10-27)

The separate commercial extension implements customer-bound draft group
management from `docs/specs/scoped-device-access.md`. It reuses the existing
optional extension UI menu/routes and Spring Boot discovery; this increment
adds no Apache backend hook and does not alter user authorization. Upstream
4.4+/PE source and artifacts were not consulted. Enforcement and live revocation
remain required before any operator activation.

### Scoped authorization hook (2026-10-27)

A small optional `ScopedEntityAccessPolicy` interface was added to the Apache
4.3.1.7 access-control service. The commercial extension supplies its policy
implementation only when its feature is enabled. The hook is inert without the
extension; it does not add a new ThingsBoard schema or modify tenant/customer
permission checkers. A restricted device listing endpoint, per-result bulk ID
checks, generic WebSocket query rejection and direct telemetry subscription
rechecks are implemented. Dashboard queries, exports, remaining query surfaces,
load/revocation verification remain open, and no activation API exists.

### Enterprise navigation and telemetry history authorization (2026-10-28)

The optional menu hook now inserts extension-owned top-level sections before
Settings. Enterprise labels, routes and compatibility redirects remain in the
separate commercial extension; base builds supply no extension sections.

Local acceptance testing exposed a 4.3.1.7 history-service defect: the callback's
ValidationResult was ignored, allowing historical reads after access denial.
An original fix checks the result before querying the DAO and reuses existing
validation exception mapping. Two regression tests cover allowed history reads
and rejection of all non-OK result categories without DAO access. No upstream
4.4+ or PE material was consulted. See decisions 021–022 and the scoped-access
verification record.

### Deleted-tenant WebSocket handling (2026-10-28)

Original local deletion acceptance checks found that a missing tenant profile
caused the WebSocket rate limiter to throw before a permission-error reply could
be sent. The endpoint now closes that orphaned session with POLICY_VIOLATION.
A regression test checks that no data is sent in that case. The separate
commercial extension's v3 migration retains restriction tombstones across
customer/tenant deletion; the base schema is unchanged. See decision 023.

### Optional external-identity policy hook (2026-10-28)

Original Enterprise SSO spec: `docs/specs/enterprise-sso.md`, using only the local
Apache baseline, OpenID Connect Core and public Keycloak endpoint documentation.
The OAuth success handler may resolve a configured generic named identity policy;
missing or ambiguous policies fail closed instead of invoking the baseline email
mapper. Ordinary unmarked OAuth clients retain their mapper. A generic
pkceRequired metadata flag opts confidential clients into the existing S256
challenge implementation. Commercial configuration, user bindings, provider
allowlist, API and UI remain in telemetra-ext. No upstream 4.4+/PE code/artifacts
were consulted. License rules now recognize the new original hook/test and the
previous original telemetry test under Telemetra's Apache header.

The tenant-login SSO discovery endpoint and validation are original commercial
extension code. The baseline UI adds only an optional generic login-action type
and rendering hook. This work used the local baseline and introduced no PE code.

SCIM provisioning is original Telemetra extension code based on the public
RFC 7643/7644 protocol/schema documents and local Apache user services. No PE
source or artifacts were used; no new baseline code hooks were required.

Read-only operator activation, HTTP allowlist, policy SQL, scoped DTO reads and
operator workspace are original commercial extension code. Core adds original
generic required-user-policy and optional workspace hooks and tightens the
existing optional WebSocket scope hook to default-deny unsupported commands.
Self-profile UI bootstrap uses the existing Apache endpoint. No PE/upstream
source, binaries or behavior were consulted.

The A1 MCP local stdio adapter is original commercial code confined to
telemetra-ext/mcp-server. It uses existing local Apache REST APIs, original P2
scoped APIs, and official public MCP TypeScript SDK server/client 2.4.0 plus
Zod 4.6.7 (exact lockfile), under their upstream dependency licenses. Protocol
sources and design are recorded in docs/specs/a1-mcp-server.md. No core hooks or
dependencies were added for MCP; no upstream 4.4+/PE source/artifacts were used.

MCP remote authorization follow-on remains extension-only original code. Design
is docs/specs/mcp-remote-authorization.md, based on public MCP 2026-07-28 auth/
transport specs, RFC 8707/9728, installed official SDK public APIs and JOSE public
documentation. JOSE 6.2.14 is explicitly pinned for JWT verification under its MIT
license. Tests use generated ephemeral keys and original fixtures; no upstream
ThingsBoard/PE source or artifacts, core hooks or baseline dependencies added.

MCP persistent grants/credentials are original extension-only Node/SQL code under
docs/specs/mcp-grant-storage.md. Sources: public PostgreSQL 17 triggers,
node-postgres transactions and Node 22 crypto APIs, plus local Apache platform
user/key APIs. pg 8.23.1 is pinned (MIT). Tests create an original disposable
schema/keys and use current local APIs; no upstream ThingsBoard/PE artifacts,
source, baseline DB migration or core hook was introduced.

Real Keycloak MCP integration is original extension-only code following
docs/specs/mcp-keycloak-integration.md. Sources are public Keycloak admin/REST,
JOSE remote JWKS and Node HTTPS documentation. Official Keycloak26.4.0 image is
isolated from existing SSO. Undici8.12.3 is pinned (MIT), Node>=22.19 required.
Generated local certificates/accounts and original tests add no ThingsBoard/PE
source/artifacts, core hooks, global TLS bypass or browser trust changes.
