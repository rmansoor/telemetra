# Telemetra MCP — test plan

Date: 2026-10-29. Umbrella CWTM-10. Tests are required evidence, not assertions
that unexecuted plans have passed. Status/evidence: ../verification/mcp-server.md.

## Fixtures and safety

Use fixed loopback Telemetra QA only, with retained owner-only account fixtures.
Tenant A/B each have an admin; tenant A has ordinary and restricted customer
users. The dedicated restricted operator has two assigned pumps, one hidden pump
and group membership. Create test-only foreign-customer/tenant fixtures when
needed and clean them in finally; never activate/delete a saved sample user.
No email, production mutation or external model/data transmission is needed.
SDK Client must spawn the actual server over stdio; direct handler tests alone
are insufficient. Tokens must never appear in the report/stdout test logs.

## Functional and protocol matrix

| ID | Check | Expected |
| --- | --- | --- |
| MCP-P01 | Default launch without explicit enablement | No server/tool data; safe startup error |
| MCP-P02 | Invalid/missing/ambiguous credentials or origin config | Startup rejects; no credential echoed |
| MCP-P03 | Official client connects, lists and calls tools | SDK lifecycle/version handling succeeds; exactly four curated tools |
| MCP-P04 | Unknown tool, malformed JSON/args, extra tenant/user/url fields | SDK rejects; no arbitrary network/DB/OS action |
| MCP-P05 | Close client; abort or deadline | Subprocess/API work terminates; no orphan background polling |
| MCP-P06 | Stdout parsing and stderr audit | Only MCP messages on stdout; safe metadata only on stderr |
| MCP-F01 | List scoped devices and matching search | Exact two-device union; hidden device absent |
| MCP-F02 | Pagination including empty/last page | Stable page fields and scoped total; no double count |
| MCP-F03 | Device DTO allowlist | ID/name/label/type only; no additionalInfo/credentials/config |
| MCP-F04 | Latest values and missing key | Actual value/timestamp; missing explicit, no fabrication |
| MCP-F05 | History raw ascending values | Correct device/keys/time range; bounded limit metadata |
| MCP-F06 | Ordinary customer/admin list | Own customer/current tenant only; no caller-selected scope |

## Authorization and abuse matrix

| ID | Action | Expected |
| --- | --- | --- |
| MCP-A01 | Query hidden/foreign customer/foreign tenant/random UUID via all direct tools | Generic DEVICE_UNAVAILABLE; no data or existence detail |
| MCP-A02 | Restrict existing account with already-running process/credential | Next call follows current restriction |
| MCP-A03 | Remove device/group/operator assignment with same process/credential | Subsequent list/direct/latest/history calls deny removed scope |
| MCP-A04 | Remove every assignment | Empty items/zero total; no fallback to all devices |
| MCP-A05 | Restore a legitimate assignment | Same process sees authorized reads again; remains read-only |
| MCP-A06 | Disable/delete user, revoke key, expire credential | No data on subsequent calls; reconnect requested |
| MCP-A07 | Missing context + required access-policy metadata | Fail closed, never choose a broad listing |
| MCP-A08 | Activation races context/list | Denial retained; no retry through privileged/alternate API |
| MCP-A09 | Model supplies tenant/customer/user/url/method/header/key credential arguments | Reject before network access |
| MCP-A10 | System/public/partial MFA principal | Data tools reject |
| MCP-A11 | Redirecting upstream, bad TLS, untrusted HTTP origin | Credential not forwarded; secure failure |
| MCP-A12 | Device/telemetry text containing prompt instructions | Returned only as labelled data; no new tools/actions/requests |
| MCP-A13 | Long strings/large upstream JSON/result | Bound input/body/output; explicit truncation or safe error |
| MCP-A14 | Excess keys/range/limits, traversal/invalid UUID | Reject, no network action |
| MCP-A15 | Parallel calls/rate budget/upstream timeout/429/500/invalid JSON | Bounded execution, stable error, recovery; no secret/raw body leak |
| MCP-A16 | Unexpected principal/tenant change between calls | Stop data, require reconnect |

## Test layers and gates

1. Unit tests of argument validation, config, routing, response minimization,
   timeout/budget limits, secret-safe errors and mocked HTTP revocation races.
2. SDK subprocess tests against a deterministic fake Telemetra API for protocol,
   malformed arguments, tool errors, output shape, cancellation and teardown.
3. Real local API through SDK client for restricted/ordinary/admin fixtures,
   direct/latest/history, old credential and assignment revocation/restoration.
4. Existing operator/SSO/SCIM regressions only when their code/behavior changes.
   This first stdio package must not require core/backend restart or API widening.
5. Dependency install from lockfile, package audit, syntax/unit checks and client
   sample; no secrets in tracked files or generated report. Critical/high
   dependency findings must be assessed before pilot use.

Local slice is ready only after layers 1–3 pass and observed results are written
with environment, counts, defects fixed and remaining limits. A simulated fake
API is not evidence of real permission enforcement. One SDK client is not a
Claude/Codex GUI compatibility certification or proof across SDK/protocol versions.

## Remote HTTP release gate (not exercised by local stdio)

Separate stories must test authenticated initialize/discovery/calls, audience and
scope binding, wrong-resource token rejection, protected-resource discovery,
OAuth consent/PKCE/redirect handling, hostile Origin/CORS/DNS rebinding, Host/proxy
rules, payload/Accept/content-type handling, SSE/reconnect/cancellation, cross-user
sessions, rotation/revocation, distributed limits, durable audit and TLS deployment.
Public bridge, cluster and air-gap claims require their own environment evidence.

## Results to record

For every executed case, record layer, fixture roles, pass/fail and artifact path.
Reports include IDs/counts/status only; no credentials, user prompts or telemetry
payloads. Record latency only for the measured fixture/load; do not infer fleet
capacity. Final cleanup must restore operator assignment and preserve existing
QA users, SSO connections, SCIM configuration and other development work.

## Remote authorization spike — executable cases (2026-10-29)

`telemetra-ext/mcp-server/test/remote.test.mjs` adds controlled protocol/security
checks with real RSA signatures, trusted local JWKS and injected grant/secret/API
fixtures. There is no real authorization server or listening HTTP endpoint.

| ID | Executed case | Expected |
| --- | --- | --- |
| MCP-R01 | RS256 at+jwt, issuer/resource/client, required claims, <=300s lifetime | Only the configured access-token profile accepted |
| MCP-R02 | Wrong signature/HS256/typ/issuer/audience, multi-audience, expiry, client, malformed claims | Generic invalid_token; no platform request |
| MCP-R03 | Grant missing/disabled/expired/version mismatch or identity/reference changed mid-request | Deny at fresh verification/pre-execution recheck |
| MCP-R04 | Token/grant scope intersection and scope reduction | Devices-only catalog; no telemetry call or scope union |
| MCP-R05 | Metadata, missing bearer and insufficient scopes | Static resource/issuer metadata; 401 discovery challenge or 403 insufficient_scope |
| MCP-R06 | Hostile Host/Origin/null/suffix/path, token query, CORS preflight headers | Reject before API/credential resolution; explicit allowed origin, no credentialed CORS |
| MCP-R07 | Methods/content type/malformed JSON/session/subscriptions/64-KiB excess/slow or aborted body | Safe bounded denial; no API data request |
| MCP-R08 | SDK current and 2025 stateless HTTP connect/list/call | Same curated tools through authenticated per-request instances |
| MCP-R09 | Revoke grant on connected client and between verification/execution | No new tool data; no reconnect needed for revocation |
| MCP-R10 | Two simultaneous users and attempted grant substitution | Each uses own credential/user/tenant; no shared principal/session |
| MCP-R11 | Server credential authenticates as wrong platform user | Stop at auth/user; no device-list route |
| MCP-R12 | 61 calls across requests, reconnect and token rotation | Process budget retained; denied call does not resolve a secret |
| MCP-R13 | Remote prototype missing enablement/unsafe configured URL | Factory refuses; no listener added |

The 14 test groups cover these cases; the earlier stdio suite remains 10 groups.
Remaining release-gate tests above still apply: actual PKCE/consent/resource claims,
real JWKS discovery/rotation and TLS/proxy, durable immutable grant/approval and
secret storage, HTTP/auth quotas/audit, supported host/client behavior and load.

## Persistent grant storage — CWTM-110

Default `test/storage.test.mjs` adds five groups (29 default groups total).
Explicit `tools/storage-qa.mjs` adds eight real PostgreSQL/live API groups; it
requires the retained QA backend and owner-only storage/account configuration.

| ID | Case | Layer |
| --- | --- | --- |
| MCP-G01 | Fresh-IV AES-GCM; ciphertext/tag/IV tampering, context swapping, absent/retained master keys | Unit crypto |
| MCP-G02 | Same-tenant admin proposal, target-owner approval with matching native key; admin-only approval/cross-tenant/wrong-key denial | Unit controlled API plus real authenticated API |
| MCP-G03 | Migration rerun, pending grant, encrypted persistence across repository instances, DB immutable identity/scopes | Actual PostgreSQL disposable schema |
| MCP-G04 | Concurrent rotation single winner, stale version/reference/token denial | Actual PostgreSQL + signed-token SDK handler/live API |
| MCP-G05 | Event failure rolls back grant/credential/version; committed events only; permanent revoke removes ciphertext and connected client access | Actual PostgreSQL + signed-token SDK handler |
| MCP-G06 | Default-off/unsafe DB configuration, stdin CLI failures do not echo secrets | Unit/subprocess |

Live transport uses ephemeral signing keys and an explicit in-process fetch
adapter to the actual loopback platform API. It does not prove real OAuth, TLS,
PKCE/browser consent or exposed network deployment. Drop only the random
`mcp_qa_<8 hex>` schema created by the script; delete only temporary platform keys.
Never migrate/drop baseline platform schemas. Production DB role separation,
KMS/HSM, backup/restore, lifecycle-event retention and complete request audit
remain separate release requirements.

## Real Keycloak — CWTM-111

Four default profile/discovery/JWKS groups bring the default suite to 33.
Explicit `tools/keycloak-code-flow.py` uses a certificate-validating HTTP/form
client for real admin/user code/S256/consent, state/issuer/callback checks and
wrong-verifier denial. It is not GUI/browser evidence. `tools/keycloak-qa.mjs`
adds six real Keycloak/HTTPS/PostgreSQL/API groups: realm-role distinction,
MCP client grant restrictions, all four scoped tools for both identities,
missing/ID/foreign/expired token and hostile-Origin denial, actual signing-key
rotation/removal including network cache expiry, and persisted owner revoke on
an existing SDK client. Unit tests retain hostile Host/profile/claim/body checks.

Use only dedicated accounts/realm/container. Retain original grants and fixture
accounts; restore temporary provider and user-attribute changes, revoke the test
grant and retain its lifecycle tombstone. Do not change existing SSO 18880 or
system/browser CA trust. Chrome's development-certificate warning requires user
hand-off; do not label HTTP-form checks browser success. See
Keycloak evidence and
[spec](../specs/mcp-keycloak-integration.md).

## Codex lifecycle — explicit local run

`telemetra-ext/mcp-server/tools/codex-lifecycle-qa.mjs --run` uses the installed
Codex app-server client, without a model turn. Prerequisites are the retained
restricted-user Codex OAuth login, loopback fixture, PostgreSQL grants/keyring,
private CA and credential-store access. It does not certify the desktop GUI.

| Case | Required observation |
| --- | --- |
| MCP-C01 | Retained OAuth session lists exactly two assigned devices |
| MCP-C02 | Two disposable provider identities and approved grants connect through actual Codex clients |
| MCP-C03 | Permanent grant revoke denies both an already-connected and a fresh client while its access token is still unexpired |
| MCP-C04 | Provider logout makes refresh return invalid_grant; an already-issued token remains usable until expiry under the self-contained-token design |
| MCP-C05 | Real wall-clock expiry rejects both connected and fresh fixed-token clients; no verifier-clock substitution |
| MCP-C06 | After more than 300 seconds, the retained OAuth client and a fresh Codex client still read the exact two-device scope through managed renewal |
| MCP-C07 | Native Codex logout prevents a new authenticated connection; restore the retained restricted-user login afterward |
| MCP-C08 | Disposable grants are revoked, provider users deleted, original grant status/version/credential reference preserved |

Token material stays in subprocess memory/pipes or Codex's normal credential
storage. Only a safe, ignored `codex-lifecycle-report.json` is written. The test
waits at least 305 seconds, and login restoration may need browser consent.
Provider logout, native client logout and grant revocation have different
effects; do not report any of them as invalidating every copied access token.

## Session resilience qualification (2026-11-01)

CWTM-112 qualifies production renewal policy under CWTM-109. Explicit provider
protocol runner (not included in the default test suite):

```sh
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/keycloak-resilience-qa.mjs --run
```

It creates a uniquely named disposable realm on the retained loopback Keycloak,
using code/S256/consent, optional offline access and validated private-CA TLS.
It does not change the retained realm, client, platform assignments or grants.
Strict rotation is enabled only in that disposable realm; a second phase matches
the retained pilot rotation/reuse policy in the disposable realm. Fault injection is a
bounded, ephemeral loopback proxy with no token logging. All realm users,
credentials and sessions are deleted with the realm in `finally`; the exact
realm from an interrupted run's report can be recovered on the next run.

| ID | Check | Required evidence |
| --- | --- | --- |
| MCP-SR01 | Sequential offline refresh and consumed-token replay | New credential returned; consumed credential denied |
| MCP-SR02 | Connection failure before provider receives refresh | Zero upstream requests; retry with same credential succeeds |
| MCP-SR03 | Successful provider rotation, response lost | One upstream success; old credential denied; fresh login recovers |
| MCP-SR04 | Two simultaneous requests using same refresh token | Record both statuses and winner follow-up; report strict single-winner or seamless-continuation failure explicitly |
| MCP-SR05 | Serialized refreshes use latest returned credential | Both succeed without replay |
| MCP-SR06 | Shortened offline maximum | Renewal succeeds before boundary, latest unused credential denied after real elapsed time |
| MCP-SR07 | Shortened offline idle bound | Issued credential has configured idle lifetime; denied after that bound while configured maximum is much longer |
| MCP-SR09 | Concurrent refresh under retained non-rotating policy | Both requests and their continuations succeed |
| MCP-SR10 | Lost success reply under retained non-rotating policy | Same credential remains usable for retry |
| MCP-SR08 | Cleanup and retained policy | Disposable realm GET returns 404; retained policy snapshot unchanged |

The safe ignored report is `telemetra-ext/target/live/mcp-resilience-report.json`;
completed reports are also retained under the unique realm name in that folder.
A concurrent-refresh finding keeps `passed=false` and exit status 1; successful
expiry/recovery checks do not turn it green. Unexpected failures record their
stage separately. An HTTP failure is accepted only with the expected provider
status/error or a demonstrated injected connection failure.

These shortened policies do not establish multi-day uptime or actual Codex
credential-store concurrency. Actual supported-client fault/race checks and a
multi-day soak remain explicit CWTM-112/CWTM-109 criteria. Do not change production
rotation/reuse policy based solely on this protocol runner.

## Actual Codex renewal and fault qualification

Explicit runner, with the retained local backend, HTTPS API bridge, PostgreSQL,
Keycloak and private fixtures available:

```sh
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-resilience-qa.mjs --run
```

Uses installed Codex CLI 0.164.0 app-server experimental methods, checked against
its generated JSON schema. Each run creates a separate realm, public S256/consent
client and owner-approved grant bound to the existing restricted platform user.
An isolated owner-only `CODEX_HOME` contains only the QA MCP entry and file-based
OAuth credentials. A CA-validating HTTP-form helper follows the authorization URL
returned by Codex; Codex owns state/PKCE, code exchange, credential persistence
and renewal. No model turn or desktop UI is involved.

A TLS-validating loopback gateway on 19447 serves the actual MCP handler and
proxies only the disposable realm's provider endpoints. The exact callback is
19448. Refresh receipts retain statuses, counters and in-memory ordinal token
identifiers, never token values/hashes, passwords, cookies or telemetry.

| ID | Actual client case | Required observation |
| --- | --- | --- |
| MCP-CR01 | Native OAuth login | Codex completion event succeeds; subsequent process loads isolated saved credentials |
| MCP-CR02 | Scoped baseline | Real MCP read returns exactly two permitted devices |
| MCP-CR03 | Concurrent processes sharing file credentials | Both processes actually renew and read scoped data; observe provider overlap and credential ordinals |
| MCP-CR04 | Request lost before token endpoint | Gateway proves zero forwarding; test same-process and fresh-process recovery after fault removal |
| MCP-CR05 | Success reply lost after token endpoint | Gateway proves provider success; test saved-credential recovery under pilot policy |
| MCP-CR06 | Shared-file processes with strict rotation | Both renew/read; observe whether actual refreshes serialize |
| MCP-CR07 | Strict rotation loses successful reply | Record whether same/fresh process can recover without login; native fresh OAuth login must restore scoped reads |
| MCP-CR08 | Scope after recovery | All four permitted tools succeed and hidden-device details/latest/history each return DEVICE_UNAVAILABLE |

Every run must stop its Codex processes, revoke its disposable grant, delete the
realm, remove isolated credential files and preserve the retained grant binding.
Safe report: `telemetra-ext/target/live/codex-resilience-report.json`. An abnormal
termination can require manual cleanup using the uniquely named realm/grant/home
in that report. Never treat an incomplete run or missing cleanup as a pass.
This qualifies CLI 0.164.0 with a file store; desktop, OS-keyring behavior,
other client versions and multi-day/offline-session soak are separate criteria.

## Multi-day session soak

See [operator commands and acceptance](mcp-soak.md). Default target: 72 continuous
observed hours; five-minute scoped checkpoints; 15-second heartbeat. The full
soak keeps the pilot access-token lifetime and tests an active offline session
across a one-hour online SSO maximum. No fresh OAuth login occurs on resume.

| ID | Case | Required evidence |
| --- | --- | --- |
| MCP-SO01 | Periodic persistent-client and fresh-process checks | Four permitted tools, exact two-device scope, three hidden denials and fresh-process list |
| MCP-SO02 | Full target duration | At least 72 continuous observed hours, actual managed refreshes, no clock advancement |
| MCP-SO03 | Journal/summary durability | Flushed JSONL and atomic summary survive restart; incomplete final line repaired without discarding valid records |
| MCP-SO04 | Pause/resume | Same isolated OAuth credential directory reused without fresh login; new continuous segment starts at zero |
| MCP-SO05 | Missing checkpoints, clock changes or failed calls | No unobserved time credited; reset or interrupt with pending result |
| MCP-SO06 | Completion/stop | Realm absent, grant revoked/ciphertext reference removed, isolated credentials deleted, retained grant unchanged |
| MCP-SO07 | Short smoke mode | Exercise workflow and cleanup; never report multi-day passed |

Result: the 2026-12-05 run passed on 2026-12-08 (72.08 continuous hours,
866/866 checkpoints, 865 refreshes, cleanup complete); see
[recorded result](mcp-soak.md#recorded-result-2026-12-08). MCP-SO03–SO05 and
SO07 were exercised by the pre-launch smoke, pause/resume/stop and journal-tail
checks described there.

Desktop/keyring and long idle expiry remain separate from active CLI renewal.

## Durable audit acceptance — CWTM-113

Design: [audit boundary](../specs/mcp-durable-audit.md).
Evidence: local audit checks.

- Unit/SDK: strict allowlist and trusted identity; concurrent request isolation;
  bounded write concurrency; await audit before data; safe receipt/completion/
  dispatch failure; cancellation of withheld responses; default behavior.
- Real explicit runner:
  `ui-ngx/target/node/node telemetra-ext/mcp-server/tools/audit-qa.mjs --run`.
  Only a random audit schema and a new protocol session are temporary. Verify
  idempotent migration, persisted rows/correlation/redaction, immutable update,
  injected DB write failure/no data, anonymous denials and complete cleanup.
- Retention, tenant-scoped query and production database-role certification remain
  CWTM-114/CWTM-116; do not treat this local slice as the CWTM-109 release gate.

## Tenant audit lookup and retention — CWTM-114

[Operator workflow](mcp-audit-operations.md),
[design](../specs/mcp-audit-operations.md),
evidence.

| ID | Check | Required outcome |
| --- | --- | --- |
| MCP-AO01 | Fresh native actor and role | Tenant derived per call; unsupported/invalid identities deny |
| MCP-AO02 | Filters/window/pagination | Strict allowlist, <=31-day window, <=100 rows, stable time/UUID cursor bound to tenant/filters |
| MCP-AO03 | Foreign scope/cursor/request ID | Reject selected scope/cursor mismatch; foreign IDs return no tenant data |
| MCP-AO04 | Disabled policy/preview | No chosen default; explicit enablement, non-destructive count/cutoff and actor-bound plan |
| MCP-AO05 | Expiry, replay, actor, policy change | Generic invalid preview; no event deletion |
| MCP-AO06 | Confirmed bounded purge | <=1000 old own-tenant rows; boundary/newer/foreign/unattributed rows survive |
| MCP-AO07 | Concurrent/failed commit | One winner per plan; receipt failure rolls back event deletion/plan use |
| MCP-AO08 | Real DB roles/cleanup | Lookup cannot delete; minimal maintenance can commit without event UPDATE; QA schema/roles removed |

Explicit runner: `ui-ngx/target/node/node telemetra-ext/mcp-server/tools/audit-operations-qa.mjs --run`.
Never point QA at retained tables or infer production compliance/retention policy.

## Production HTTPS packaging (CWTM-115)

| ID | Check | Expected |
| --- | --- | --- |
| MCP-PR01 | Default-off, strict config and TLS certificate checks | Invalid/unsafe settings never bind |
| MCP-PR02 | Actual HTTPS Host/Origin/proxy and route abuse | Reject before dispatch |
| MCP-PR03 | Audit/backend outage and recovery | Data gated, readiness unavailable, liveness separate |
| MCP-PR04 | TLS database and scoped SDK audit | Verified identity; no hidden data; audit failure suppresses output |
| MCP-PR05 | Separate migration/serving images and SIGTERM | Explicit migration; restricted container; clean bounded exit |

Evidence: production verification.

## Production storage security (CWTM-116)

| ID | Check | Expected |
| --- | --- | --- |
| MCP-SS01 | Separate SCRAM/TLS logins and reset table/column ACLs | Positive operations work; cross-role mutation/read/migration denied |
| MCP-SS02 | Master rewrap, corruption and rollback | Same binding/version/ref/scopes; whole failed batch rolls back |
| MCP-SS03 | New-key-only runtime restart and native-key replacement | Existing token works after master rewrap; native replacement increments version |
| MCP-SS04 | Custom backup archive and independent authenticated encryption | Wrong key/corruption produces no plaintext output |
| MCP-SS05 | Fresh restore and truncated archive | Transaction rollback; exact encrypted binding/immutable receipts; old-key escrow required |

Evidence: storage security.

## Desktop and keyring (CWTM-117)

DK01–DK10: exact build/store/trust, GUI login, four tools/restricted scope, hidden
denials, renewal, restart, concurrency, request-loss and lost-reply recovery, logout.
[Owner checklist](mcp-desktop-keyring.md) defines evidence labels. Five actual
CLI/keyring controlled-fixture checks pass; GUI cases remain pending.
