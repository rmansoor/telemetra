# Enterprise SSO — first OIDC slice

Status: first OIDC slice implemented and locally verified; not released. User selected SSO on 2026-10-28,
with the scoped-access activation work retained as unfinished independent scope.

## Sources and boundary

Original design using the local Apache 4.3.1.7 OAuth/OIDC implementation,
[OpenID Connect Core](https://openid.net/specs/openid-connect-core-1_0.html), and
[Keycloak's endpoint documentation](https://www.keycloak.org/securing-apps/oidc-layers).
No upstream 4.4+/PE code or artifacts are used. Commercial configuration, identity
bindings, API and UI remain in telemetra-ext. Core receives only an optional named
identity-policy hook at the existing successful OAuth callback.

## First outcome

Tenant administrators manage one OIDC connection under Enterprise → Single sign-on,
select a deployment-approved provider, enter its client ID/secret, explicitly bind
provider subject IDs to existing tenant users, enable/disable the connection and
copy its sign-in/callback URLs. Existing password login remains available for
recovery. No IdP group mapping, JIT provisioning, email auto-linking, SCIM, SAML,
forced SSO, automatic provider discovery or global IdP logout in this slice.

Deployment-approved provider definitions supply issuer and authorization/token/JWK/
userinfo URLs. Tenant admins cannot choose network endpoints. HTTPS is required;
explicit local development configuration permits loopback HTTP only. No discovery
fetch occurs on tenant-supplied URLs. First validation targets an isolated local
Keycloak realm unless the user selects another provider. Real Entra validation
requires that provider's tenant/client configuration and is not claimed.

## Identity and authorization

Reuse Spring's authorization-code flow, state, nonce, signature, audience and
expiry validation. The extension additionally requires an OIDC principal with
an ID token whose issuer exactly matches the configured provider, and maps its
subject through an explicit connection/user binding. Never use an email claim,
IdP roles or a caller-selected tenant to find/create/promote a user. Each login
rechecks current connection enablement, current provider definition, binding,
user ownership, authority and credential-enabled state. Missing/unbound/deleted/
disabled users fail closed with a generic error. Users keep their existing
platform authority and device restrictions. System/public principals cannot bind.

A generic identity-policy name on the underlying OAuth client requires the named
extension policy to exist. Removing/turning off the extension must reject those
clients, never fall back to the baseline email mapper. Connections are not added
to global domain-based login discovery; administrators share the explicit random
OAuth-client sign-in URL. Changing issuer/client identity requires deleting and
recreating the connection and its bindings. Secrets are write-only in the
extension API, masked in UI and never included in audit metadata. The underlying
baseline OAuth client store retains the client secret under its existing storage
model; encrypted-at-rest storage is not newly claimed.

## API and persistence

Opt-in telemetra.sso.enabled=false by default, core/monolith only. Extension-owned
sso-v1.sql stores a tenant-keyed connection (OAuth-client UUID, approved provider ID,
enabled flag) and unique (client UUID, subject) / (client UUID, user UUID) bindings.
Connection deletion removes bindings and its OAuth client. User/tenant deletion
cascades bindings. Runtime joins always recheck tenant ownership. APIs derive the
tenant from a non-public tenant-admin principal and return no-store responses.

GET/PUT/DELETE /api/telemetra/sso/connection; GET /providers;
GET/PUT /bindings and DELETE /bindings/{bindingId}, beneath /api/telemetra/sso.
GET returns sanitized connection, provider labels/issuer and at most 100 bindings.
PUT connection accepts providerId, clientId, optional replacement clientSecret,
label and enabled. Initial save requires a secret and starts disabled until
explicitly enabled. PUT binding accepts subject and userId; both must belong to
the configured connection and current tenant. Updates do not change local roles.
Mutation audit uses metadata only. Deleting/disabling a connection stops new SSO
logins; already-issued platform sessions retain the baseline token lifecycle.

## Acceptance

Verify extension off/core-only behavior; tenant-admin-only management; foreign
IDs; no secret readback; immutable provider/client identity; bounded inputs;
duplicate bindings; explicit identity selection despite conflicting email claims;
issuer/subject checks; disabled/deleted/unbound/wrong-tenant users; disabled or
missing policy; unchanged password login and existing branding. Complete a real
browser authorization-code login through local Keycloak, then prove unbound and
disabled-user denial. Record actual evidence separately from unit/API tests.


## Observed first-slice evidence

28 extension tests, 21 focused core OAuth tests and ten real API checks pass.
Actual Chrome verified linked-user sign-in through the separate local Keycloak
realm, denial of an unlinked subject claiming the existing admin's email, and
denial of a linked subject while the connection is disabled. The connection was
restored and a fresh login succeeds. The configured callback, state, nonce and
PKCE S256 are exercised by the real flow. See
[verification and deployment limits](../verification/enterprise-sso.md).

## Tenant login discovery (2026-10-29)

Add the saved SSO label/link to a published tenant's branded login page only.
A separate public GET /api/noauth/telemetra/branding/{slug}/sso returns null when
no eligible connection exists, or exactly {label,path} for that alias's enabled
connection. No tenant/user IDs, credentials, binding data or provider endpoints
are returned. Resolve aliases and connection ownership together server-side;
never accept a caller-selected tenant ID. Require both login publication and SSO
features, current approved provider and the expected named identity policy.
Unknown/unpublished/malformed aliases yield the same empty result; responses
are no-store. The existing three-field branding API stays unchanged.

A generic optional login-action hook renders the link in core. Commercial
lookup/selection remains in the extension. Public branding renders immediately;
optional SSO discovery has a bounded timeout and cannot block password login.
Navigation clears/cancels old actions with the old brand, and client-side links
must match an exact relative /oauth2/authorization/<uuid> path. Default login,
reset and MFA screens do not perform tenant SSO discovery. A stale open page may
retain a button until reload, but current enablement/binding is still enforced
by the callback; showing a button never grants access.
