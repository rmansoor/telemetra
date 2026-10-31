# P1, slice 2: Tenant-branded login pages

Status: implemented and locally verified; not released to production.
See [verification](../verification/tenant-login-branding.md) for observed checks
and coverage limits.

## Source and provenance

Based on the owner-supplied Telemetra Enterprise Priorities (2026-10-23), P1
per-tenant login branding, the verified first-slice implementation, and local
Apache-baseline authentication/routing interfaces. This is an original design.
No upstream 4.4+ or PE source or artifacts were consulted. No external product
behavior was researched. Decisions: [010–013](../decisions/feature-decisions.md).

## User outcome and scope

A tenant admin publishes a login address such as `/login/acme` from the branding
settings page. Visitors see the tenant's saved logo, name and color before
signing in. Admins can rename or unpublish that address. The default `/login`
continues to use the deployment brand.

This slice does not add domains, email templates, tenant-specific credential
stores, user discovery by email, or a new authentication mechanism. Existing
password, OAuth and MFA processing must remain intact. A branded address is a
presentation choice: successful login always takes permissions and workspace
identity from the authenticated account, including when that account belongs
to another tenant.

## Publishing and public data

- Publishing is opt-in and tenant-admin-only. The editor states that the saved
  organization name/logo/color will become public; unsaved previews are not published.
- One published slug per tenant; each slug belongs to at most one tenant.
- Slugs contain 3–63 lowercase ASCII letters, digits and internal hyphens; no
  leading/trailing hyphen. Reserve existing reset/activation/MFA path names.
- The public response contains exactly `displayName`, `primaryColor` and
  `logoDataUrl`. Reuse the first slice's image/color validation and saved values.
- Unknown, malformed and unpublished slugs return the same not-found response.
  The login page clears previous branding and shows a generic unavailable
  message with a usable deployment login. No tenant ID or private configuration
  is returned. Public responses use `Cache-Control: no-store`.
- Rename immediately stops future lookups of the old alias. Unpublish removes
  the mapping. Resetting name/logo/color and unpublishing are separate actions.
- Clear old public branding while a different address loads. Cancel stale
  lookups and bound request duration so slow/error responses cannot trap login.

## API

| Method and path | Access | Contract |
| --- | --- | --- |
| `GET /api/telemetra/branding/login` | Own tenant admin | `{ "slug": "acme" }`, or null slug when unpublished |
| `PUT /api/telemetra/branding/login` | Own tenant admin | Publish/rename with `{ "slug": "acme" }`; conflict gives a generic 409 |
| `DELETE /api/telemetra/branding/login` | Own tenant admin | Unpublish only the caller's alias |
| `GET /api/noauth/telemetra/branding/{slug}` | Public | Allowlisted branding fields only, or uniform 404 |

Administrative scope comes from the principal, never from a request tenant ID.
Changes use the existing audit service without logging logo bytes or credentials.

## Storage and deployment

Brand values stay in `telemetra.tenantBranding.v1`. A new extension-owned
`telemetra_login_branding` table stores tenant UUID and unique slug, with a
cascading tenant foreign key. Use parameterized queries and a database-enforced
atomic upsert rather than a read-then-write uniqueness check.

The module ships its own SQL migration. Login publishing is disabled by default;
apply the migration before enabling it in production. An explicit local-dev
schema-initialization option is allowed for the isolated test database. No core
database migration or general relaxation of API authentication is needed: the
public read lives under the existing `/api/noauth/` security boundary.

Core changes remain presentation/routing hooks around the existing login form.
The extension owns public lookup, publication management and brand resolution.
Authenticated brand state takes precedence once login succeeds; public branding
cannot overwrite a signed-in user's workspace brand.

## Acceptance checks

1. Unpublished existing tenants expose no public branding. Publication requires
   a tenant admin; customer/system/anonymous publication calls are rejected.
2. Publish tenant A's alias and load its page in a signed-out real browser.
   Logo/name/color and browser title reflect the saved brand; login works.
3. Tenant B cannot claim A's alias or rename/delete A's mapping. Concurrent
   claims have one owner; conflict does not destroy the caller's existing alias.
4. Rename/unpublish invalidates the old public lookup. Tenant deletion removes
   its mapping. Private brand values are unaffected by unpublishing.
5. Public JSON contains only the three allowlisted fields. Invalid/missing/
   unpublished paths yield the same response and disclose no private identity.
6. Navigate between A, B, default and unknown login pages without stale branding.
   A delayed response cannot restore a previous route's brand.
7. A failed login retains the selected public brand and leaves credentials
   retryable. Successful login as B from A's URL shows B's workspace/permissions.
8. Existing password recovery and MFA routes are not mistaken for slugs. Existing
   OAuth loading and authentication behavior remain unchanged.
9. Publication survives server/database restart. Enabled/disabled extension
   states and missing/unavailable public API leave a usable default login.
10. Inspect desktop/mobile layouts, logo bounds and readable light/dark colors
    in the actual application; document any browser tooling gaps separately.

## Open/deferred items

- Custom-domain ownership, TLS and reverse-proxy trust require a later design.
- Brand-specific reset/MFA/email screens are outside this slice; those screens
  use deployment branding. Credentials and MFA enforcement are not bypassed.
- Cross-session live refresh remains deferred; saved pages load current values
  on navigation/reload. Distributed invalidation is unnecessary without caching.
