# Feature specs

Every Telemetra feature that also exists in ThingsBoard 4.4+ or ThingsBoard PE
starts here, before any code is written. The spec is our evidence that the
feature was designed from public information and our own requirements, not from
BSL-licensed source. See [`../CLEAN_ROOM.md`](../CLEAN_ROOM.md).

Features that overlap today: white-labeling, fine-grained roles and entity
groups, integrations, scheduled reports, scheduler, analytics (Trendz), the CLI,
and the mobile app.

## Specs in this folder

| Spec | Feature |
|---|---|
| `tenant-branding.md`, `tenant-login-branding.md` | Tenant branding and branded login pages |
| `enterprise-sso.md` | Enterprise SSO (OIDC) |
| `scim-provisioning.md` | SCIM user provisioning |
| `scoped-device-access.md` | Read-only operators and device groups |
| `mcp-*.md` | Read-only MCP server, its deployment, storage and audit |
| `a0-change-plans.md` | Change plans (plan, review, apply, undo). Imported unchanged from the Track A specs; not yet signed off |

## How to write one

1. Copy [`_template.md`](_template.md) to `<feature>.md`.
2. The **spec author** studies only public sources: documentation, API
   references, marketing pages, videos, and black-box use of a licensed
   ThingsBoard instance. Cite each source.
3. Write the behavior in your own words. No code, file names, class names or
   screenshots from ThingsBoard 4.4+ or PE.
4. A reviewer checks the spec against these rules and signs it off.
5. The **implementer** works from the spec and our own code only. Where
   possible, the implementer is not the spec author.

AI coding tools count as people here: start them in this repository, and never
in a session that has opened ThingsBoard 4.4+ or PE source.
