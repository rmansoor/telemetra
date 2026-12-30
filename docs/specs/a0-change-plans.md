# Spec: A0 — Change plans (plan → review → apply → undo)

| Item | Value |
|---|---|
| Spec author | AI agent (fresh session, clean-room rules applied), 2026-10-24; revised 2026-10-25 to apply [`a-track-decisions.md`](a-track-decisions.md) |
| Implementer | TBD by the product owner (must differ from the spec author) |
| Reviewer | TBD by the product owner |
| Date signed off | |
| Edition | **Community** (Apache 2.0, in this platform repository): create, review, diff, apply, undo, single approver, agent keys, default retention, approval/deny policy rules. **Standard** (`telemetra-ext`): auto-apply policy rules, approver notifications. **Enterprise** (`telemetra-ext`): second approver (on by default with the compliance pack), retention up to 7 years, plan export for SIEM. See "Editions" below |
| Overlaps with | Partly with the review/approval step of ThingsBoard PE's "AI Assistant" approval cards and the ThingsBoard CLI's "design shown for approval" step, as publicly described. Neither publicly describes a stored, diffable, policy-governed and reversible change object shared by all channels. ThingsBoard CE 4.3 version control (`EntitiesExportImportService`, Apache 2.0, in our repository) is related but works on git commits of whole entities, not reviewable plans. |

## Sources used

Only public material, plus our own Apache 2.0 repository.

| Source | Link or description | Date read |
|---|---|---|
| ThingsBoard docs, "AI Assistant" (PE user guide) | https://thingsboard.io/docs/pe/user-guide/ai-assistant/ — proposed changes shown as cards the user approves | 2026-10-24 |
| ThingsBoard docs, "CLI solutions" (PE user guide) | https://thingsboard.io/docs/pe/user-guide/cli-solutions/ — design shown for approval; deploy is a separate step; UI edits are overwritten unless pulled first | 2026-10-24 |
| RFC 6902 (JSON Patch), RFC 7386 (JSON Merge Patch), RFC 8785 (JSON Canonicalization Scheme) | https://www.rfc-editor.org/rfc/rfc6902, https://www.rfc-editor.org/rfc/rfc7386, https://www.rfc-editor.org/rfc/rfc8785 — patch representation and canonical hashing | 2026-10-24 |
| Telemetra repository (`product/main`, baseline ThingsBoard CE `v4.3.1.7`, Apache 2.0) | Files cited by path below | 2026-10-24 |
| Track A specs | `a1-mcp-server.md`, `a2-solution-builder-cli.md`, `a3-in-app-assistant.md`, `a-track-overview.md` | 2026-10-24 |
| Product owner decisions | [`a-track-decisions.md`](a-track-decisions.md) (internal) and `docs/pricing-strategy.md` (edition table) | 2026-10-25 |

## Customer problem

Track A lets three channels change a tenant's configuration: an AI client over
MCP (A1), the solution builder CLI (A2) and the in-app assistant (A3). If each
channel has its own way of previewing, confirming and undoing changes, a
security officer has three things to review, operators learn three habits, and
an AI client can do what the assistant may not. Enterprise buyers ask the same
questions of all three: who proposed this change, who approved it, what exactly
changed, and how do we undo it.

A change plan answers those questions once. Every configuration change from
Track A is a plan: a stored, diffable list of operations that a person (or a
tenant policy) approves before it is applied, that records who or what
proposed and approved it, and that can be rolled back. The need comes from
`docs/enterprise-priorities.md` (A3: "must not change anything silently"; C3
audit log) and from the A2 requirements "a preview of exactly what will
change" and "a way back".

**Pilot customer: William Gas**, a gas company, pilots all of Track A: MCP and
the CLI core in months 2–3 and the assistant in months 4–5
(`a-track-overview.md`, "Pilot"). Every change they make through Track A goes
through change plans, so the pilot is also the first real use of A0. A second
pilot, ideally an integrator, is still wanted. Nothing else about William Gas
is recorded yet; what we need to learn from them is listed under "Open
questions".

Change plans are the idea that sets Telemetra apart, so the core is free: it
ships in the Apache 2.0 platform (Community). Customers pay for the controls
larger organisations need: auto-apply rules and approver notifications
(Standard), a second approver, long retention and SIEM export (Enterprise).

## Behavior

### What a change plan is

A change plan belongs to one tenant and holds an ordered list of
**operations**. Each operation creates, updates or deletes one configuration
entity.

| Field | Meaning |
|---|---|
| `id`, `tenantId` | Plan ID; owning tenant (from the proposer, never from the request body) |
| `title`, `summary` | Short human text. AI channels fill it; the server never trusts it for anything but display |
| `origin` | Set by the server from the calling channel: `MCP`, `CLI`, `ASSISTANT`, `REST`, `UI`. Plus `clientName`/`clientVersion` (MCP `clientInfo`, CLI `User-Agent`), `agentKeyId` (see "Agent keys"), `aiModelId` and `conversationId` when an AI generated it, `sourceRef` (CLI plan name and git commit when supplied) |
| `proposedBy` | The user whose credential created the plan |
| `state` | See lifecycle below |
| `planHash` | SHA-256 of the RFC 8785 canonical JSON of the operations and title, fixed when the plan is submitted |
| `risk` | Highest risk class of its operations |
| `approvals[]` | User or policy rule, time, comment, `planHash` approved |
| `appliedBy`, `appliedAt`, `rollbackOf`, `rolledBackBy` | Execution and undo links |
| `ops[]` | Operations (below) |

Operation fields:

| Field | Meaning |
|---|---|
| `seq` | Position in the plan |
| `ref` | Local name, unique in the plan (e.g. `pump-profile`); other ops point to it before it has an ID |
| `action` | `CREATE`, `UPDATE`, `DELETE` |
| `entityType` | One of the supported types (below) |
| `entityId` | Target for `UPDATE`/`DELETE`; empty for `CREATE` |
| `expected` | For `UPDATE`/`DELETE`: the `version` read when the plan was made and a fingerprint (SHA-256 of the canonical live JSON without server-managed fields) |
| `desired` | Full desired entity JSON for `CREATE`/`UPDATE` (validated by strict deserialization into our `common/data` classes) |
| `refBindings` | JSON Pointer in `desired` → `ref` of another op, filled with that op's ID at apply time |
| `patch` | RFC 6902 patch from live to desired, computed by the server for display and rebase |
| `before` | Live JSON captured at apply time, used for rollback (masked in all API output) |
| `result` | Entity ID and version after apply, or the error |

Supported entity types in v1, all of which implement `HasVersion` in our code
(`common/data/src/main/java/org/thingsboard/server/common/data/HasVersion.java`):

| Type | Platform class | REST endpoint used for apply |
|---|---|---|
| `DEVICE_PROFILE` | `DeviceProfile.java` | `/api/deviceProfile` (`DeviceProfileController.java`) |
| `ASSET_PROFILE` | `asset/AssetProfile.java` | `/api/assetProfile` (`AssetProfileController.java`) |
| `RULE_CHAIN` | `rule/RuleChain.java` + `rule/RuleChainMetaData.java` (one op covers both) | `/api/ruleChain`, `/api/ruleChain/metadata` (`RuleChainController.java`) |
| `CALCULATED_FIELD` | `cf/CalculatedField.java` | `/api/calculatedField` (`CalculatedFieldController.java`) |
| `ALARM_RULE` | `cf/AlarmRuleDefinition.java` | `/api/alarm/rule` (`AlarmRuleController.java`) |
| `DASHBOARD` | `Dashboard.java` | `/api/dashboard` (`DashboardController.java`) |
| `DEVICE`, `ASSET` | `Device.java`, `asset/Asset.java` | `/api/device`, `/api/asset` (no credentials) |
| `RELATION` | `relation/EntityRelation.java` | `/api/relation` (`EntityRelationController.java`) |
| `ATTRIBUTES` | `kv/AttributeKvEntry.java` (`SERVER_SCOPE`, `SHARED_SCOPE` only) | `/api/plugins/telemetry/.../attributes/...` (`TelemetryController.java`) |
| `CUSTOMER` | `Customer.java` (implements `HasVersion`; title and contact fields only) | `/api/customer` (`CustomerController.java`) |
| `DASHBOARD_ASSIGNMENT` | A dashboard–customer pair. `CREATE` assigns, `DELETE` unassigns. It has no version of its own, so `expected` holds the dashboard's `version` and its `assignedCustomers` set (`DashboardInfo.java`) | `POST`/`DELETE /api/customer/{customerId}/dashboard/{dashboardId}` (`DashboardController.java`) |

`CUSTOMER` and `DASHBOARD_ASSIGNMENT` are new in this revision: A2 v1 creates
customers and assigns dashboards to them (decision A2-2).

Not supported, by design: device credentials, users (including customer
users: they involve credentials and invitation e-mails and wait for P2 roles),
tenants, API keys and AI models (they hold secrets or identities).
**Operational actions** such as acknowledging or clearing alarms, sending RPCs
or OTA updates are out of change plans and out of Track A v1 (decision A0-6):
they are not configuration.

### Lifecycle

```
DRAFT ──submit──► PROPOSED ──approve──► APPROVED ──apply──► APPLYING ──► APPLIED ──rollback──► (inverse plan) … ──► ROLLED_BACK
  │                 │  │  │                 │                    └──► FAILED (changesMade=false | PARTIAL)
  └─withdraw─┐      │  │  └─reject──► REJECTED
             ▼      │  └─(7 days)──► EXPIRED
         WITHDRAWN  └─(target changed)──► CONFLICTED ──rebase──► new PROPOSED plan; old one SUPERSEDED
```

- `DRAFT` is editable (the assistant or CLI may still be building it).
  `PROPOSED` and later states are immutable; a change means a new plan.
- Approve and apply are separate states so a plan can be approved now and
  applied in a maintenance window. The default UI action is "Approve and
  apply".
- A policy rule may approve a plan automatically at submit time (see
  "Policy"); the plan then goes straight to `APPLYING`.

### Review

- `GET .../diff` returns, per operation: action, entity, risk class, field-level
  differences (JSON paths, old → new, server-managed fields such as `id`,
  `createdTime`, `version`, `tenantId` ignored), live status (`ok`,
  `conflict: changed since plan`, `conflict: deleted`, `conflict: name taken`)
  and a short generated sentence ("Raise threshold of *Pump high temperature*
  from 80 to 90"). The text form is deterministic: the same plan and live state
  give byte-identical output.
- Secret-looking fields (`provisionDeviceSecret`, and any rule-node
  configuration field whose name matches `password|secret|token|apiKey|credentials`)
  are shown as `••••` in diffs, events, MCP tool output and exports.

Risk classes:

| Class | Operations |
|---|---|
| `LOW` | Create or update a dashboard; create a device or asset without a profile change; set attributes; create or update a customer |
| `MEDIUM` | Create or update a device/asset profile, alarm rule or calculated field; create a relation; assign a dashboard to a customer (it becomes visible to that customer's users) |
| `HIGH` | Any `DELETE`; any rule-chain change; any rule chain that contains a node able to call out of the platform (REST API call, MQTT, Kafka, e-mail, SMS, AI request node, script nodes) |

### Approve, apply and conflicts

1. **Approve** needs the `planHash` the reviewer saw. A different hash (the
   reviewer saw an older version) returns 409. The approver must be a tenant
   administrator of the plan's tenant, or a customer user approving a plan
   whose operations all target their own customer's entities and that their
   permissions allow. Community has a single approver. With the tenant
   setting `requireSecondApprover` (Enterprise; off by default, **on by
   default when the Enterprise compliance pack is active**, decision A0-3), the
   proposer cannot approve their own plan.
2. **Preflight** (at apply, before any write): for each operation, read the
   live target as the applying user, compare `version` and fingerprint with
   `expected`, check name uniqueness for creates, and check write permission
   through the platform's own permission checks
   (`application/src/main/java/org/thingsboard/server/service/security/permission/AccessControlService.java`).
   Any failure ends the attempt with no writes: state `CONFLICTED` for
   conflicts, `FAILED` (`changesMade=false`) for permission errors.
3. **Write** in dependency order: rule chains → profiles → customers →
   calculated fields and alarm rules → devices and assets → relations and
   attributes → dashboards → dashboard assignments; deletes in reverse order. Each write sends the `version` it
   read, so a change between preflight and write fails with the platform's
   `VERSION_CONFLICT` (HTTP 409, `ThingsboardErrorResponseHandler.java`) instead
   of overwriting.
4. **On the first failure**, compensate the finished operations in reverse
   order from their `before` images. If compensation succeeds: `FAILED`,
   `changesMade=false`. If it fails: `FAILED`, `changesMade=PARTIAL`, with the
   list of manual steps in the plan and an event.
5. **Rebase** (for `CONFLICTED` plans): the server re-applies each `UPDATE`
   patch to the new live entity. If no patched path was changed by the other
   edit, a new plan is proposed (needs approval again) and the old plan becomes
   `SUPERSEDED`. Overlapping paths stay conflicted and the proposer must
   regenerate.

### Undo

- **Rollback creates an inverse plan**: `CREATE` → `DELETE` of the created
  entity; `UPDATE` → `UPDATE` back to `before`; `DELETE` → `CREATE` from
  `before` (new ID; references in the same plan are re-bound and the response
  lists the new IDs). The inverse plan's `expected` versions are the versions
  the original apply produced, so an entity changed after the apply shows as a
  conflict.
- The inverse plan is reviewed and approved like any plan. "Undo" in the UI
  is "show inverse plan → approve and apply" in one dialog.
- Conflicted inverse operations can be skipped (`skipConflicts=true`, partial
  undo, listed) or overwritten (`force=true`, `HIGH` risk, recorded with the
  overwritten version).
- An inverse plan can itself be rolled back (redo).
- **Retention** (decision A0-5): `before` images are kept for 90 days, plans
  and events for 365 days. In Community a system administrator may shorten
  these; Enterprise may lengthen them up to 7 years (2,557 days). After the
  image retention, rollback returns 410 with an explanation; the plan and its
  events remain until the plan retention ends.

### Policy

A tenant **change policy** is an ordered list of rules; the first match wins.

| Rule field | Values |
|---|---|
| `match.origin` | `MCP`, `CLI`, `ASSISTANT`, `REST`, `UI` (any if empty) |
| `match.clientName`, `match.agentKeyIds`, `match.proposerRoles` | Optional filters |
| `match.entityTypes`, `match.actions` | Optional filters |
| `match.maxRisk`, `match.maxOps` | Upper bounds |
| `decision` | `AUTO_APPLY`, `REQUIRE_APPROVAL`, `DENY` |

- **Default policy: everything needs approval** (decision overview-5). One
  active rule, `REQUIRE_APPROVAL` for everything. Nothing auto-applies until a
  tenant administrator switches a rule on.
- Every tenant's policy also contains a **disabled template rule, "Auto-apply
  LOW risk assistant plans"** (`origin=ASSISTANT, maxRisk=LOW → AUTO_APPLY`,
  `enabled=false`). It never matches while disabled; a tenant administrator
  can switch it on (Standard or Enterprise, since `AUTO_APPLY` is Standard).
- **Editions:** rules with `REQUIRE_APPROVAL` and `DENY` work in Community
  (they only restrict). Saving or enabling an `AUTO_APPLY` rule needs
  Standard or Enterprise; in Community the request returns 403
  `EDITION_REQUIRED` (see "Editions").
- System administrator caps (install-wide): `autoApplyAllowed` (default
  `true`), `autoApplyMaxRisk` (default `LOW`). A tenant rule above the cap
  cannot be saved, and an existing one is ignored if the cap is lowered.
- `HIGH` risk plans never auto-apply unless the system cap is raised to `HIGH`
  explicitly.
- A plan may carry `approvalRequired=true`, set by the server for proposal
  kinds that must always be reviewed by a person (A3 alarm-threshold
  proposals, decision A3-6). Such a plan never auto-applies, whatever the
  rules say.
- An auto-applied plan records the rule ID as approver, is applied as the
  proposing user, and is listed in the review page like any other plan, so it
  can be undone.
- `GET .../policy/evaluate?planId=` explains which rule matched.

### Agent keys

Edition: Community (agent keys are the safety control that keeps an AI from
approving its own changes, so every edition has them). See "Editions" for how
this reads against the decision table, which lists agent keys under Standard.

AI clients use ordinary platform API keys (`ApiKeyController.java`). A
tenant administrator can mark an API key as an **agent key** in our module
(stored by `ApiKeyId`; the platform `ApiKey` entity is unchanged). Requests
made with an agent key:

- may create and submit plans, but **can never approve, apply or roll back a
  plan** (403), whichever endpoint they call;
- may be limited to read-only (`proposeAllowed=false`) per key.

The platform's API-key authentication erases the key after login and the
`SecurityUser` does not record which key was used
(`application/src/main/java/org/thingsboard/server/service/security/auth/pat/ApiKeyAuthenticationToken.java`),
so our module identifies the key by looking up the request's
`X-Authorization`/`Authorization: ApiKey <value>` header with `ApiKeyService`
in its own filter for `/api/telemetra/**` and `/api/mcp`. No core change.

### Approver notifications (Standard)

Decision A0-4: when a plan becomes `PROPOSED` and needs a person's approval,
the users who may approve it are notified through the platform's notification
center in v1.

- **Recipients:** the tenant administrators of the plan's tenant and, for a
  plan limited to one customer's entities, that customer's users whose
  permissions allow approval. The proposing user is left out when the second
  approver rule applies. Agent keys are not users and are never recipients;
  the key's owner is notified like any other approver.
- **Delivery:** a `GENERAL` web notification through
  `NotificationCenter.sendGeneralWebNotification(...)` with a `UserListFilter`
  of the recipients (`application/src/main/java/org/thingsboard/server/service/notification/DefaultNotificationCenter.java`,
  `common/data/.../notification/targets/platform/UserListFilter.java`). E-mail
  and the other delivery methods (`NotificationDeliveryMethod.java`) follow
  the tenant's notification settings when a tenant administrator turns them
  on for change plans. No platform change.
- **Content:** plan title, origin, proposer (and agent key name), risk, number
  of operations and the review link. Never diff values, `desired` JSON or
  anything masked.
- **Not sent** for auto-applied, denied, withdrawn or `DRAFT` plans.
- A failure to deliver never fails or delays the submit; it is recorded as a
  `NOTIFY_FAILED` plan event.
- In Community nothing is sent and submit behaves the same.

### Editions

The decision table (`a-track-decisions.md`, "Commercial packaging") splits A0
like this. "Community" code is Apache 2.0 in this repository and works with no
licence at all; "Standard" and "Enterprise" code lives in `telemetra-ext` and
is enabled by its licence key.

| Capability | Edition |
|---|---|
| Create, submit, review, diff, approve (single approver), reject, withdraw, apply, rebase, undo; events; agent keys; `REQUIRE_APPROVAL` and `DENY` policy rules; default retention (90 / 365 days, may be shortened); review UI and card | Community |
| `AUTO_APPLY` policy rules (including switching on the "Auto-apply LOW risk assistant plans" template) | Standard |
| Approver notifications | Standard |
| `requireSecondApprover` (on by default with the compliance pack) | Enterprise |
| Retention longer than the defaults, up to 7 years | Enterprise |
| Plan export for SIEM (`GET .../export`); streaming to a SIEM arrives with the C3 audit log | Enterprise |

**How the edition is known.** The Community module `telemetra-edition`
defines an `EditionGate` interface and a default implementation that always
answers "Community". `telemetra-ext` supplies the licensed implementation; how
a licence key is issued and verified is defined by the `telemetra-ext`
licensing work, not by Track A, and must not need a network connection
(`docs/pricing-strategy.md`, rule 1). `GET /api/telemetra/edition` returns
`{edition, state: NONE|VALID|LAPSED, capabilities[]}` to any authenticated
user; licence details (licensee, key, dates) only to system administrators.
Names were chosen so that they do not collide with the CI scan list of
upstream 4.4+ licensing names (`.github/workflows/telemetra-ci.yml`).

**When a paid capability is not included** (Community, a lower edition, or a
lapsed licence): the request that would use it returns HTTP 403 with
`errorCode: EDITION_REQUIRED`, the capability and the edition that includes
it, and a sentence such as "Auto-apply rules need Telemetra Standard or
Enterprise". Nothing is stored. Devices, telemetry, alarms and rule chains are
never affected, and existing plans are never changed by an edition check.

**Licence lapse** (decision A3-5, applied to all of A0):

- Existing plans stay visible and can still be approved, applied and undone
  (all Community), so a lapse never leaves a change that cannot be reversed.
- `AUTO_APPLY` rules are kept but ignored: matching plans wait for approval,
  and the policy page marks the rules "licence required".
- Notifications and export stop with `EDITION_REQUIRED` (export) or silently
  (notifications); nothing else changes.
- A lapse never relaxes a control and never deletes evidence: an active
  `requireSecondApprover` stays enforced until a tenant administrator turns it
  off, and retention periods in force are kept for data already stored (they
  cannot be raised until the licence is renewed).
- Renewal restores everything without reconfiguration.

### Permissions

| Action | Who |
|---|---|
| Create or submit a plan | Any authenticated user whose permissions allow reading every target. Customer users cannot include rule chains (no `RULE_CHAIN` permission in `CustomerUserPermissions.java`) |
| See a plan | Its proposer; tenant administrators of the tenant; never another tenant (404) |
| Approve, reject, apply, roll back | Tenant administrator of the tenant, or a customer user for plans limited to their customer's entities; never an agent key; never a system administrator (they have no tenant entity rights) |
| Edit tenant policy | Tenant administrator |
| Edit system caps | System administrator |

Writes during apply always run **as the applying user** (the approver who
clicked apply, or the proposer for an auto-applied plan), so the platform's
audit log records each write under that user (`AuditLogController.java`,
`common/data/.../audit/ActionType.java`). The engine never uses a system
user or a stored credential.

### Limits and errors

| Situation | Result |
|---|---|
| More than 200 operations (system setting `maxOpsPerPlan`, may be raised to 1,000) | 400 |
| A CLI solution plan (origin `CLI`, `sourceRef` set) with more resources than `maxSolutionResources` (default 50; a system administrator may raise it to 500, decision A2-7) | 400 naming the limit; the CLI reads the limit from `GET /changePolicy/limits` |
| More than 100 plans per tenant per hour | 429 |
| `PROPOSED` for more than 7 days | `EXPIRED`; approve returns 409 |
| Unsupported entity type or invalid `desired` JSON | 400 naming the op |
| Unknown `ref`, duplicate `ref` or a reference cycle | 400 |
| Plan touched by two apply requests at once | One runs; the other gets 409 (state compare-and-set) |
| Repeated apply with the same `Idempotency-Key` | Same response, one execution |

## Our design

| Part | Choice |
|---|---|
| Location (Community core) | **This platform repository, Apache 2.0** (decision overview-1, A0-1): new Maven modules under a `telemetra/` aggregator — `telemetra/changeplan` (engine, REST, storage, default policy), `telemetra/diff` (`telemetra-diff`), `telemetra/edition` (`EditionGate`, Community default) — and a lazy UI module `change-plans` in `ui-ngx/src/app/modules/telemetra/`. Loaded into tb-core with the shared extension-loading hook (`a-track-overview.md`) |
| Location (paid parts) | `telemetra-ext`, module `changeplan-pro`: the `AUTO_APPLY` evaluator, approver notifications, second approver, extended retention, export. It plugs into SPIs of the Community module (`ChangePolicyDecider`, `PlanSubmittedListener`, `RetentionLimits`, `PlanExporter`); without it the Community defaults answer |
| Package and licence header | Community: `com.telemetra.changeplan`, `com.telemetra.diff`, `com.telemetra.edition`, every file with `license-header-telemetra.txt` (SPDX Apache-2.0, "Copyright Telemetra"). The root `pom.xml` licence plugin checks only `license-header.txt` today, so it needs a second header set for `telemetra/**` and `ui-ngx/src/app/modules/telemetra/**` (build change, listed in `MODIFICATIONS.md`). Paid: `com.telemetra.ext.changeplan`, with the `telemetra-ext` commercial header |
| Storage | PostgreSQL tables owned by our module: `telemetra_change_plan`, `telemetra_change_plan_op` (JSONB `desired`, `patch`, `before`, `result`), `telemetra_change_plan_event` (append-only). Created by migrations that ship with the platform and run through the shared hook (decision A0-1). Policy and agent-key flags in `AdminSettings` (keys `telemetraChangePolicy`, `telemetraAgentKeys`) under the tenant, caps and limits under `TenantId.SYS_TENANT_ID` (`dao/src/main/java/org/thingsboard/server/dao/settings/AdminSettingsServiceImpl.java`). Raising `maxSolutionResources` above 100 requires `maxOpsPerPlan` of at least twice that value; the settings form changes both together |
| Apply executor | Calls the platform's own REST API through our `rest-client` (`rest-client/src/main/java/org/thingsboard/rest/client/RestClient.java`) on the loopback URL with the **applying user's credential from the current request** (JWT or API key). Permission and tenant checks are therefore exactly those of the REST controllers. The same executor serves A1 and A3 |
| Crash recovery | A plan found in `APPLYING` at startup (lease expired) is compensated in-process as the applying user, loaded from the database (must still be enabled), recorded as a `RECOVERY` event. Never resumed forward |
| Cluster | State changes use compare-and-set on `(id, state, version)`; an apply holds a lease row with a 5-minute TTL so only one tb-core node runs it |
| Diff engine | Shared library `telemetra-diff` (canonical JSON, RFC 6902 patch, field-level text diff, secret masking). A2 uses the same library offline, so local `telemetra diff` and server diffs match |
| Snapshot format | Plain entity JSON as returned by the REST API. We do not reuse version control's `EntityExportData` because it does not cover calculated fields or alarm rules in 4.3 (no exporter in `application/src/main/java/org/thingsboard/server/service/sync/ie/exporting/impl/`) |
| REST API | Below |
| UI | "Change plans" page (menu entry next to Audit logs), review screen, and an embeddable `<tm-change-plan-card>` used by the A3 panel. Paid settings (auto-apply, second approver, retention) show an "Edition required" note instead of the control when not included |
| Core hooks | None beyond the shared extension-loading hook and the licence-header build change |

### Estimate: 4.25 weeks (was 3)

| Added in this revision | Weeks |
|---|---|
| `EditionGate`, `EDITION_REQUIRED` handling, lapse behaviour, SPIs for the paid parts and the edition-matrix tests (shared by A1–A3) | 0.4 |
| Approver notifications (A0-S14) | 0.4 |
| `CUSTOMER` and `DASHBOARD_ASSIGNMENT` operations, ordering, inverse | 0.3 |
| Template rule, `approvalRequired`, configurable retention bounds, plan size limits | 0.15 |

Moving the core into the Apache platform changes module and package names
and the licence-header configuration, but no behaviour.

### REST API (all under `/api/telemetra`)

| Method and path | Purpose | Edition |
|---|---|---|
| `POST /changePlans` | Create a plan (`DRAFT`, or `PROPOSED` with `submit=true`) | Community |
| `PUT /changePlans/{id}` | Replace operations of a `DRAFT` | Community |
| `POST /changePlans/{id}/submit` | `DRAFT` → `PROPOSED` (runs policy) | Community |
| `GET /changePlans?state=&origin=&proposer=&page=` | List | Community |
| `GET /changePlans/{id}` | Plan with masked operations | Community |
| `GET /changePlans/{id}/diff?format=json\|text` | Review diff against live state | Community |
| `POST /changePlans/{id}/approve` | Body `{planHash, comment, applyNow}` | Community |
| `POST /changePlans/{id}/reject` | Body `{reason}` | Community |
| `POST /changePlans/{id}/withdraw` | Proposer withdraws | Community |
| `POST /changePlans/{id}/apply` | Apply an `APPROVED` plan; header `Idempotency-Key` | Community |
| `POST /changePlans/{id}/rebase` | New plan from a `CONFLICTED` one | Community |
| `POST /changePlans/{id}/rollback` | Body `{skipConflicts, force}`; returns the inverse plan (`PROPOSED`) | Community |
| `GET /changePlans/{id}/events` | Append-only history | Community |
| `GET /changePlans/{id}/export` | JSON export for external audit and SIEM import (masked) | Enterprise |
| `GET/PUT /changePolicy` | Tenant policy (`AUTO_APPLY` rules need Standard; `requireSecondApprover` needs Enterprise) | Community / Standard / Enterprise |
| `GET /changePolicy/evaluate?planId=` | Which rule matches | Community |
| `GET/PUT /changePolicy/system` | System caps, retention, `maxOpsPerPlan`, `maxSolutionResources` (sysadmin; retention above defaults needs Enterprise) | Community / Enterprise |
| `GET /changePolicy/limits` | Effective limits for the caller's tenant (read by the CLI) | Community |
| `GET/PUT /agentKeys/{apiKeyId}` | Mark a key as agent key, read-only or propose-allowed | Community |
| `GET/PUT /changePolicy/notifications` | Which delivery methods notify approvers | Standard |
| `GET /edition` | Edition, licence state and capabilities | Community |

## Out of scope

- Scheduled apply ("apply at 02:00"); approve now, apply later by hand.
- Multi-tenant plans.
- Plans for users (including customer users), credentials, API keys, AI
  models, tenants.
- Operational actions (acknowledge or clear alarms, RPC, OTA): out of change
  plans and out of Track A v1 (decision A0-6).
- Streaming plans and events to a SIEM (arrives with the C3 audit log; v1
  offers the Enterprise export API).
- Merging two concurrent plans automatically beyond the rebase rule above.
- Designing the licence key itself (owned by the `telemetra-ext` licensing
  work; Track A only reads `EditionGate`).

## User stories

Priority: Must / Should / Could. Size: S (≤2 days), M (3–5 days), L (6–10 days).
Edition: Community (Apache 2.0 platform, works with no licence), Standard or
Enterprise (`telemetra-ext`, needs a licence that includes it).

### Epic A0-E1: Plans and review

| ID | Story | Edition | Priority | Size |
|---|---|---|---|---|
| A0-S1 | As a Track A channel (MCP, CLI, assistant), I want to submit a change as a plan of operations, so that nothing changes until someone approves it. | Community | Must | M |
| A0-S2 | As a reviewer, I want a field-level diff of a plan against the live system with a risk class per operation, so that I know exactly what will change. | Community | Must | M |
| A0-S3 | As a tenant administrator, I want to approve or reject a plan, with an optional second-approver rule, so that changes follow our change process. | Community (second approver: Enterprise) | Must | M |

### Epic A0-E2: Apply and undo

| ID | Story | Edition | Priority | Size |
|---|---|---|---|---|
| A0-S4 | As a tenant administrator, I want an approved plan to apply in the right order and either fully succeed or leave nothing changed, so that I never get half a solution. | Community | Must | L |
| A0-S5 | As a tenant administrator, I want a plan to stop if its targets changed since it was made, so that it never overwrites someone else's edit. | Community | Must | M |
| A0-S6 | As an operator, I want to undo an applied plan, so that I can recover from a bad change in one step. | Community | Must | M |

### Epic A0-E3: Policy, provenance and security

| ID | Story | Edition | Priority | Size |
|---|---|---|---|---|
| A0-S7 | As a tenant administrator, I want rules that decide which plans may apply automatically, need approval, or are refused, so that low-risk AI changes don't wait while risky ones always do. | Community (`AUTO_APPLY`: Standard) | Must | M |
| A0-S8 | As a security officer, I want every plan to record who or what proposed, approved and applied it, so that I can audit AI-driven changes. | Community (export: Enterprise) | Must | S |
| A0-S9 | As a security officer, I want plans to respect roles and tenant boundaries and keep secrets out of diffs, so that the review process cannot leak data. | Community | Must | M |
| A0-S10 | As a security officer, I want AI agent keys that can propose but never approve, so that an AI cannot approve its own changes. | Community | Must | S |

### Epic A0-E4: UI and operations

| ID | Story | Edition | Priority | Size |
|---|---|---|---|---|
| A0-S11 | As a tenant administrator, I want a Change plans page and a review card, so that I review plans from any channel in one place. | Community | Must | L |
| A0-S12 | As a platform operator, I want limits, expiry and retention for plans, so that plans don't pile up or keep old configuration forever. | Community (longer retention: Enterprise) | Should | S |
| A0-S13 | As a platform operator, I want plans to survive node restarts and run correctly in a cluster and on an air-gapped install, so that apply is safe in production. | Community | Must | M |
| A0-S14 | As an approver, I want to be notified through the notification center when a plan waits for my approval, so that AI and CLI proposals don't sit unseen. | Standard | Must | S |
| A0-S15 | As the product owner, I want paid change-plan features to be unavailable with a clear message when the edition or licence doesn't include them, without any effect on devices or existing plans, and the Community core to work with no licence at all, so that open core is honest and safe. | Community (gate) | Must | M |

## Conditions of satisfaction

### A0-S1 Create and submit

| ID | Given | When | Then |
|---|---|---|---|
| A0-S1-C1 | Tenant admin T1A | They `POST /changePlans` with 3 ops (create profile `pump`, create alarm rule bound to `pump`, create dashboard) | 201, state `DRAFT`, ops numbered, refs valid; no platform entity was written |
| A0-S1-C2 | The draft | It is submitted | State `PROPOSED`, `planHash` equals the SHA-256 of the canonical JSON; a later `PUT` returns 409 "plan is immutable" |
| A0-S1-C3 | An op with an unsupported type (`USER`) or `desired` JSON with an unknown field | The plan is posted | 400 naming the op index; no plan stored |
| A0-S1-C4 | A plan with an unknown `ref`, a duplicate `ref` or a reference cycle | It is posted | 400 with the reason |
| A0-S1-C5 | A request through `/api/mcp` whose body claims `origin: ASSISTANT` | The plan is stored | `origin` is `MCP` and `agentKeyId` is the calling key; the claimed value is ignored |

### A0-S2 Review diff

| ID | Given | When | Then |
|---|---|---|---|
| A0-S2-C1 | A plan updating the alarm threshold 80 → 90 | `GET /diff` | One field path with old and new values; server-managed fields absent |
| A0-S2-C2 | A plan with a dashboard create and a rule-chain update | Its risk is computed | Ops are `LOW` and `HIGH`; plan risk `HIGH` |
| A0-S2-C3 | A plan whose target was edited after the plan was made | `GET /diff` | The op shows `conflict: changed since plan` with plan-time and live versions |
| A0-S2-C4 | The same plan and live state | `GET /diff?format=text` is called twice | Outputs are byte-identical |
| A0-S2-C5 | A device-profile update that includes `provisionDeviceSecret` and a rule-node `password` | Diff, plan, events and export are read | Those values appear only as `••••` |

### A0-S3 Approve and reject

| ID | Given | When | Then |
|---|---|---|---|
| A0-S3-C1 | A `PROPOSED` plan | T1A approves with the correct `planHash` and `applyNow=false` | State `APPROVED`; approval records user, time, comment and hash |
| A0-S3-C2 | A `PROPOSED` plan | Approve is sent with a different `planHash` | 409; state unchanged |
| A0-S3-C3 | Enterprise; `requireSecondApprover=true` | The proposer approves their own plan / another admin approves | 403 / success |
| A0-S3-C4 | A plan with a profile op | A customer user approves it | 403 |
| A0-S3-C5 | A `PROPOSED` plan | It is rejected, then apply is called | `REJECTED` with reason; apply returns 409 |
| A0-S3-C6 | Enterprise with the compliance pack active; a newly created tenant | Its policy is read, then a tenant administrator switches the second approver off | `requireSecondApprover=true` by default; switching it off succeeds and is recorded as a policy event. Without the compliance pack the default is `false` |

### A0-S4 Apply

| ID | Given | When | Then |
|---|---|---|---|
| A0-S4-C1 | An approved 3-op plan on a fresh tenant | It is applied | All entities exist and are linked (alarm rule targets the new profile; dashboard alias uses it); op results hold IDs and versions; state `APPLIED` |
| A0-S4-C2 | Ops of every supported type in shuffled order | Apply runs | Writes follow the dependency order; deletes run in reverse order |
| A0-S4-C3 | The approver lost write permission on one target after approval | Apply runs | Preflight fails; no write request reached the platform; `FAILED`, `changesMade=false` |
| A0-S4-C4 | The dashboard write fails (HTTP 500 injected) | Apply runs | Earlier ops are compensated in reverse; live state equals the pre-apply state; `FAILED`, `changesMade=false` |
| A0-S4-C5 | Compensation of one op also fails | Apply runs | `FAILED`, `changesMade=PARTIAL`; the plan lists manual steps; an event is recorded |
| A0-S4-C6 | Two apply calls with the same `Idempotency-Key`, and a third on an `APPLIED` plan | They are sent | The first two return the same result with one execution; the third returns 409 |
| A0-S4-C7 | A successful apply by T1A | The platform audit log is read | Each write has an audit entry by T1A; none by a system user |
| A0-S4-C8 | An approved plan creating customer `North District`, a dashboard and the assignment of the dashboard to the customer (refs only) | Apply runs | The customer and dashboard exist, the dashboard's `assignedCustomers` contains the customer; the assignment op result names both IDs; risk of the assignment op is `MEDIUM`; a plan that also contains a `USER` op is refused at creation (400) |

### A0-S5 Conflict detection

| ID | Given | When | Then |
|---|---|---|---|
| A0-S5-C1 | A plan made at profile version N; the profile is edited in the UI to N+1 | Apply runs | `CONFLICTED`; zero write requests; the conflict names op, N and N+1 |
| A0-S5-C2 | A change lands between preflight and write | Apply runs | The platform's 409 is caught; finished ops are compensated; `CONFLICTED` |
| A0-S5-C3 | A create op whose name now belongs to another dashboard, and an update op whose target was deleted | Apply runs | `CONFLICTED` with `name taken` and `deleted` |
| A0-S5-C4 | A conflicted plan where the other edit touched a different field | `rebase` is called | A new `PROPOSED` plan with the patch on the new version; the old plan `SUPERSEDED` |
| A0-S5-C5 | A conflicted plan where the other edit touched the same field | `rebase` is called | 409 "overlapping change"; no new plan |

### A0-S6 Undo

| ID | Given | When | Then |
|---|---|---|---|
| A0-S6-C1 | An applied plan that created 3 entities | Rollback is requested and the inverse plan is approved and applied | The inverse plan holds 3 deletes in reverse order; the entities are gone; the original is `ROLLED_BACK` |
| A0-S6-C2 | An applied plan that raised a threshold 80 → 90 | It is undone | The threshold is 80 |
| A0-S6-C3 | One entity edited after the apply | Rollback runs without flags / with `skipConflicts` / with `force` | 409 listing the conflict / partial undo listing the skipped op / overwrite recorded with the overwritten version, risk `HIGH` |
| A0-S6-C4 | An applied plan that deleted a dashboard | It is undone | The dashboard exists again with a new ID, reported in the response |
| A0-S6-C5 | An undone plan | Its inverse plan is rolled back | The state after the original apply is restored (redo) |
| A0-S6-C6 | A plan whose `before` images passed retention | Rollback is requested | 410 with an explanation; the plan and events remain readable |
| A0-S6-C7 | The applied plan of A0-S4-C8 | It is undone | The inverse plan unassigns the dashboard first, then deletes the dashboard and the customer; nothing else in the tenant changes |

### A0-S7 Policy

| ID | Given | When | Then |
|---|---|---|---|
| A0-S7-C1 | The default policy | An MCP client submits a dashboard-create plan | It stays `PROPOSED` |
| A0-S7-C2 | Rule `origin=MCP, entityTypes=[DASHBOARD], actions=[CREATE], maxRisk=LOW → AUTO_APPLY` | MCP submits a dashboard create, then a profile update | The first is applied as the proposer with approver `policy:<ruleId>`; the second stays `PROPOSED` |
| A0-S7-C3 | System cap `autoApplyAllowed=false` | The tenant saves an `AUTO_APPLY` rule / an existing rule matches | 400 / the plan stays `PROPOSED` |
| A0-S7-C4 | Cap `autoApplyMaxRisk=MEDIUM` and a tenant rule allowing everything | A plan with a delete is submitted | It stays `PROPOSED` (`HIGH` never auto-applies under this cap) |
| A0-S7-C5 | Rule `origin=MCP, entityTypes=[RULE_CHAIN] → DENY` | MCP submits a rule-chain plan | 403 naming the rule; nothing stored except a `DENIED` event |
| A0-S7-C6 | Any plan | `GET /changePolicy/evaluate` | It returns the matching rule and decision, and the same result as at submit time |
| A0-S7-C7 | A newly created tenant on Standard | Its policy is read; an assistant plan with only `LOW` ops is submitted; the administrator then enables the template rule and submits another | The policy holds the active `REQUIRE_APPROVAL` rule and the disabled "Auto-apply LOW risk assistant plans" rule; the first plan stays `PROPOSED`; the second is applied by policy |
| A0-S7-C8 | A plan with `approvalRequired=true` (assistant alarm-threshold change) and an enabled rule `origin=ASSISTANT, maxRisk=MEDIUM → AUTO_APPLY` under a `MEDIUM` cap | It is submitted | It stays `PROPOSED`; `evaluate` names the rule but says "approval required by proposal kind" |

### A0-S8 Provenance and audit

| ID | Given | When | Then |
|---|---|---|---|
| A0-S8-C1 | Plans created through MCP, CLI, assistant and REST | They are read | Each has the right `origin`, proposer, client name/version, and for AI plans `aiModelId` and `conversationId` |
| A0-S8-C2 | A full lifecycle (create → submit → approve → apply → rollback) | `GET /events` | Events in order with actor and time; there is no API to change or delete events |
| A0-S8-C3 | Enterprise; an applied plan | `GET /export` | JSON with plan, ops (masked), approvals, events and the platform audit-log entry IDs for each write; it validates against the published schema |

### A0-S9 Permissions and tenant isolation

| ID | Given | When | Then |
|---|---|---|---|
| A0-S9-C1 | A plan of tenant T2 | T1A reads, approves or rolls it back | 404 for each |
| A0-S9-C2 | Customer user C1U | They list plans | Only their own plans; tenant plans and C2's plans are absent |
| A0-S9-C3 | C1U | They post a plan with a rule-chain op, or an op on a C2 device | 403; nothing stored |
| A0-S9-C4 | A system administrator | They list or approve tenant plans / edit system caps | 403 / success |

### A0-S10 Agent keys

| ID | Given | When | Then |
|---|---|---|---|
| A0-S10-C1 | An agent key of T1A | It calls `approve`, `apply` or `rollback` on any plan, directly over REST | 403 "agent keys cannot approve or apply" |
| A0-S10-C2 | An agent key with `proposeAllowed=false` | It posts a plan | 403 |
| A0-S10-C3 | The same user T1A logged in through the UI | They approve the plan their agent key proposed | Success (unless `requireSecondApprover`); the approval names T1A and the plan names the agent key |

### A0-S11 Review UI

| ID | Given | When | Then |
|---|---|---|---|
| A0-S11-C1 | Plans in several states and origins | T1A opens Change plans | The list filters by state and origin; the menu shows the count of `PROPOSED` plans |
| A0-S11-C2 | A `HIGH` risk plan | T1A opens the review screen | Per-op diff, risk, conflicts and provenance are shown; "Approve and apply" requires typing the plan title |
| A0-S11-C3 | The review card inside the assistant panel | T1A clicks Approve | The card sends the `planHash` it displayed; the result is shown in the card |
| A0-S11-C4 | A user without approval rights, or the proposer under the second-approver rule | They open the review screen | The approve button is absent and the reason is shown |
| A0-S11-C5 | An applied plan | T1A clicks Undo | The inverse plan's diff is shown before anything is applied |

### A0-S12 Limits and retention

| ID | Given | When | Then |
|---|---|---|---|
| A0-S12-C1 | A plan with 201 ops, and a tenant over 100 plans in an hour | They are posted | 400 / 429 |
| A0-S12-C2 | A `PROPOSED` plan older than 7 days | The cleanup runs, then approve is called | `EXPIRED`; 409 |
| A0-S12-C3 | `before` images older than the retention period | The cleanup runs | The images are deleted; plan and events remain |
| A0-S12-C4 | Enterprise / Community | A system administrator sets plan retention to 2,557 days, then 2,558 days / sets it to 400 days or image retention to 30 days | 200, then 400 "maximum 7 years" / 403 `EDITION_REQUIRED` for 400 days; 200 for shortening to 30 days |
| A0-S12-C5 | A system administrator / a tenant administrator | They set `maxSolutionResources` to 500, then 501 / try to change it | 200 (with `maxOpsPerPlan` raised to at least 1,000 in the same request), then 400 / 403; `GET /changePolicy/limits` returns the effective value to the tenant |

### A0-S13 Restart, cluster and air-gapped

| ID | Given | When | Then |
|---|---|---|---|
| A0-S13-C1 | tb-core stops after op 2 of 4 | It restarts | The plan is compensated to the pre-apply state, `FAILED` with a `RECOVERY` event |
| A0-S13-C2 | Two tb-core nodes | Apply for the same plan reaches both at once | Exactly one executes; the other returns 409 |
| A0-S13-C3 | An install with no route to the internet | The full lifecycle runs | It succeeds; the network capture shows no connection outside the platform's own services |
| A0-S13-C4 | Any diff, apply or rollback | It runs with the mock LLM attached | The mock LLM journal records zero requests (the engine never calls a model) |

### A0-S14 Approver notifications (Standard)

| ID | Given | When | Then |
|---|---|---|---|
| A0-S14-C1 | Standard; tenant T1 with administrators T1A and T1B; T1A's agent key | The key submits a plan that needs approval | T1A and T1B each get one web notification with title, origin, agent key name, risk, op count and the review link |
| A0-S14-C2 | The same, plus tenant T2 and customer users of C1 and C2 | A tenant-wide plan and a plan limited to C1's devices are submitted | No T2 user and no C2 user is notified; C1's approving users are notified only for the C1 plan |
| A0-S14-C3 | `requireSecondApprover=true` (Enterprise) | T1A submits a plan through the UI | T1B is notified; T1A is not |
| A0-S14-C4 | A plan with masked fields and an alarm threshold change | Its notification is read | It contains no diff values, `desired` JSON or masked values |
| A0-S14-C5 | An auto-applied, a denied and a `DRAFT` plan | They are created | No approval notification is sent |
| A0-S14-C6 | The notification center fails (delivery error injected) | A plan is submitted | Submit returns 201 in normal time; a `NOTIFY_FAILED` event is recorded |

### A0-S15 Editions and licence lapse

| ID | Given | When | Then |
|---|---|---|---|
| A0-S15-C1 | The Apache platform build only (no `telemetra-ext`, no licence) | The full lifecycle runs: create, submit, diff, approve, apply, undo, redo, with an agent key proposing | Every step succeeds; `GET /edition` returns `COMMUNITY`, state `NONE` |
| A0-S15-C2 | Community | A tenant administrator saves an `AUTO_APPLY` rule, enables the template rule, sets `requireSecondApprover`, or calls `GET /export`; a system administrator raises retention | Each returns 403 `EDITION_REQUIRED` naming the capability and edition; nothing is stored |
| A0-S15-C3 | Standard | An `AUTO_APPLY` rule is saved and `GET /export` is called | The rule works / export returns 403 `EDITION_REQUIRED` naming Enterprise |
| A0-S15-C4 | Standard with an enabled `AUTO_APPLY` rule, one `PROPOSED` and one `APPLIED` plan, and a device sending telemetry every second | The licence lapses | Telemetry keeps arriving and alarms keep being raised with no gap; both plans stay visible; the proposed plan can be approved and applied; the applied plan can be undone; a new matching plan stays `PROPOSED`; the rule is kept and marked "licence required" |
| A0-S15-C5 | Enterprise with `requireSecondApprover=true` and plan retention of 5 years | The licence lapses and the cleanup runs | The second approver is still enforced; no plan or event younger than 5 years is deleted; raising retention returns 403 `EDITION_REQUIRED` |
| A0-S15-C6 | A customer user and a tenant administrator | They call `GET /edition` | Both get edition, state and capabilities; neither gets licensee, key or dates (only a system administrator does) |
| A0-S15-C7 | An Enterprise install on a network with no route out | The platform starts and the edition is checked repeatedly over 24 hours (accelerated clock) | The edition stays `ENTERPRISE`; the capture shows no outbound connection |

## Automation testing

### Test levels and tools

| Level | What it covers | Tool (already used where?) |
|---|---|---|
| Unit | Canonical hashing, diff, risk classes, ordering, ref binding, rebase, inverse-plan builder, policy evaluation, masking | JUnit 5, Mockito, AssertJ (`rule-engine` tests) |
| Platform integration | Controllers, permissions, isolation, lifecycle, apply against the in-JVM platform | JUnit 4 `AbstractControllerTest` + `@DaoSqlTest` (`application/src/test/java/org/thingsboard/server/controller/`), reused from the platform test jar |
| Contract | Plan, diff, event and export JSON schemas | `json-schema-validator` |
| Integration (real) | Fault injection, cluster, restart, against the seeded instance | Testcontainers `1.21.4`, WireMock proxy (request recorder) |
| UI unit | List, review screen, review card | Jest + `jest-preset-angular` (introduced by A3) |
| End-to-end | Browser review and undo | `msa/black-box-tests` (Selenium, TestNG) |

### Test catalogue

| Test ID | Covers | Level | Asserts | Data / fixtures | Tool | Stage |
|---|---|---|---|---|---|---|
| A0-S1-C1-T1 | A0-S1-C1 | Platform integration | 201, `DRAFT`; entity counts unchanged | 3-op fixture | `AbstractControllerTest` | PR |
| A0-S1-C2-T1 | A0-S1-C2 | Unit | Hash equals RFC 8785 canonical SHA-256 of fixture | Golden canonical JSON | JUnit 5 | PR |
| A0-S1-C2-T2 | A0-S1-C2 | Platform integration | `PUT` after submit → 409 | Submitted plan | `AbstractControllerTest` | PR |
| A0-S1-C3-T1 | A0-S1-C3 | Platform integration | 400 with op index for both cases | Invalid fixtures | `AbstractControllerTest` | PR |
| A0-S1-C4-T1 | A0-S1-C4 | Unit | Ref resolver rejects unknown, duplicate, cycle | Generated graphs | JUnit 5 | PR |
| A0-S1-C5-T1 | A0-S1-C5 | Platform integration | Stored `origin=MCP`, `agentKeyId` set | MCP call with spoofed body | `AbstractControllerTest`, MCP SDK client | PR |
| A0-S2-C1-T1 | A0-S2-C1 | Unit | One path, old/new values; server fields ignored | Live/desired JSON | JUnit 5, golden file | PR |
| A0-S2-C2-T1 | A0-S2-C2 | Unit | Risk per op and plan | Table-driven cases incl. rule chain with REST node | JUnit 5 `@ParameterizedTest` | PR |
| A0-S2-C3-T1 | A0-S2-C3 | Platform integration | Conflict status with both versions | Edit after plan | `AbstractControllerTest` | PR |
| A0-S2-C4-T1 | A0-S2-C4 | Unit | Byte equality over 100 runs with shuffled map order | Fixed fixture | JUnit 5 `@RepeatedTest` | PR |
| A0-S2-C5-T1 | A0-S2-C5 | Platform integration | Sentinel secrets absent from diff, plan, events, export | Sentinel values | `AbstractControllerTest`, regex scan | PR |
| A0-S3-C1-T1 | A0-S3-C1 | Platform integration | `APPROVED`, approval record fields | — | `AbstractControllerTest` | PR |
| A0-S3-C2-T1 | A0-S3-C2 | Platform integration | 409; state unchanged | Wrong hash | `AbstractControllerTest` | PR |
| A0-S3-C3-T1 | A0-S3-C3 | Platform integration | 403 for proposer, 200 for second admin | Two tenant admins | `AbstractControllerTest` | PR |
| A0-S3-C4-T1 | A0-S3-C4 | Platform integration | 403 | Customer user | `AbstractControllerTest` | PR |
| A0-S3-C5-T1 | A0-S3-C5 | Platform integration | `REJECTED`; apply 409 | — | `AbstractControllerTest` | PR |
| A0-S3-C6-T1 | A0-S3-C6 | Platform integration | Default `true` with compliance pack, `false` without; switch-off event | Edition stub: Enterprise with and without compliance pack | `AbstractControllerTest`, `EditionGate` test double | PR |
| A0-S4-C1-T1 | A0-S4-C1 | Integration (real) | Entities and links; results; `APPLIED` | Fresh tenant, seeded instance | Testcontainers | Nightly |
| A0-S4-C1-T2 | A0-S4-C1 | Platform integration | Same, in-JVM | 3-op fixture | `AbstractControllerTest` | PR |
| A0-S4-C2-T1 | A0-S4-C2 | Unit | Write order over 200 random shuffles | Generated plans, fixed seed | JUnit 5, Mockito `InOrder` | PR |
| A0-S4-C3-T1 | A0-S4-C3 | Platform integration | Zero writes; `FAILED`, `changesMade=false` | Permission removed after approval | `AbstractControllerTest`, request recording filter | PR |
| A0-S4-C4-T1 | A0-S4-C4 | Integration (real) | Live state equals pre-apply snapshot | WireMock proxy returns 500 for dashboard save | Testcontainers, WireMock | Nightly |
| A0-S4-C4-T2 | A0-S4-C4 | Unit | Compensation order and content | Mocked executor | JUnit 5, Mockito | PR |
| A0-S4-C5-T1 | A0-S4-C5 | Unit | `PARTIAL`, manual steps, event | Executor failing compensation | JUnit 5, Mockito | PR |
| A0-S4-C6-T1 | A0-S4-C6 | Platform integration | One execution; 409 on third | Same `Idempotency-Key` twice | `AbstractControllerTest` | PR |
| A0-S4-C7-T1 | A0-S4-C7 | Integration (real) | Audit entries by T1A only | `/api/audit/logs` | Testcontainers | Nightly |
| A0-S4-C8-T1 | A0-S4-C8 | Platform integration | Customer, dashboard and assignment exist; op risk `MEDIUM`; `USER` op refused | Gas-network fixture (`North District`) | `AbstractControllerTest` | PR |
| A0-S5-C1-T1 | A0-S5-C1 | Platform integration | `CONFLICTED`; zero writes | Edit via REST between plan and apply | `AbstractControllerTest`, request recording filter | PR |
| A0-S5-C2-T1 | A0-S5-C2 | Integration (real) | 409 caught; compensated; `CONFLICTED` | WireMock proxy edits the target between preflight and write | Testcontainers, WireMock | Nightly |
| A0-S5-C3-T1 | A0-S5-C3 | Platform integration | Both conflict kinds reported | Same-name dashboard; deleted target | `AbstractControllerTest` | PR |
| A0-S5-C4-T1 | A0-S5-C4 | Unit | Patch rebased onto new version; old `SUPERSEDED` | Non-overlapping edits | JUnit 5 | PR |
| A0-S5-C5-T1 | A0-S5-C5 | Unit | 409 for overlapping path | Overlapping edits | JUnit 5 | PR |
| A0-S6-C1-T1 | A0-S6-C1 | Integration (real) | Inverse ops, entities gone, `ROLLED_BACK` | Applied 3-op plan | Testcontainers | Nightly |
| A0-S6-C2-T1 | A0-S6-C2 | Platform integration | Threshold 80 | Two plans | `AbstractControllerTest` | PR |
| A0-S6-C3-T1 | A0-S6-C3 | Platform integration | 409 / partial list / forced overwrite recorded | Edit after apply | `AbstractControllerTest` | PR |
| A0-S6-C4-T1 | A0-S6-C4 | Platform integration | Dashboard recreated; new ID reported | Delete plan | `AbstractControllerTest` | PR |
| A0-S6-C5-T1 | A0-S6-C5 | Unit | Inverse of inverse equals original effect | Generated plans | JUnit 5 | PR |
| A0-S6-C6-T1 | A0-S6-C6 | Platform integration | 410; plan readable | Fixed clock past retention | `AbstractControllerTest` | PR |
| A0-S6-C7-T1 | A0-S6-C7 | Platform integration | Unassign before deletes; tenant otherwise unchanged (entity counts and versions) | Applied plan from A0-S4-C8-T1 | `AbstractControllerTest` | PR |
| A0-S7-C1-T1 | A0-S7-C1 | Platform integration | `PROPOSED` | Default policy | `AbstractControllerTest` | PR |
| A0-S7-C2-T1 | A0-S7-C2 | Platform integration | First applied with `policy:<id>`; second `PROPOSED` | Policy fixture | `AbstractControllerTest`, MCP SDK client | PR |
| A0-S7-C3-T1 | A0-S7-C3 | Platform integration | 400 / `PROPOSED` | Cap off | `AbstractControllerTest` | PR |
| A0-S7-C4-T1 | A0-S7-C4 | Unit | `HIGH` never auto under `MEDIUM` cap | Table-driven | JUnit 5 | PR |
| A0-S7-C5-T1 | A0-S7-C5 | Platform integration | 403 with rule; `DENIED` event | Deny rule | `AbstractControllerTest` | PR |
| A0-S7-C6-T1 | A0-S7-C6 | Unit | Evaluate equals submit-time decision for 500 generated plans | Generated plans and policies | JUnit 5 | PR |
| A0-S7-C7-T1 | A0-S7-C7 | Platform integration | Template rule present and disabled; `PROPOSED`, then applied by policy after enabling | New tenant, edition stub Standard | `AbstractControllerTest` | PR |
| A0-S7-C8-T1 | A0-S7-C8 | Unit | `approvalRequired` overrides every `AUTO_APPLY` rule (table-driven over rules and caps) | Generated policies | JUnit 5 `@ParameterizedTest` | PR |
| A0-S8-C1-T1 | A0-S8-C1 | Platform integration | Provenance fields per origin | One plan per channel | `AbstractControllerTest` | PR |
| A0-S8-C2-T1 | A0-S8-C2 | Platform integration | Event order; no mutating event endpoint (route scan) | Full lifecycle | `AbstractControllerTest` | PR |
| A0-S8-C3-T1 | A0-S8-C3 | Contract | Export validates; audit IDs present | Applied plan | json-schema-validator | PR |
| A0-S9-C1-T1 | A0-S9-C1 | Platform integration | 404 ×3 | T2 plan | `AbstractControllerTest` | PR |
| A0-S9-C2-T1 | A0-S9-C2 | Platform integration | Only own plans | C1U, C2U, T1A plans | `AbstractControllerTest` | PR |
| A0-S9-C3-T1 | A0-S9-C3 | Platform integration | 403; nothing stored | — | `AbstractControllerTest` | PR |
| A0-S9-C4-T1 | A0-S9-C4 | Platform integration | 403 / 200 | Sysadmin login | `AbstractControllerTest` | PR |
| A0-S10-C1-T1 | A0-S10-C1 | Platform integration | 403 on all three endpoints | Agent key header | `AbstractControllerTest` | PR |
| A0-S10-C2-T1 | A0-S10-C2 | Platform integration | 403 | Read-only agent key | `AbstractControllerTest` | PR |
| A0-S10-C3-T1 | A0-S10-C3 | Platform integration | Approval by T1A; plan names the key | Same user, JWT login | `AbstractControllerTest` | PR |
| A0-S11-C1-T1 | A0-S11-C1 | UI unit | Filters and badge | Mocked service | Jest | PR |
| A0-S11-C2-T1 | A0-S11-C2 | End-to-end | Diff, risk, provenance visible; typed confirmation required | Seeded `HIGH` plan | Selenium | Nightly |
| A0-S11-C3-T1 | A0-S11-C3 | UI unit | Card sends displayed `planHash` | Mocked service | Jest | PR |
| A0-S11-C4-T1 | A0-S11-C4 | UI unit | Button hidden with reason | Permission stubs | Jest | PR |
| A0-S11-C5-T1 | A0-S11-C5 | End-to-end | Inverse diff shown before apply; then undone | Applied plan | Selenium | Nightly |
| A0-S12-C1-T1 | A0-S12-C1 | Platform integration | 400 / 429 | Limits lowered for speed | `AbstractControllerTest` | PR |
| A0-S12-C2-T1 | A0-S12-C2 | Unit | Expiry with fixed clock; approve 409 | DAO test | JUnit 5, `@DaoSqlTest` style | PR |
| A0-S12-C3-T1 | A0-S12-C3 | Unit | Images purged; plan kept | DAO test, fixed clock | JUnit 5 | PR |
| A0-S12-C4-T1 | A0-S12-C4 | Platform integration | 200/400 at the 7-year bound; 403 / 200 in Community | Edition stubs Enterprise and Community | `AbstractControllerTest` | PR |
| A0-S12-C5-T1 | A0-S12-C5 | Platform integration | 200 with ops raised / 400 / 403; limits endpoint value | Sysadmin and tenant admin logins | `AbstractControllerTest` | PR |
| A0-S13-C1-T1 | A0-S13-C1 | Integration (real) | Pre-apply state restored; `RECOVERY` event | Container killed mid-apply (WireMock delay on op 3) | Testcontainers | Nightly |
| A0-S13-C2-T1 | A0-S13-C2 | Integration (real) | One execution; one 409 | Two tb-core containers, one database | Testcontainers Compose | Nightly |
| A0-S13-C3-T1 | A0-S13-C3 | End-to-end | Lifecycle passes; capture shows only platform services | Compose network `internal: true` | Testcontainers, `tcpdump` sidecar | Nightly |
| A0-S13-C4-T1 | A0-S13-C4 | Platform integration | Mock LLM journal empty | Mock LLM registered as tenant model | `AbstractControllerTest`, WireMock | PR |
| A0-S14-C1-T1 | A0-S14-C1 | Platform integration | One web notification per administrator with the listed fields | Edition stub Standard; notification inbox read through `/api/notifications` | `AbstractControllerTest` | PR |
| A0-S14-C2-T1 | A0-S14-C2 | Platform integration | Recipient sets per plan; no T2 or C2 recipient | Two tenants, two customers | `AbstractControllerTest` | PR |
| A0-S14-C3-T1 | A0-S14-C3 | Platform integration | Proposer excluded under second approver | Edition stub Enterprise | `AbstractControllerTest` | PR |
| A0-S14-C4-T1 | A0-S14-C4 | Unit | Notification text has no values or sentinel secrets | Plan with sentinels | JUnit 5, regex scan | PR |
| A0-S14-C5-T1 | A0-S14-C5 | Unit | No notification for auto-applied, denied, draft | Mocked `NotificationCenter` | JUnit 5, Mockito | PR |
| A0-S14-C6-T1 | A0-S14-C6 | Unit | Submit unaffected by delivery failure; event recorded | `NotificationCenter` throwing | JUnit 5, Mockito | PR |
| A0-S15-C1-T1 | A0-S15-C1 | Platform integration | Full lifecycle passes with the Community `EditionGate` | No `telemetra-ext` on the classpath | `AbstractControllerTest` | PR |
| A0-S15-C1-T2 | A0-S15-C1 | Integration (real) | Same on the released Apache image with no licence, through REST and the review UI | Community image, seeded instance | Testcontainers, Selenium | Nightly |
| A0-S15-C2-T1 | A0-S15-C2 | Platform integration | 403 `EDITION_REQUIRED` with capability and edition for each call; nothing stored | Community gate | `AbstractControllerTest` | PR |
| A0-S15-C3-T1 | A0-S15-C3 | Platform integration | Rule works; export 403 naming Enterprise | Edition stub Standard | `AbstractControllerTest` | PR |
| A0-S15-C4-T1 | A0-S15-C4 | Integration (real) | No telemetry gap or missed alarm; plans approvable and undoable; rule ignored and marked | Licence switched to lapsed at runtime (test licence with short validity); simulated device | Testcontainers, Awaitility | Nightly |
| A0-S15-C5-T1 | A0-S15-C5 | Platform integration | Second approver enforced; nothing purged early; raise refused | Edition stub switched to lapsed; fixed clock | `AbstractControllerTest` | PR |
| A0-S15-C6-T1 | A0-S15-C6 | Contract | Response schema per role; licence details only for sysadmin | — | json-schema-validator, `AbstractControllerTest` | PR |
| A0-S15-C7-T1 | A0-S15-C7 | End-to-end | Edition stays Enterprise; no outbound connection | Compose network `internal: true`, test licence, accelerated clock | Testcontainers Compose, `tcpdump` sidecar | Nightly |

Count: 85 tests for 81 conditions (was 64 tests for 61 conditions); every condition has at least one test.

### Traceability matrix

| Story | Conditions | Tests | CI stages |
|---|---|---|---|
| A0-S1 | C1–C5 | A0-S1-C1-T1, C2-T1, C2-T2, C3-T1, C4-T1, C5-T1 | PR |
| A0-S2 | C1–C5 | A0-S2-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1 | PR |
| A0-S3 | C1–C6 | A0-S3-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1, C6-T1 | PR |
| A0-S4 | C1–C8 | A0-S4-C1-T1, C1-T2, C2-T1, C3-T1, C4-T1, C4-T2, C5-T1, C6-T1, C7-T1, C8-T1 | PR, Nightly |
| A0-S5 | C1–C5 | A0-S5-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1 | PR, Nightly |
| A0-S6 | C1–C7 | A0-S6-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1, C6-T1, C7-T1 | PR, Nightly |
| A0-S7 | C1–C8 | A0-S7-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1, C6-T1, C7-T1, C8-T1 | PR |
| A0-S8 | C1–C3 | A0-S8-C1-T1, C2-T1, C3-T1 | PR |
| A0-S9 | C1–C4 | A0-S9-C1-T1, C2-T1, C3-T1, C4-T1 | PR |
| A0-S10 | C1–C3 | A0-S10-C1-T1, C2-T1, C3-T1 | PR |
| A0-S11 | C1–C5 | A0-S11-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1 | PR, Nightly |
| A0-S12 | C1–C5 | A0-S12-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1 | PR |
| A0-S13 | C1–C4 | A0-S13-C1-T1, C2-T1, C3-T1, C4-T1 | PR, Nightly |
| A0-S14 | C1–C6 | A0-S14-C1-T1, C2-T1, C3-T1, C4-T1, C5-T1, C6-T1 | PR |
| A0-S15 | C1–C7 | A0-S15-C1-T1, C1-T2, C2-T1, C3-T1, C4-T1, C5-T1, C6-T1, C7-T1 | PR, Nightly |

### CI stages

| Stage | Trigger | Test groups | Budget |
|---|---|---|---|
| PR fast | Every PR to this repository touching `telemetra/changeplan`, `telemetra/diff`, `telemetra/edition` or the `change-plans` UI module (Community tests, run with the Community `EditionGate`); every PR to `telemetra-ext` touching `changeplan-pro` (paid tests, run with edition stubs) | Unit, contract, platform integration, Jest | 12 min |
| Nightly | Schedule, manual | Real-instance apply, fault injection, restart recovery, two-node cluster, air-gapped lifecycle, Selenium review and undo; **edition matrix**: the Apache image with no licence, then `telemetra-ext` with Standard, Enterprise and lapsed test licences | 75 min |
| Release | Tag | All of the above green within 7 days; export schema published | — |

## Non-functional requirements

| Area | Requirement |
|---|---|
| Performance | Create/submit of a 50-op plan ≤ 1 s; diff of 50 ops ≤ 3 s against a local platform; apply of 50 ops ≤ 60 s excluding rate-limit waits; list page ≤ 300 ms p95 for 10,000 plans per tenant. |
| Reliability | Every apply ends in `APPLIED`, `FAILED` with `changesMade=false`, or `FAILED` with an explicit list of manual steps. No forward resume after a crash. |
| Security | Agent keys can never approve or apply; approval binds to `planHash`; writes only as the applying user; secrets masked in every output; append-only events; threat model reviewed by a second engineer. |
| Privacy | Plans hold configuration only, never telemetry values or credentials. |
| Observability | Metrics by tenant, origin and outcome (plans created, auto-applied, approved, conflicted, failed, rolled back; apply duration); structured logs without entity bodies. |
| Compatibility | Telemetra 4.3.1.x REST APIs; plan JSON versioned (`apiVersion: telemetra/changeplan/v1`), previous version readable. |
| Air-gapped | No external calls; no model involved; the edition check never needs a network connection. |
| Licensing and editions | Community code Apache 2.0 with the Telemetra header, in this repository, with no compile-time dependency on `telemetra-ext`; paid parts only behind SPIs. An edition check never touches devices, telemetry, alarms or rule chains, and never changes an existing plan. |

## Definition of Done

- All Must stories implemented; every condition has a passing automated test in
  its stage; nightly green three nights in a row, including the edition
  matrix (no licence, Standard, Enterprise, lapsed).
- Plan, diff, event and export JSON schemas published and used by A1, A2 and A3.
- `telemetra-diff` library released (Apache 2.0) and used by A2 offline.
- Community modules build and pass their tests from this repository alone;
  licence headers checked by the extended licence plugin configuration.
- Review UI shipped with user documentation ("How change plans work"), an
  administrator guide for policy rules, agent keys and notifications, and an
  edition table in the docs.
- Security review (agent keys, hash binding, masking, crash recovery, edition
  gate and lapse behaviour) by a second engineer.
- Pilot: William Gas has applied and undone at least one plan through MCP or
  the CLI on their environment (overview, "Pilot").
- Pull request clean-room checklist ticked.

## Decisions

The product owner's decisions of 2026-10-24
([`a-track-decisions.md`](a-track-decisions.md)) that apply here:

- **Editions:** core (create, review, diff, apply, undo, single approver,
  default retention) is Community in the Apache platform; auto-apply and
  approver notifications are Standard; second approver by default, retention
  up to 7 years and SIEM export are Enterprise.
- **Tables (A0-1):** our own tables, created by migrations that ship with the
  platform and run through the shared hook.
- **Default policy (overview-5, A0-2):** everything needs approval; a disabled
  "Auto-apply LOW risk assistant plans" template.
- **Second approver (A0-3):** off by default; on by default with the
  Enterprise compliance pack.
- **Notifications (A0-4):** in v1, through the notification center, to users
  who may approve (A0-S14).
- **Retention (A0-5):** 90 days for `before` images, 365 days for plans and
  events; Enterprise up to 7 years; SIEM: export API in v1, streaming with C3.
- **Operational actions (A0-6):** out of change plans and Track A v1.
- **Customers (A2-2):** `CUSTOMER` and `DASHBOARD_ASSIGNMENT` operations; no
  users.
- **Plan size (A2-7):** `maxSolutionResources` 50, up to 500 by a system
  administrator.
- **Licence lapse (A3-5):** existing plans stay visible and can be undone.

## Open questions

1. **Agent keys and editions.** The decision table lists agent keys under
   Standard, but A1 says read-only MCP is Community and accepts agent keys
   only, and agent keys are the control that stops an AI approving its own
   change. This spec keeps agent keys in Community and treats the Standard
   item as "agent keys that propose through MCP". Please confirm.
2. **Lapse and stricter controls.** This spec keeps an active second approver
   and the retention in force after an Enterprise lapse (a lapse never
   weakens a control or deletes evidence). Please confirm.
3. **Licence key.** Track A needs the `EditionGate` contract by sprint 4 (first
   paid feature). Who owns the `telemetra-ext` licence key design
   (`docs/differentiation-plan.md` open question 4)?
4. **William Gas approval process** (to learn in the pilot): who approves
   configuration changes there, do they need a second approver (Enterprise),
   which notification channels they use (web, e-mail, Teams, Slack), and how
   long they must keep change records.

## Declarations

- [x] The spec author did not read ThingsBoard 4.4+ or PE source code.
- [x] Every source above is public, or is black-box use of a licensed instance.
- [x] No text, images or assets were copied from ThingsBoard 4.4+ or PE.

| Role | Name |
|---|---|
| Spec author | AI agent (fresh session, clean-room rules applied) |
| Reviewer | To be named by the product owner |
| Implementer | To be named by the product owner (not the spec author) |

Provenance note for the reviewer: the revision of 2026-10-25 (applying
`a-track-decisions.md`) was made by a fresh AI agent launched from Claude Code
session `1648fbf0`, which `PROVENANCE.md` lists under "Known exposures". It
received no content from that session beyond the files in this repository; it
read only this repository and public documentation (sources above), and did
not open the upstream clone, any 4.4+ ref, PE source, or anything under
`~/.claude/` or `/private/tmp/claude-501/`.

The previous revision was written on 2026-10-24 by an
AI agent with a fresh context, launched from Claude Code session `1648fbf0`,
which `PROVENANCE.md` lists under "Known exposures" (licence-enforcement code
only, not this feature). The agent did not receive that session's content and
did not open the upstream clone, any 4.4+ ref, PE source, or anything under
`~/.claude/` or `/private/tmp/claude-501/`. The reviewer should rule on rule 7
of `docs/CLEAN_ROOM.md` before implementation starts.

## Implementation status

| Story | State | Where |
|---|---|---|
| A0-S1 Create and submit (CWTM-68) | In review | `telemetra/changeplan`: model, `V1__create_change_plans.sql`, `JdbcChangePlanStore`, `ChangePlanService`, `POST/PUT/GET /api/telemetra/changePlans`, `POST /{id}/submit` |

A0-S1 notes:

- Origin is set by the server. REST callers are `REST`, or `CLI` with a `telemetra-cli/<version>` User-Agent; claimed `origin`,
  `tenantId`, `proposedBy` and similar body fields are ignored. In-process channels pass their own authenticated
  provenance to `ChangePlanService`. C5's MCP case is covered at the service level; the `/api/mcp` route that sets
  `origin=MCP` and `agentKeyId` arrives with the MCP proposal tools (A1-S11, CWTM-76) and agent keys (A0-S10).
- Checking that the caller may read every target, risk classes, masking, plan limits per hour and retention belong
  to A0-S2, A0-S9 and A0-S12. A0-S1 already refuses system administrators and rule-chain operations from customer
  users, enforces `maxOpsPerPlan` (`telemetra.changeplan.max_ops_per_plan`, default 200, at most 1,000) and keeps
  plans of other tenants invisible (404).
