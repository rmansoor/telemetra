# Spec: Tenant-branded account emails

| Item | Value |
|---|---|
| Spec author | Claude Code session, for the Telemetra product owner |
| Implementer | Same session |
| Reviewer | Product owner (pull request review) |
| Date signed off | Pending review |
| Overlaps with | ThingsBoard PE white-labeling (custom email templates), as described publicly |

## Sources used

| Source | Link or description | Date read |
|---|---|---|
| Telemetra repository | Existing mail service, Apache 2.0 email templates and tenant branding in v0.1.0 | 2026-12-05 |
| Telemetra tenant branding specification | `docs/specs/tenant-branding.md` (follow-on scope: branded emails) | 2026-12-05 |

No ThingsBoard 4.4+ or PE material was read.

## Customer problem

Resellers and equipment makers brand their tenant's workspace and login page, but
account emails still arrive as "Telemetra". Their customers receive an activation
or password-reset email from an unfamiliar product, which looks like phishing and
undermines the white-labeled experience.

## Behavior

- Applies to account emails sent to a tenant's users: account activation, account
  activated, password reset requested, password was reset, account lockout and
  two-factor verification codes.
- The recipient's tenant brand is used: saved organization name in the subject,
  body text and sign-off; saved primary color on the heading and button, with black
  or white button text, whichever has the higher contrast.
- Without a saved brand, or for system administrators, emails use the deployment
  brand (`brand.name` and the default colors).
- No configuration step: emails follow the saved tenant brand.
- Tenant names are HTML-escaped in templates; control characters are removed and
  names are limited to 128 characters, so a name cannot inject markup or mail headers.
- If the brand lookup fails, the email is still sent with the deployment brand.

## Our design

- **Core hook:** `MailBrandingProvider` (optional bean) returns a tenant's name and
  colors. `DefaultMailService` resolves the recipient's tenant from their email,
  asks the provider, and adds `brandName`, `brandColor` and `brandForeground` to the
  template model. Subjects take the name as a message argument. Listed in `PROVENANCE.md`.
- **Templates:** the six account templates use the model values instead of the
  hard-coded product name and button color. `brand.name` in `messages.properties`
  holds the deployment name, kept in sync by `brand/apply_brand.py`.
- **Extension:** `TenantMailBrandingProvider` reads the saved tenant branding. It is
  registered only when the platform provides the hook, so the extension still loads
  on earlier platform builds.

## Out of scope

Logos in emails (many clients block embedded or remote images), custom email text
or templates per tenant, sender address per tenant, API usage limit emails, and
emails sent by rule chains.

## Declarations

- [x] The spec author did not read ThingsBoard 4.4+ or PE source code.
- [x] Every source above is public, or is black-box use of a licensed instance.
- [x] No text, images or assets were copied from ThingsBoard 4.4+ or PE.
