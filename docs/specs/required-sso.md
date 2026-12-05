# Spec: Required single sign-on for linked users

| Item | Value |
|---|---|
| Spec author | Claude Code session, for the Telemetra product owner |
| Implementer | Same session |
| Reviewer | Product owner (pull request review) |
| Date signed off | Pending review |
| Overlaps with | Single sign-on enforcement offered by identity-aware SaaS products generally; no ThingsBoard 4.4+ or PE source consulted |

## Sources used

| Source | Link or description | Date read |
|---|---|---|
| Telemetra repository | Password authentication provider, enterprise SSO extension and `docs/specs/enterprise-sso.md` (follow-on: forced SSO) | 2026-12-05 |

## Customer problem

With SSO enabled, linked users can still sign in with a Telemetra password. Security
teams then can't rely on their identity provider's MFA, conditional access or
offboarding, which is a common finding in enterprise security reviews.

## Behavior

- A tenant administrator turns on **Require single sign-on for linked users** on the
  single sign-on page.
- While the tenant's SSO connection is enabled and the requirement is on, a linked
  user who enters a **correct** password is refused with: "Your organization requires
  single sign-on. Use the work-account sign-in option." The refusal is audit-logged
  as a failed login.
- A wrong password still returns the usual invalid-credentials error, so the
  response never reveals whether an account exists or is linked.
- Not affected: unlinked users; tenant and system administrators (kept for recovery
  from an identity provider outage); SSO sign-in; existing sessions and token refresh.
- Disabling the connection pauses the requirement.

## Our design

- **Core hook:** `PasswordLoginPolicy`, consulted by the password authentication
  provider after the password and authority checks, inside its audit-logged block.
  `PasswordLoginNotAllowedException` carries the user-facing message, and the error
  handler returns it with HTTP 401. Listed in `PROVENANCE.md`.
- **Extension:** `require_sso` column on the tenant's SSO connection (idempotent
  migration `sso-v2.sql`), exposed as `requireSso` in the connection API and UI.
  `SsoPasswordLoginPolicy` refuses password sign-in when the user has a binding in an
  enabled connection with `require_sso`. It is registered only when the platform
  provides the hook.

## Out of scope

Requiring SSO for tenant administrators, per-customer or per-user requirements,
revoking existing sessions when the requirement is turned on, and SAML.

## Declarations

- [x] The spec author did not read ThingsBoard 4.4+ or PE source code.
- [x] Every source above is public, or is black-box use of a licensed instance.
- [x] No text, images or assets were copied from ThingsBoard 4.4+ or PE.
