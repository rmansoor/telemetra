# Optional commercial extensions

The Apache platform builds without commercial extension source or jars.
Commercial implementation belongs in a separately versioned checkout.
The initial local checkout is `telemetra-ext/`, excluded from this repository.
It has its own README, provenance record, backend tests and UI lifecycle checks.
Do not commit that implementation into the platform repository.

## Frontend integration contract

- `APPLICATION_BRANDING` in `ui-ngx/src/app/core/extensions/branding.ts`
  supplies an observable containing optional name, image and navigation colors.
  Its default emits no overrides. The extension resolves public login branding
  only while signed out and gives authenticated workspace branding precedence.
- `LOGIN_BRANDING` supplies loading/ready/unavailable/default state to the
  existing login form. Its default uses the deployment brand. The public login
  route is matched after existing password/MFA routes; its route marker preserves
  the usual OAuth-client loading in `AuthGuard`.
- `EXTENSION_MENU` optionally supplies top-level menu sections for the current
  authenticated principal. Its default supplies none.
- The `@telemetra/extensions` alias resolves first to the ignored generated
  entry point, then to `core/extensions/no-extensions.ts`. That module exports
  `extensionProviders` and `extensionRoutes`; both are empty by default.
- `CoreModule` registers optional providers; admin routing registers optional
  routes; `MenuService` adds optional entries under Settings. Existing route
  authorization remains in effect. The backend independently enforces access.
- `HomeComponent` consumes the branding stream and scopes color changes to
  the header and navigation. `LogoComponent` accepts an accessible label and
  contains wide/tall images within its existing bounds.
- `TitleService` uses the same branding stream for the browser title, including
  immediate fallback on logout. Literal extension page titles are supported.

The extension's `tools/integrate_ui.py --platform /path/to/telemetra` stages
sources into `ui-ngx/src/generated/telemetra-ext/`. Run it after each extension
UI change. `--disable` removes only marked integration output, restoring the
fallback module. Verify both enabled and disabled builds when changing hooks.

## Backend integration

No backend core hook is required for tenant branding. The extension jar uses
Spring Boot auto-configuration discovery, existing authenticated principals,
the existing tenant-scoped administration settings service and the audit log.
Only core/monolith processes load it. Install the jar in the server's configured
`LOADER_PATH` extension directory and ship the UI built with matching sources.

The first feature's contract and acceptance checks are in
[specs/tenant-branding.md](specs/tenant-branding.md). Custom-domain routing
remains deferred; the separately designed login slice is described below.

Tenant login publishing is specified in [specs/tenant-login-branding.md](specs/tenant-login-branding.md).
Its optional backend beans require `telemetra.branding.login.enabled=true`.
Apply the extension's `db/tenant-login-branding-v1.sql` before enabling this in
production. `telemetra.branding.login.initialize-schema=true` is an explicit
isolated-development convenience, enabled by the local test launcher.

Draft device-group management reuses the same optional UI route/menu hooks at
`/enterprise/device-groups`, and adds a separate core-only auto-configuration in
the commercial jar. It requires `telemetra.access.groups.enabled=true` and the
extension migrations `db/device-groups-v1.sql`, `db/device-groups-v2.sql`
and `db/device-groups-v3.sql` in order (v2 adds the separate restricted-user
marker; v3 retains it across customer/tenant deletion). Local-only schema initialization
uses `telemetra.access.groups.initialize-schema=true`; both properties default
false. The integrated admin UI shows the page even if the backend feature is
off, in which case it reports that management is unavailable.
No platform permission hook or role change is introduced by draft management.
See [scope and activation boundary](specs/scoped-device-access.md).


The scoped-access increment adds the optional core interface
`ScopedEntityAccessPolicy` in
`application/src/main/java/org/thingsboard/server/service/security/permission/`.
Without an extension bean, existing permission behavior is unchanged. The group
extension supplies the policy only under its opt-in flag, adds the restricted
device endpoint `GET /api/telemetra/access/devices`, and applies the group scope
to bulk device ID reads, REST entity-query rejection and the reviewed WebSocket
paths. Dashboard reads are blocked by core permission checks; audited entity
exports require tenant-admin authority. Do not create marker rows: remaining
query surfaces and load/full acceptance verification are still required before
activation. The isolated QA harness temporarily inserts markers only for its
disposable users and removes them during cleanup; see the
[verification record](verification/scoped-device-access.md).


The commercial UI contributes an **Enterprise** section with Tenant branding and
Device groups for tenant administrators. The base menu service only merges the
optional sections before Settings; it contains no enterprise labels or routes.
The default extension provider supplies no sections. Canonical commercial routes
are `/enterprise/branding` and `/enterprise/device-groups`; the old
`/settings/branding` and `/settings/device-groups` routes redirect for bookmarks.


Enterprise SSO is separately opt-in through `telemetra.sso.enabled` and extension
`db/sso-v1.sql`. The extension owns the `/enterprise/sso` menu/page, approved
provider configuration, sanitized management API and explicit identity bindings.
The core supplies only `OAuth2IdentityPolicy`: an OAuth client's generic
`identityPolicy` name must resolve to exactly one optional bean, otherwise login
is denied. Clients without that name retain baseline mapping. Generic
`pkceRequired` metadata opts confidential clients into the existing S256 helper.
Removing the commercial module cannot cause its clients to fall back to email
mapping. See the [SSO spec](specs/enterprise-sso.md).

Published tenant login pages can supply an optional generic login action. With
both SSO and public login branding enabled, the extension's separate
`GET /api/noauth/telemetra/branding/{slug}/sso` returns only `{label,path}` or null,
with `Cache-Control: no-store`. Only an approved enabled connection for the
published alias's tenant is exposed. The client allows only a relative OAuth
authorization UUID path; discovery failure or timeout retains password login.

SCIM is separately opt-in with `telemetra.scim.enabled`. Its commercial schema,
management page, scoped token authentication and `/scim/v2` endpoints remain
extension-owned. No baseline hooks were added. A dedicated security chain
isolates provisioning tokens from user JWTs. An authenticated REST filter
rechecks persisted deactivation for managed users. See the
[SCIM specification](specs/scim-provisioning.md).

Read-only operator completion adds generic `RequiredUserPolicy` validation at
JWT and credential-based authentication, selected by the current user's
`requiredAccessPolicy` metadata. Missing/ambiguous required implementations fail
closed. The optional `EXTENSION_WORKSPACE` output controls navigation, menu and
unavailable chrome without bypassing route authority checks. The baseline loads
its own profile through `/api/auth/user`; unsupported optional system parameters
fall back quietly. Commercial activation/rules, HTTP allowlist and workspace
remain in telemetra-ext. Existing policy enforcement does not depend on the group
management flag. See decision 027 and the scoped endpoint inventory.

## MCP module delivery

The A1 MCP local server is a separate Node package at `telemetra-ext/mcp-server`.
Explicit `TELEMETRA_MCP_ENABLED=true` and one user's native key/access token are
required. It reuses authenticated REST/scoped APIs and adds no core route,
dependency, menu, HTTP allowlist entry or authentication hook. Excluding the
commercial package leaves no MCP server in the base distribution. Remote
`/api/mcp` remains planned. See [specification](specs/a1-mcp-server.md) and
[verification](verification/mcp-server.md).

Remote MCP follow-on now has a default-off fetch-shaped prototype and signed
access-token/current-grant verifier in the same separate Node package. It adds
no listener, CLI deployment, baseline dependency or API permission exception.
Real issuer/consent, durable grants/secrets and TLS deployment remain pending.
See [remote authorization](specs/mcp-remote-authorization.md).

MCP grant persistence now lives wholly in the separate Node module: explicit
PostgreSQL `telemetra_mcp` schema migration, AES-GCM credentials, authenticated
proposal/owner approval/rotation/revoke service and stdin CLI. It adds no JVM/core
hook or baseline migration. Runtime handler accepts the repository/secret resolver
through its existing interfaces. Only a disposable QA schema was migrated locally;
no default remote endpoint/schema is installed. See [grant storage](specs/mcp-grant-storage.md).

Dedicated Keycloak MCP validation now has explicit local-only HTTPS and callback
listeners launched by tools/keycloak-runtime.mjs, never default stdio startup.
It adds no core/JVM hook, global trust change or public listener. Separate realm,
accounts, explicit claim profile and trusted JWKS loader remain commercial-module
code. Existing SSO18880 is preserved. See [Keycloak evidence](verification/mcp-keycloak.md).
