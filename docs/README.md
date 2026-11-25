# Feature documentation

This folder records what we are building, the decisions we make, what has been
verified, and what remains open. Update it as work happens, not only at release.

| Feature | State | Design | Evidence |
| --- | --- | --- | --- |
| Tenant branding: authenticated workspace | Implemented and verified in an isolated local instance; not released to production | [Specification](specs/tenant-branding.md) | [Verification](verification/tenant-branding.md) |
| Tenant-branded login pages | Implemented and locally verified; not released to production | [Specification](specs/tenant-login-branding.md) | [Verification and limits](verification/tenant-login-branding.md) |
| Enterprise SSO (OIDC) | First slice locally verified with real Keycloak browser login; explicit identity bindings; not production released | [Specification](specs/enterprise-sso.md); decision 024 | [Verification](verification/enterprise-sso.md) |
| SCIM provisioning | First customer-user subset implemented and locally verified; real-provider connectors pending | [Specification](specs/scim-provisioning.md) | [Verification](verification/scim-provisioning.md) |
| Custom domains | Deferred at the user's request on 2026-10-27; no implementation | Follow-on scope in the branding specifications; decision 014 | None |
| Branded emails | Planned; no implementation | Follow-on scope in the branding specifications | None |
| Read-only operators and device groups (P2 first slice) | Implemented and locally verified; explicit activation and operator workspace; production rollout pending | [Specification](specs/scoped-device-access.md); decision 027 | [Verification](verification/scoped-device-access.md); [endpoint inventory](verification/scoped-endpoint-inventory.md) |
| Read-only MCP server (A1) | Local tools, approved grants, real Keycloak/HTTPS, user-reported browser completion and actual Codex administrator/restricted-user reads verified; bounded session lifecycle verified; 72-hour CLI soak running with full-duration result pending; production rollout pending | [Current Node specification](specs/mcp-local-implementation.md); [historical A1 plan](specs/a1-mcp-server.md); [remote design](specs/mcp-remote-authorization.md); [grant storage](specs/mcp-grant-storage.md); [backlog](planning/mcp-backlog.md) | [MCP evidence](verification/mcp-server.md); [Keycloak evidence](verification/mcp-keycloak.md); [test plan](testing/mcp-test-plan.md) |
| Durable MCP audit metadata | Opt-in persistence and tenant-admin lookup/retention locally verified; review pending; production roles/deployment follow-on | [Specification](specs/mcp-durable-audit.md); [operations](specs/mcp-audit-operations.md) | [Audit evidence](verification/mcp-durable-audit.md); [operations evidence](verification/mcp-audit-operations.md); [user guide](user-guide/mcp-audit.md) |

For end-user connection steps, example questions, limits and troubleshooting, use the
[MCP user guide](user-guide/mcp.md).

For hands-on acceptance steps, QA accounts and test commands, use the
[validation walkthrough](validation.md).

The [decision log](decisions/feature-decisions.md) records accepted choices,
their reasoning, alternatives and consequences. The [enterprise roadmap](enterprise-roadmap.md)
provides the wider context; [extension integration](extensions.md) lists core hooks.

## Working convention

1. Before coding, create/update `specs/<feature>.md` with source/provenance,
   user behavior, scope, API/data model, acceptance checks and open questions.
2. Record consequential decisions in `decisions/feature-decisions.md` when
   made. Distinguish accepted decisions from proposals. If a choice changes,
   mark the old entry superseded and link the replacement rather than erasing it.
3. Keep the specification and this status table aligned with the implementation.
4. Record observed checks, environment, failures, fixes and limitations in
   `verification/<feature>.md`. Distinguish unit, simulated-runtime, real-API
   and actual-browser evidence. Do not treat compilation as end-to-end proof.
5. Maintain end-user documentation as each feature is completed: prerequisites,
   access and setup, everyday tasks, examples, limits, troubleshooting and support.
   Link the guide from this index and the feature specification, and update it
   whenever user-visible behavior changes. Current guide: [MCP](user-guide/mcp.md).
6. Keep passwords, tokens and local databases out of tracked documentation.
   Link to ignored local artifacts where appropriate and state that those
   artifacts are not available in a fresh checkout.

Commercial source stays in the separate extension repository. The platform's
`docs/` remains the central feature and decision record, even when a feature's
implementation and tests live elsewhere. Follow [the clean-room policy](CLEAN_ROOM.md)
for overlapping features and update `PROVENANCE.md` when adding core hooks.

Published tenant login pages now display their enabled SSO connection's button
(2026-10-29, local Keycloak verification). Generic login remains unchanged.
See [SSO verification](verification/enterprise-sso.md).

SCIM user provisioning first slice is implemented under Enterprise → User
provisioning. See the [specification](specs/scim-provisioning.md) and
[local verification](verification/scim-provisioning.md). Real-provider connector
validation and group/role synchronization remain follow-on work.

MCP HTTPS deployment packaging: [specification](specs/mcp-production-runtime.md),
[operator install/upgrade guide](testing/mcp-production.md),
[private verification](verification/mcp-production.md). CWTM-115 is In Review;
public release remains gated by CWTM-109.

MCP production storage security: [spec](specs/mcp-storage-security.md),
[secret/role/rotation/recovery runbook](testing/mcp-storage-security.md),
[private evidence](verification/mcp-storage-security.md). CWTM-116 implementation
is In Review; environment-specific production approval remains open.

MCP desktop/keyring qualification: [spec](specs/mcp-desktop-keyring.md),
[owner checklist](testing/mcp-desktop-keyring.md), [matrix and evidence](verification/mcp-desktop-keyring.md).
CWTM-117 is In Progress: CLI/macOS keyring checkpoints pass; desktop GUI remains pending.
