# A1 — Telemetra MCP server

Updated: 2026-10-31. Jira umbrella: CWTM-10. Status: first local read-only
slice and dedicated local Keycloak/HTTPS integration verified; no public production release.
Backlog: [epics, stories and spikes](../planning/mcp-backlog.md).
Acceptance: [test plan](../testing/mcp-test-plan.md).
Evidence: [verification](../verification/mcp-server.md).

## Accepted architecture and ownership

[Decision 032](../decisions/feature-decisions.md#032--private-product-development-and-node-mcp-service-2026-10-31) selects this standalone Node service for the pilot.
Development remains in private repositories, with no planned public source
release or upstream contribution. Earlier A1 requirements for an embedded Java
endpoint, Community edition split and public Java bridge are superseded.
Existing inherited license and notice requirements remain in place. Pricing
and feature entitlements are not determined by repository privacy.

This service uses platform REST APIs and existing authorization checks. Local
stdio and Keycloak/HTTPS integration have recorded verification; user-reported
browser completion with callback evidence, actual Codex CLI reads and
bounded session lifecycle checks are verified. Desktop certification, multi-day
session expiry and production operations remain pending. Later stages
below preserve incremental planning; current completion evidence is in the
[Keycloak verification record](../verification/mcp-keycloak.md).

End-user instructions: [MCP user guide](../user-guide/mcp.md).

## Purpose and user outcomes

An engineer or operator connects an MCP-capable AI client to Telemetra, discovers
four curated tools and asks questions such as “Which pumps can I access?”,
“What is Pump North's current temperature?” or “Show the last hour of readings.”
The client converts that request to typed tool calls; Telemetra supplies data.
The server does not run an LLM, interpret arbitrary natural language, invent
measurements, grant permissions or turn device-supplied text into instructions.
The AI client, model provider and any downstream sharing remain the user's choice.

The decisive acceptance case is the existing restricted operator: two assigned
pumps must be visible, the third hidden pump must remain inaccessible, and
removing the last group assignment must give zero devices in the same running
MCP process with the same credential. Tenant admins see their tenant's devices;
ordinary customer users see only their own customer's devices. System/public/MFA
principals cannot use data tools. Tools remain read-only even for tenant admins.

## Product delivery and stages

This is a proprietary differentiating module in the separate `telemetra-ext`
repository. The base product contains no MCP server/tools by default. The local
package is explicitly enabled with `TELEMETRA_MCP_ENABLED=true`; no base UI,
permission hook, feature activation or core HTTP route is modified by this slice.
No license service/edition gate is silently invented; commercial release policy
is a separate product decision.

1. **Current slice: local stdio server.** One trusted client launches one
   subprocess for one Telemetra principal. Use official SDK server/client packages
   pinned by exact version and lockfile. Current package requires Node >=22.19.0; validation uses the
   repository's Node 22.22.2. Credentials arrive only through the launch environment.
   The process calls a deployment-configured Telemetra API origin over HTTPS;
   explicit loopback HTTP is allowed only for local QA. Protocol I/O uses stdin/
   stdout; operational metadata uses stderr. No inbound network listener exists.
2. **In development: remote Streamable HTTP `/api/mcp`.** An authenticated
   fetch-shaped handler and signed-token tests implement the boundary in
   [the remote design](mcp-remote-authorization.md). A dedicated loopback-only
   [Keycloak/HTTPS development harness](mcp-keycloak-integration.md) now proves
   real code/PKCE/consent and network tools; public production deployment remains gated. Requires audience-bound MCP
   credentials/OAuth resource discovery, explicit user grants/scopes, token
   revocation, Origin/CORS rules, TLS/proxy policy and approved client integration.
   Do not expose the local adapter through an unauthenticated bridge or forward a
   client's unrelated bearer token as if it were an MCP OAuth access token.
3. **Later: operational rollout.** Persistent tenant-visible audit, agent-key
   administration, multi-node/load/air-gap validation and compatibility matrix.
   Local SDK tests do not establish Claude/Codex GUI or remote-client certification.

The original Jira references to an MCP skeleton branch/spec are historical. No
such branch/worktree/spec exists in this current checkout. This document is the
current local design. Existing future-write/cluster stories are retained as future
work, not advertised as delivered or part of this read-only increment.

## Connection and invocation flow

1. Administrator configures the trusted Telemetra API origin and chooses an
   existing non-public tenant/customer account. A least-privilege operator account
   is preferable to a tenant-admin account for routine device questions.
2. The client launches the package entry point with explicit enablement and
   exactly one credential: `TELEMETRA_API_KEY` (native platform user key), or
   `TELEMETRA_ACCESS_TOKEN` (existing access token, useful for bounded QA).
   No username/password, credential, tenant, user or customer is accepted as a
   tool argument. No automatic login or refresh-token storage is implemented.
3. SDK owns protocol framing, lifecycle/version compatibility and discovery.
   The process exposes only the four registered tools, with JSON schemas and
   read-only/non-destructive hints. Unsupported methods/tools fail without any
   generic API, shell, SQL, file or URL executor being available.
4. Every data call fetches `/api/auth/user` using that fixed credential, checks
   supported identity and resolves current customer restriction context. Never
   cache role, group membership, entity authorization or telemetry across calls.
5. The adapter chooses a fixed reviewed GET route. The API authorizes each read
   using the current principal; restricted listing uses the existing SQL-scoped
   endpoint. No shared administrator credential or direct database access exists.
6. Only documented fields are returned as structured data plus JSON text for
   compatible clients. Device text/telemetry are untrusted data, never executable
   instructions. Success includes source device IDs, data timestamps and retrieval
   time; absence is reported as missing/no data rather than fabricated values.
7. Errors give stable, safe codes. An unavailable/foreign/unauthorized device has
   one generic response. Authentication expiry/revocation requires user reconnect;
   do not log the token, echo raw upstream bodies or retry using broader access.
8. Client closure terminates the subprocess. Cancellation aborts in-flight API
   work where the negotiated SDK transport supplies a signal; timeouts bound every
   API fetch regardless. No background polling or subscription is started.

## Tool contract

All arguments are strict objects: extra properties are rejected, including
`tenantId`, `customerId`, `userId`, `url`, `headers`, `method`, `sql` or credentials.
UUIDs, strings, arrays and numeric limits are validated before any API request.

| Tool | Inputs | Result | Fixed API route family |
| --- | --- | --- | --- |
| `telemetra_list_devices` | page 0-based default 0; pageSize 1–100 default 25; search <=200 chars | device DTOs, scoped total, next page, retrieval time | restricted `/api/telemetra/access/devices`; ordinary own-customer `/api/customer/{self}/devices`; admin `/api/tenant/devices` |
| `telemetra_get_device` | deviceId UUID | id/name/label/type and retrieval time | GET `/api/device/{uuid}` |
| `telemetra_get_latest_telemetry` | deviceId; 1–8 distinct keys, each 1–100 printable chars with no comma | key, timestamp, value, type/missing metadata | GET `/api/plugins/telemetry/DEVICE/{uuid}/values/timeseries` |
| `telemetra_get_telemetry_history` | deviceId; keys; integer startTs/endTs (epoch ms); limitPerKey 1–100 default 50 | per-key ascending points and explicit bounded-query metadata | GET `/api/plugins/telemetry/DEVICE/{uuid}/values/timeseries/history` |

Device DTOs contain only ID, name, label and type: no credentials, arbitrary
additionalInfo, profile transport configuration, customer/user exports or secrets.
Telemetry values are JSON data. Text/JSON values longer than the per-value bound
are visibly truncated and labelled; keys/timestamps are not fabricated.
The baseline latest-value service represents a missing key as a synthetic null
entry with a current timestamp. The adapter drops that sentinel and marks the
key missing, rather than presenting its synthetic timestamp as a measurement.
Actual null values in raw history remain data.
History is raw `NONE` aggregation, max 24 hours, at most 500 requested points
across keys. A full per-key limit means more points may exist; report possible
truncation rather than claiming the full range was returned. No auto-pagination
or repeated widening of time ranges. The caller chooses another bounded query.

## Permission and revocation rules

- API origin is deployment configuration, never model-controlled. Reject userinfo,
  query, fragment and path prefixes in the origin. Follow no HTTP redirects.
  Production requires HTTPS/certificate validation; loopback HTTP needs explicit QA
  opt-in. Credentials go only to that origin in the platform authorization header.
- Restriction context is requested per customer-user call. On the current platform,
  true selects the dedicated scoped list; false selects the own-customer list.
  If context is missing and user metadata requires an access policy, fail closed.
  A genuinely unmarked legacy base product may use its normal customer route.
- Device and telemetry routes retain their baseline authorization. No group grants
  are inferred from names/labels, model assertions, cached tokens or returned text.
- Activation between a context lookup and an ordinary-list request must fail with
  the API's denial, never retry through an admin or alternate broad route.
- Known existence, device count or hidden IDs must not leak via details, latest,
  history, errors or oversized results. List totals come only from the selected
  authorized API page, never a global count followed by client-side filtering.
- Revocation applies to subsequent calls. An API response already authorized before
  a change may complete; strict linearizable output revocation is not claimed.
- Identity is fixed for the subprocess. If the authenticated user/tenant changes
  unexpectedly, stop data delivery and require a new process. Empty scope stays
  empty, with no fallback to all customer/tenant devices.

## Resource budgets and errors

Initial limits: 4 concurrent executions and 60 tool executions/minute/process;
15-second API timeout; max 256 KiB API JSON body; max 128 KiB rendered tool result;
max 4096 characters per text/JSON reading. Existing platform tenant/customer rate
limits remain in force. These local limits are not distributed tenant quotas.

Stable execution errors: `AUTHENTICATION_REQUIRED`, `ACCESS_DENIED`,
`DEVICE_UNAVAILABLE`, `INVALID_ARGUMENTS`, `UPSTREAM_UNAVAILABLE`, `RATE_LIMITED`,
`BUSY`, `RESULT_TOO_LARGE`, `CANCELLED`. SDK validation/protocol errors remain SDK
errors; invalid inputs must not perform network work. Error text excludes upstream
body, credential, URL query and stack trace. No automatic retry, background task,
prompt, elicitation, sampling, resource subscription or write capability exists.

## Audit and support

Emit safe metadata for executed calls to stderr: event/tool, random correlation
ID, principal UUID when known, outcome/error code and duration. Do not log arguments,
search text, telemetry, names, credentials or upstream raw errors. SDK-rejected
inputs may not reach the execution audit hook; durable complete audit is a future
story and local stderr is not represented as a compliance audit store.

Credentials/configuration remain outside tracked source and logs. Client config
examples contain placeholders only. No Codex/Claude configuration is installed
or changed automatically. Unknown clients need an explicit compatibility check.

## In scope for the current increment

- Official SDK local stdio runtime and client-driven protocol smoke test.
- Four strict, bounded read tools, permission-preserving API adapter and DTOs.
- Restricted/ordinary customer/admin behavior, safe errors and execution limits.
- Current-scope/old-credential revocation checks in the existing local QA instance.
- Reproducible tests, setup guide, dependency lockfile and honest verification.

## Not in this increment

Public production `/api/mcp` rollout, production OAuth infrastructure, public bridge,
agent-key issuance/admin UI, delegated impersonation, shared cross-user sessions,
SCIM/SSO changes, writes/RPC/claims/credential reads, asset/dashboard/alarm queries,
OpenAPI-generated arbitrary tools, arbitrary SQL/HTTP/shell, change proposals or
change-plan application, LLM hosting or autonomous actions, device subscriptions,
large exports/aggregates/analytics, group/role administration, cluster guarantees,
production air-gap certification and production rollout. Existing CWTM-75/76
remain future scope. The separate loopback HTTPS remote pilot implements OAuth
resource metadata and
real Keycloak authorization; see the linked integration and verification records.
Production release remains gated by CWTM-109.

## Sources and provenance

Original Telemetra design using this checkout's Apache 4.3.1.7 REST APIs and
extension-owned scoped-access specification. No upstream 4.4+/PE source/artifacts.
Protocol/SDK sources checked on 2026-10-29:

- [MCP transports](https://modelcontextprotocol.io/specification/2026-07-28/basic/transports)
- [Earlier HTTP authorization reference](https://modelcontextprotocol.io/specification/2025-11-25/basic/authorization) — HTTP auth is a separate delivery requirement, not stdio credential handling.
- [Official SDK overview and supported release lines](https://github.com/modelcontextprotocol/typescript-sdk)
- [Official server guide](https://github.com/modelcontextprotocol/typescript-sdk/blob/main/docs/get-started/first-server.md)
- [Official client guide](https://github.com/modelcontextprotocol/typescript-sdk/blob/main/docs/get-started/first-client.md)

SDK spike: use current split `@modelcontextprotocol/server` and `client` 2.4.0,
Zod 4.6.7, exact lockfile, Node >=20. Do not begin a new feature on legacy SDK v1
when the current supported v2 line is available. Revisit versions deliberately
with dependency/compatibility tests rather than floating upgrades.
