# Feature documentation

This folder holds the public specifications, runbooks and user guides for
Telemetra features. Verification evidence, decision records and planning
material are kept in the maintainers' private records; specifications that
mention them by name ("verification", "decision NNN") refer to those records.

| Feature | State | Specification | Runbooks and guides |
| --- | --- | --- | --- |
| Tenant branding: authenticated workspace | Implemented and locally verified; not released to production | [Specification](specs/tenant-branding.md) | [User guide](user-guide/branding.md) |
| Tenant-branded login pages | Implemented and locally verified; not released to production | [Specification](specs/tenant-login-branding.md) | [User guide](user-guide/branding.md#publish-a-branded-login-page) |
| Enterprise SSO (OIDC) | First slice locally verified with a real Keycloak browser login; required SSO for linked users locally verified; not released to production | [Specification](specs/enterprise-sso.md); [required SSO](specs/required-sso.md) | [User guide](user-guide/single-sign-on.md) |
| SCIM provisioning | First customer-user subset implemented and locally verified; real-provider connectors pending | [Specification](specs/scim-provisioning.md) | [User guide](user-guide/user-provisioning.md) |
| Read-only operators and device groups | First slice implemented and locally verified; production rollout pending | [Specification](specs/scoped-device-access.md) | [User guide](user-guide/device-groups-and-operators.md) |
| Read-only MCP server | Local and Keycloak/HTTPS deployments verified; production rollout pending | [Implementation](specs/mcp-local-implementation.md); [remote authorization](specs/mcp-remote-authorization.md); [grant storage](specs/mcp-grant-storage.md); [Keycloak integration](specs/mcp-keycloak-integration.md); [production runtime](specs/mcp-production-runtime.md); [storage security](specs/mcp-storage-security.md); [desktop keyring](specs/mcp-desktop-keyring.md) | [User guide](user-guide/mcp.md); [test plan](testing/mcp-test-plan.md); [production install](testing/mcp-production.md); [storage security runbook](testing/mcp-storage-security.md); [operations runbook](testing/mcp-operations.md); [soak](testing/mcp-soak.md); [desktop keyring checklist](testing/mcp-desktop-keyring.md) |
| Durable MCP audit metadata | Opt-in persistence and tenant-admin lookup/retention locally verified | [Specification](specs/mcp-durable-audit.md); [operations](specs/mcp-audit-operations.md) | [User guide](user-guide/mcp-audit.md); [operations runbook](testing/mcp-audit-operations.md) |
| Linux package and service rename | Implemented and locally verified (package contents, rendered images) | [Specification](specs/package-rename.md) | Upgrade notes in the specification |
| Custom domains | Deferred; no implementation | Follow-on scope in the branding specifications | — |
| Branded account emails | Implemented and locally verified with real SMTP delivery; logos not included | [Specification](specs/branded-emails.md) | [User guide](user-guide/branding.md#branded-account-emails) |

Start with the [user guides](user-guide/README.md) for everyday tasks.
[Extension integration](extensions.md) lists the core hooks that optional
extensions use. [Connectivity](connectivity.md) lists every outbound connection
the platform makes by default.

## Working convention

1. Before coding, create or update `specs/<feature>.md` from
   [the template](specs/_template.md): source and provenance, user behavior,
   scope, API and data model, acceptance checks and open questions.
2. Keep the specification and this table aligned with the implementation.
3. Maintain end-user documentation as each feature is completed: prerequisites,
   setup, everyday tasks, examples, limits and troubleshooting.
4. Keep passwords, tokens and local databases out of tracked documentation.

Follow [the clean-room policy](CLEAN_ROOM.md) for features that overlap
ThingsBoard 4.4+ or PE, and update `PROVENANCE.md` when adding core hooks.
