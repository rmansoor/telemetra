# Scoped device access (P2)

Date: 2026-10-27; updated 2026-10-29. Status: first read-only operator slice implemented and locally verified, including explicit local activation and a dedicated workspace. Production activation remains default-off. Earlier sections record the staged foundation; see completion acceptance below.

## Origin and intended outcome

Original design from the supplied Telemetra Enterprise Priorities report,
the user's approval to start P2, and this repository's 4.3.1.7 baseline.
No upstream 4.4+ or PE source, binaries or behavior was consulted.

Tenant administrators define customer-bound device groups. A read-only operator
will see the union of assigned groups, intersected with the current tenant and
customer boundary. Empty assignments mean no devices, never all devices.
Writes, RPC, credentials, claims and entity reassignment must be denied.
Assets, delegated administrators, arbitrary roles and custom domains are deferred.

## Initial delivery boundary (historical foundation; superseded by completion below)

First implement draft group management: create, list, rename, delete, add/remove
devices, and prepare operator assignments. Draft assignments explicitly do not
change permissions. The UI and API report `DRAFT_ONLY`; there is no activation
endpoint. Never describe a draft customer user as already restricted. Existing
customer users retain their existing platform permissions until the enforcement
slice is implemented and verified. This is a foundation, not a security boundary.

Activation requires all paths below, live revocation tests and an explicit
policy marker separate from assignments (so an operator with no groups remains
restricted). No feature flag may activate partial enforcement.

## Management API and storage

Opt-in `telemetra.access.groups.enabled` (default false), with separately opt-in
local schema initialization. Production applies the extension SQL migration
before enabling management. No Apache schema or existing user role changes.
Tenant admins only; scope always comes from the authenticated non-public
principal. System admins, customer users and anonymous callers cannot manage.

`/api/telemetra/access/groups` GET paginates (`page`, `pageSize`, max 100), POST
creates `{name, customerId}`. Names are trimmed 1–80 characters without markup
or control characters. Names are unique per tenant/customer (case insensitive).
`/{groupId}` GET details, PUT `{name}` renames, DELETE removes with cascading
memberships and draft assignments. IDs are UUIDs; foreign tenant group IDs
produce the same 404 as unknown IDs.
`/{groupId}/devices/{deviceId}` PUT/DELETE add/remove membership.
`/{groupId}/operators/{userId}` PUT/DELETE add/remove draft assignment.
Details paginate devices and operators separately, avoiding unbounded responses.

Each group belongs to a real non-public customer in its tenant. Membership
insertion atomically checks device/user tenant and customer, and operator
authority must be CUSTOMER_USER. Updates cannot change the group's customer.
Membership reads also intersect live device/user ownership to exclude stale
records after reassignment. Duplicate additions and removals are idempotent.
Deletes of source entities cascade extension links. All queries parameterize IDs,
names and pagination. Management mutations log metadata, never credentials. The core policy hook
requires the v2 restricted-operator marker migration and the v3 tombstone-retention migration; the v1 group migration is
retained unchanged for deployments that already applied it.

## Authorization inventory and required follow-on work

| Path | Baseline finding | Required enforcement before activation |
| --- | --- | --- |
| DefaultAccessControlService / CustomerUserPermissions | Customer users may WRITE, RPC_CALL, CLAIM_DEVICES and READ_CREDENTIALS | Optional policy restriction after baseline permission succeeds; never broaden it |
| DeviceController customer lists, infos and bulk IDs | Customer boundary checked; no per-device check for every result | Filter in data query before pagination/counts; cover search, type discovery and relations |
| BaseController direct IDs | Common access-control checks | Require group membership and read-only action |
| Telemetry REST / DefaultTbTelemetryService | AccessValidator used for telemetry | Apply same policy to latest/history/attributes and exports |
| Entity queries, counts, alarms and dashboards | Alternate query surfaces | Filter scope before aggregates and pages, or explicitly reject unsupported queries |
| DefaultWebSocketService | Validation at command/subscription creation; asynchronous updates later | Scope query and direct subscriptions; revoke ongoing delivery when policy/membership/ownership changes |
| Existing sessions/API keys | Principals can outlive configuration changes | Resolve current policy server-side, no JWT-only membership cache |

## Acceptance evidence

Management: tenant-admin-only access; guessed IDs; customer/tenant mismatches;
malformed/duplicate names; pagination; idempotency; cascading deletion; ownership
changes; audit metadata; feature disabled by default; normal branding unaffected.

Before activation: two groups/two operators in one customer plus another
customer and another tenant. Verify union, empty scope, direct IDs, lists/search,
query counts, exports, latest/history and live telemetry, write/RPC/credential
denials, existing tokens, and removal/reassignment during ongoing subscriptions.
No release claim until the complete matrix passes. Evidence belongs in
`docs/verification/scoped-device-access.md`.

## Initial enforcement increment (historical)

An optional `ScopedEntityAccessPolicy` hook in the 4.3.1.7 access-control
service is now present in the compiled 4.3.1.7 application. With no policy bean, the platform behavior is unchanged.
When a server record marks a CUSTOMER_USER as restricted, generic (unscoped)
permission checks fail closed. Entity checks permit only READ, READ_ATTRIBUTES
and READ_TELEMETRY on a DEVICE that is both in an assigned group and still owned
by that operator's tenant/customer. The existing tenant/customer permission check must succeed before this narrower
decision is applied. Missing policy data must fail closed.
The marker is a separate table from assignments so an empty group set never
means unscoped access. It is keyed by immutable user UUID without user, customer or tenant foreign
keys after v3, so deletion of any owning entity cannot clear the restriction
while a signed token or an open session for that UUID may still exist. Device access also requires a live user
row, so the stale token then has no device access.

The enforcement increment adds the hook, a separately versioned migration
marker, and per-device checks for bulk ID lookups. The extension provides
`GET /api/telemetra/access/devices?page=&pageSize=&search=` for marker-backed
operators. SQL unions assigned groups, intersects current tenant/customer
ownership, applies name/label search before pagination and counts distinct device
IDs across the full filtered scope. Pages are no-store and retain stable device
name/ID ordering. Accounts without the restricted marker are denied. Customer-
wide platform lists fail closed; related-device search reuses direct entity checks.

The core REST entity-query controller also rejects broad entity/alarm query and
key-discovery requests for restricted users: those services aggregate query
results without per-device authorization. Dashboard reads (including embedded
resources) pass through the existing DASHBOARD permission check, which is denied
for restricted users. Tenant-only entity export APIs are unavailable to
customer users. The core WebSocket service rejects unscoped entity-data, count and alarm queries
for restricted users. Existing such query subscriptions are cancelled and their
next updates dropped once the current marker is observed. Direct attribute and
timeseries subscriptions validate device scope again before sending each update;
loss of membership cancels the subscription. History responses also recheck
before sending. These current-state database/entity lookups occur on delivery and
need load measurement before activation.

Still required before marker activation: review remaining entity/query surfaces,
verify ongoing revocation for marker,
assignment and ownership changes with real WebSocket clients, and run the full
acceptance matrix. The marker remains unpopulated and no activation API exists.
Do not insert marker rows manually in production.


## Isolated runtime evidence — 2026-10-28

Nineteen real API/WebSocket checks pass on the rebuilt local monolith. Existing
JWTs observe assignment removal, device membership removal, customer ownership
changes and a marker added after subscription establishment. Telemetry and
attribute deliveries are revoked, and removing all assignments leaves an empty
restricted scope. Overlapping groups, scoped pagination/search, direct and bulk
reads, REST/WebSocket history, dashboard/resource-export and key-discovery
denials, denied broad queries and write/RPC/credential denials are covered.

This evidence uses temporary markers for disposable QA users, not a product
activation mechanism. Cleanup leaves zero markers and no test-generated
operators/devices/groups/customers. The remaining query-surface review, load
measurement and complete acceptance matrix still block activation. In particular,
these tests observe delivery-time revocation; they do not establish a maximum
revocation latency when a device is idle, or exercise a multi-node deployment.
See the [verification record](../verification/scoped-device-access.md).


## Deletion acceptance and marker retention

The v3 migration removes the marker's cascading customer/tenant foreign keys.
A restriction must survive deletion of its group, user, customer or tenant;
removing all live assignments or deleting its owner never restores broad access
to an existing principal. Historical owner UUIDs remain on the marker. A later
activation flow must validate live ownership before inserting it. Tombstone
cleanup needs a token/session-aware policy and is not automatic.

Fifteen real deletion checks now pass: group deletion leaves an empty restricted
scope even after refresh; user/customer/tenant deletion rejects stale access and
refresh tokens; live delivery is revoked; recreating an email does not revive
the old principal. Missing-tenant WebSocket replies close the orphaned session
when the rate limiter cannot resolve its profile. This proves the tested
single-node paths, not an idle-session deadline or multi-node invalidation.
Endpoint/query review, concurrency and load checks still block activation.

## Completion increment — 2026-10-29 (locally verified)

The user requested completion and confirmation that Markdown tracks progress.
Implementation and verification are tracked here and in the verification record.

- Keep draft assignments separate from explicit one-way restriction activation.
  Tenant admins may activate only live CUSTOMER_USER accounts in their own real,
  non-public customer. No unrestrict endpoint: removing all groups remains empty
  read-only scope. Activation is separately default-off until local acceptance.
- An extension HTTP guard permits only explicitly reviewed direct device,
  telemetry, scoped-list, branding/context and self-auth routes for restricted
  principals. Unknown API paths, types/count discovery, broad queries, profile,
  dashboard, credentials, RPC and writes are denied. Existing core per-device
  validation remains necessary and cannot be replaced by path matching.
- Add a generic required-user-policy hook at token authentication. Activation
  writes a required policy name to current user metadata with the UUID marker.
  JWTs minted before activation observe current metadata. A missing named policy
  fails closed, including after removing the extension. Commercial rules remain
  extension-owned. Ordinary users have no required policy. API keys and refreshed
  tokens use the same current-user policy validation.
- Keep authorization loaded when management/activation is disabled. Feature
  flags never remove existing restrictions. Missing schema after activation fails
  closed; marker tombstones remain retained.
- Add an optional generic workspace output for navigation/menu. Restricted users
  land on a dedicated read-only assigned-devices page. UI state is presentation;
  current server policy always enforces authorization.
- Scoped lists must return one transaction's authorized DTO snapshot, not fetch
  previously selected IDs asynchronously after ownership might change. Recheck
  enabled credentials and current ownership in SQL.
- Measure bounded local concurrent requests/deliveries. Revocation is evaluated
  for subsequent requests/deliveries; an already-authorized in-flight response
  may finish. No multi-node or hard idle-socket revocation deadline is claimed.

Required acceptance: existing 19 access and 15 deletion checks, explicit
activation/foreign-user rejection, unknown endpoint denial, pre-activation
JWT/API-key behavior, management-off enforcement, missing-policy denial,
concurrent membership/ownership edits, local latency measurements, and actual
admin/operator browser flows. Only then enable activation on the local QA launch.
Production rollout and deployment migration review remain separate.

Ownership semantics: assignments and memberships intersect current ownership.
Returning a device to its original customer makes its retained group membership
eligible again. Remove membership when permanent revocation is intended. Markers
are never removed by deleting groups or assignments. Restriction is account
authorization, not rotation of independently held device credentials: deployments
should rotate credentials previously shared with a formerly unrestricted user.
Read-only operators cannot retrieve new credentials through the account APIs.

Partial local MFA principals retain only reviewed self-verification/setup routes;
full operators cannot use those routes to change platform MFA configuration.
The route allowance is unit tested; a complete local MFA browser flow is not yet
claimed. OIDC provider MFA remains independently supported by that provider.

## Completion acceptance

31 focused core tests and 50 extension tests pass. The explicit-activation live
suite passes 26 checks, the deletion suite passes 15, and management-off/restart
checks retain enforcement. Real Chrome verified admin confirmation, operator
login/menu, allowed live telemetry, revocation, empty scope and restoration.
The optional workspace hook preserves baseline route authority checks. Unknown
WebSocket commands are denied, including notification reads and mutations.

Activation is available on the isolated `--scoped-qa` launch only; it is a
one-way tenant-admin PUT `/api/telemetra/access/operators/{id}/restriction`.
The authenticated `/api/telemetra/access/context` endpoint provides only current
restriction state. Existing assignments remain prepared until explicit
activation. No production user was converted. See the
[verification record](../verification/scoped-device-access.md) and
[endpoint inventory](../verification/scoped-endpoint-inventory.md) for measured
evidence and deployment limits.

Compatibility note: legacy group-management pages retain the `DRAFT_ONLY` mode
field for their prepared-link storage. It is not a user authorization status.
Use each operator member's `restricted` field and the authenticated `/context`
response to determine active restriction; current policy SQL enforces it.
