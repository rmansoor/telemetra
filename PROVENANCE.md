# Provenance

This file records where the Telemetra source comes from and why it is safe to
distribute commercially. Keep it current: every change to the baseline or to the
upstream relationship gets an entry here.

## Baseline

| Item | Value |
|---|---|
| Upstream project | ThingsBoard Community Edition, https://github.com/thingsboard/thingsboard |
| Upstream tag | `v4.3.1.7` |
| Upstream commit | `6590991200068ad8c3a6f4ebdba37272df2e0b1a` (2026-10-22) |
| Upstream license at that commit | Apache License 2.0 |
| `LICENSE` SHA-256 at that commit | `c1b9df1275e769f3dbab000d1e457a2d4b0f28eb5da6c77e48dc37eeba202ed7` |
| Fork branch | `product/main`, created from the tag above |

## Why this baseline

ThingsBoard relicensed the platform from version 4.4.0 (upstream commit
`31936b09d2`, 2026-09-28) under the Business Source License 1.1. Under that
license, free commercial production use is limited to 100 devices on one server
and requires the ThingsBoard logo and a vendor-issued license key. Each 4.4+
version only becomes Apache 2.0 four years after its release.

`v4.3.1.7` is the latest upstream release published under Apache 2.0, so it is
the newest code we can modify, rebrand and sell without those limits.

## Rules that follow from this

1. **Nothing from upstream 4.4.0 or later enters this repository.** No merges,
   no cherry-picks, no copied snippets, no ported UI assets. See
   [docs/CLEAN_ROOM.md](docs/CLEAN_ROOM.md).
2. Fixes from the upstream `lts-4.3` branch may be taken only after checking
   that the commit's tree still carries the Apache 2.0 `LICENSE` (compare the
   SHA-256 above). Record each one in the log below.
3. Upstream SPDX headers stay on upstream files. Our own files use
   `license-header-telemetra.txt`.
4. The ThingsBoard name and logo are not used in the product. `NOTICE` names
   the origin of the code; that is the only intended use.

## Change log against the baseline

| Commit subject | Why |
|---|---|
| Remove the Community Grant enrollment flow | Reverts upstream `84220d92ed`, `fde6809287`, `ad83124299`, `b844395c32`. The flow contacted license.thingsboard.io and could download and run a remote binary. |
| Disable vendor update checks by default | The update checker sent an instance id to updates.thingsboard.io every hour. Now off by default, with a configurable server. |
| Rebrand user-facing surfaces to a configurable brand | Trademark compliance. Brand lives in `brand/brand.json`. |
| Publish Docker images to ghcr.io/rmansoor/telemetra | Our own registry. |
| Add provenance, clean-room policy and Phase 0 docs | This file and its companions. |
| Add CI, SBOM and vulnerability scanning | See `.github/workflows/telemetra-*`. |
| Add optional UI extension hooks for tenant branding | Original design in `docs/specs/tenant-branding.md`; observable branding, optional providers/routes/menu entries, accessible logo labels and tenant-aware browser titles. Commercial implementation remains in a separate checkout; no upstream 4.4+ or PE code used. Hook inventory: `docs/extensions.md`. |
| Add optional tenant-login presentation and routing hooks | Original design in `docs/specs/tenant-login-branding.md`, decisions 010–013. An optional login-brand stream styles the existing login form; a route marker preserves OAuth-client loading. Credential/MFA handling stays in the existing flow. Publication, public lookup and alias migration live in the separate extension; no upstream 4.4+ or PE material used. |

| Mark modified upstream files and list them in `MODIFICATIONS.md` | Apache 2.0 section 4(b). Enforced by `tools/telemetra/check_modifications.py` in CI. |
| Generate `THIRD-PARTY-NOTICES.md` from the SBOM | Lists every shipped dependency and its license; release builds regenerate it. |
| Add spec template, PR clean-room checklist and BSL text scan | Enforcement of `docs/CLEAN_ROOM.md`. |
| Move the repository to `crosswalk-data/telemetra`; images to `ghcr.io/crosswalk-data/telemetra`; Copper Line logo and color; remove the login logo link to thingsboard.io and the GitHub badge that called api.github.com/repos/thingsboard | Only `product/main` was copied, with no tags. The local `mainline` remote and the `v4.4` / `v4.4.0.1` tags were removed (rule 6); upstream is fetched from the `lts-4.3` branch only. In-product help links still point to thingsboard.io docs until our docs site exists (docs-site plan D4). |
| Publish the repository at `rmansoor/telemetra`; images to `ghcr.io/rmansoor/telemetra` | Public home of the open-source product. Internal planning, commercial, legal and verification records stay private and were removed from the public history. |
| Add an optional password login hook (`PasswordLoginPolicy`) and `PasswordLoginNotAllowedException` | Original design in `docs/specs/required-sso.md`. Consulted after a verified password; lets the enterprise extension require single sign-on for linked users. |
| Add an optional mail branding hook (`MailBrandingProvider`) for tenant-branded account emails | Original design in `docs/specs/branded-emails.md`. Account-email templates and subjects take the brand name and colors; without a provider they use the deployment brand. |
| Rename the Linux package, service, OS user and install paths to `telemetra` | Trademark separation; see `docs/specs/package-rename.md`. The server config keeps the name `thingsboard.yml`; the database name is unchanged. |

## Upstream fixes taken from lts-4.3

| Upstream commit | Date taken | License verified | Notes |
|---|---|---|---|
| (none yet) | | | |
