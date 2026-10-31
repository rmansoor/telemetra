# P1: Tenant branding, first slice

Status: implemented and verified in an isolated local instance, including real
backend/browser checks and a server/database restart; not released to production.
See [verification](../verification/tenant-branding.md),
[decisions 001–009](../decisions/feature-decisions.md) and
[extension integration](../extensions.md).

## Source and provenance

Requirements come from the owner-supplied **Telemetra Enterprise Priorities**,
2026-10-23, P1 on page 6 and extension principles on page 14, plus Telemetra's
own branding configuration and Apache-baseline code. No upstream 4.4+ or PE
source was consulted. This scope is an original design based on the supplied
requirements, not a reproduction of another product's behavior. No external
product documentation was used.

## User outcome

A tenant administrator can set the organization name, logo and primary color,
preview them, save them, and restore deployment defaults. Users belonging to
that tenant see the branding after login and after reload.
The authenticated browser title uses the tenant name and restores the deployment
name on logout, including when the previous route had a literal extension title.

The first slice covers authenticated application chrome. The deployment brand
remains the default for login and system administration. Custom domains,
tenant discovery before login, email templates and mobile branding require
separate designs before implementation.

## Behavior

- Settings contain a display name, a raster logo and a primary color in
  `#RRGGBB` form. Empty overrides inherit the deployment value.
- Preview is local until Save succeeds. Cancel discards unsaved edits.
- Reset removes overrides after an explicit confirmation and restores defaults.
- Tenant administrators can update their own tenant. Tenant and customer users
  can read only their own tenant's resolved public branding fields.
- Resolve tenant identity from the authenticated principal. Do not accept a
  caller-selected tenant identifier on the self-service endpoint.
- System administrators retain deployment branding in the initial slice.
- Clear branding state on logout and account changes, including failed login
  and expired sessions. Never show tenant A's brand to tenant B.
- Missing or unavailable settings fall back to deployment branding. Device
  operation and login must not depend on branding availability.

## Constraints

- Implement settings, validation and the administration page in the commercial
  extension. Keep core changes limited to a branding provider contract and
  consumption in the shared logo/theme surfaces; record hooks in provenance.
- Persist versioned settings through the existing tenant-scoped administration
  settings service, under `telemetra.tenantBranding.v1`; no first-slice migration.
- Use locally stored PNG/JPEG logos, with server-side format verification,
  a 512 KiB encoded-file limit and a 2048 by 2048 pixel limit. Reject SVG and
  external logo URLs in this increment. Serve with the verified content type.
- Enforce name length of 1–80 trimmed characters when supplied. Render names
  as text. Validate colors on the server as well as the client.
- Keep a readable foreground color and visible keyboard focus when applying
  the selected primary color. Do not globally recolor dashboard contents.
- Update only branding settings; preserve other tenant configuration.
- Apply the existing platform's CSRF, authentication, authorization and audit
  conventions rather than introducing parallel mechanisms.

## Acceptance checks

1. Tenant A saves a brand; A's tenant administrator and customer users see it
   after reload. Tenant B and system administrators see their own defaults.
2. Tenant B cannot read A's branding or modify A's settings using forged IDs,
   direct requests or manipulated client state.
3. Customer users cannot save or reset branding.
4. Invalid names, colors, oversized logos and disguised formats are rejected
   server-side without changing persisted settings.
5. Preview/cancel do not persist. Save survives reload. Reset restores defaults.
6. Logout followed by a different tenant login leaves no prior branding visible.
7. Settings-fetch failure produces usable deployment defaults.
8. Existing logo placement, responsive navigation and keyboard controls remain
   usable with light and dark primary colors and wide/tall logos.

## Initial code observations

The current `brand/brand.json` describes a deployment-wide brand. Shared logo
components live under `ui-ngx/src/app/shared/components/`. Existing tenant
read endpoints allow system and tenant administrators; the generic tenant
save endpoint is system-admin-only. Therefore, exposing that generic save
endpoint to tenant administrators is not an appropriate shortcut for branding.

## Follow-on slices

1. Explicit tenant login routes and validated, minimal public branding lookup:
   implemented and locally verified in [slice 2](tenant-login-branding.md).
2. Verified custom-domain ownership and routing, including reverse-proxy trust.
3. Tenant email branding with template validation and safe preview delivery.

Each slice needs its own security and deployment acceptance criteria. Finishing
the authenticated first slice does not constitute completion of all P1 scope.
