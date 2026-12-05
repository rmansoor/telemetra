# SCIM user provisioning — first slice

Date: 2026-10-29. Original extension design based on RFC 7643/7644; no PE code.
Default-off `telemetra.scim.enabled`, monolith/core only. Commercial code, schema,
management and UI remain in telemetra-ext; no new baseline hooks.

Tenant admins configure one immutable target customer per tenant and issue a
random 256-bit bearer credential valid for 90 days. Only SHA-256 is stored;
rotation/revocation takes effect on subsequent requests. Display secrets once,
never audit/log them. Target changes require a new design/migration and are
rejected after initial configuration. An enabled connection and live matching
customer/tenant are required. Deployment requires TLS; loopback HTTP is QA only.

Dedicated stateless security chain for `/scim/v2/**` accepts only
its scoped bearer credential, never platform JWTs/cookies. No caller-selected
tenant/customer/authority. Lock tenant and revalidate token/config for operations.
Support Users POST, GET by ID, GET list with bounded 1-based pagination and exact
userName/externalId equality filters, PUT and atomic PATCH replace of active and
name fields; DELETE deactivates and retires the resource (no hard user deletion).
Return SCIM schemas, ListResponse and Error envelopes, application/scim+json,
no-store, proper 201/204/400/401/404/409 responses. Advertise only supported
capabilities. Unsupported filters/operations/attributes fail explicitly.

Provision only new CUSTOMER_USER accounts under the configured customer. Require
email-form userName and stable externalId; both are immutable and unique per
connection. Never adopt an existing email account. No passwords, role/group
mapping, tenant admins, automatic OIDC subject linking or email invitations.
New credentials have an unguessable generated password and no activation/reset
links; explicit SSO binding remains required. SCIM active controls credential
enablement. Deactivation publishes the baseline credential invalidation event;
verify password/SSO denial and existing access/refresh-token behavior. Do not
claim immediate multi-node/socket termination without evidence.

Preserve local permissions: refuse mutations if the managed user's current
customer, tenant or authority no longer matches configuration. Retired resources
remain tombstoned; GET excludes them and their identifiers cannot be reused.
Discovery includes ServiceProviderConfig, ResourceTypes and Schemas for the
implemented subset. No Groups, bulk, sorting, password provisioning or ETags in
this slice. Real Entra/Okta connector certification remains separate.

Acceptance: default-off/core-only, admin-only config, no token readback, wrong/
expired/revoked tokens, cross-tenant IDs/customer rejection, create retry conflict,
no existing-user adoption, immutable identifiers, pagination/filter, atomic bad
PATCH, role injection, profile updates, deactivation/reactivation, DELETE, and
restart persistence. Local HTTP client acts as the provisioning client; Keycloak
is the separate OIDC provider, not claimed to provision SCIM natively.

## Implementation constraints

SCIM payloads are limited to 16 KB; 120 authenticated requests per tenant per
minute per server. HTTPS is mandatory except explicit loopback QA. The local
admin customer selector lists the first 100 customers. Identity-provider connector
compatibility is not claimed: this strict subset rejects unsupported attributes.

A managed REST-user guard checks persisted disabled/retired status. Same-second
credential invalidation rounds the cutoff to the next second; immediate
reactivation/new login within that second may require a retry. Existing socket
termination and multi-node/cache-failure behavior require further validation.
