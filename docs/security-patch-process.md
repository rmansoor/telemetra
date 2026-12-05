# Security patch process

Status: **proposed**, pending product owner sign-off on the support window and
response times (marked *Proposed* below). The intake and upstream-fix steps
follow rules already in `PROVENANCE.md` and `docs/CLEAN_ROOM.md`.

Telemetra is based on ThingsBoard CE 4.3.1.7. Upstream supports its `lts-4.3`
line until **2027-07-20**. Until then, some fixes can come from upstream; after
that, every vulnerability fix is ours.

## Where vulnerabilities come from

| Source | How it reaches us |
|---|---|
| Our dependencies (Maven, npm, Docker base images, GitHub Actions) | Dependabot security PRs, the weekly Trivy scan (`telemetra-security.yml`), the CI license and SBOM checks |
| Upstream ThingsBoard `lts-4.3` | Upstream release notes and security advisories for 4.3.x |
| Our own code (core hooks, enterprise extension, MCP server) | Code review, tests, and private reports under `security.md` |
| Reports from users or researchers | The private channel in `security.md` |

## Triage

Every finding gets a severity (CVSS where available), and we decide whether
Telemetra is affected, given which components are deployed and reachable.

| Severity | Response target (*Proposed*) | Ships as |
|---|---|---|
| Critical, exploitable in a default deployment | Fix or mitigation within **7 days** | Out-of-band patch release |
| High | Within **30 days** | Next patch release |
| Medium | Within **90 days** | Next minor or patch release |
| Low | Best effort | Regular releases |

If a fix isn't ready in time, publish a mitigation (configuration change,
disabling the affected feature) in the release notes or advisory.

## Taking a fix from upstream `lts-4.3`

Only fixes from the Apache 2.0 `lts-4.3` line are allowed. Nothing from 4.4.0 or
later may enter the repository (`PROVENANCE.md`, rule 1).

1. **Identify** the upstream commit on `lts-4.3` that fixes the issue, from the
   upstream changelog or advisory.
2. **Verify the license** before looking at the change (`PROVENANCE.md`, rule 2):
   - the commit's tree has `LICENSE` with the SHA-256 recorded in `PROVENANCE.md`;
   - the commit is not a descendant of `31936b09d2`, the upstream commit that
     relicensed ThingsBoard under BSL 1.1. CI also fails if that commit enters
     our history.
3. **Take the fix** by cherry-picking that commit only. Never merge an upstream
   branch. If it doesn't apply cleanly, resolve conflicts against our code; don't
   pull in neighbouring upstream commits.
4. **Record it** in the "Upstream fixes taken from lts-4.3" table in
   `PROVENANCE.md`: commit, date taken, license verified (yes), and notes.
5. **Mark modified files** as usual (`tools/telemetra/check_modifications.py --fix`).
6. **Release** through the normal PR, CI and release process below.

If the only available fix is in upstream 4.4 or later, we cannot use it. Write
our own fix from the public advisory alone, following the clean-room process
(`docs/CLEAN_ROOM.md`): someone who hasn't read the 4.4+ code writes it.

## Our own and dependency fixes

1. Fix on a branch, with a test that fails before the fix where practical.
2. Open a PR. Security-sensitive changes get a code review before merge.
3. CI must pass: build and fast tests, provenance checks, dependency scan, and
   license checks (Maven and npm).
4. For enterprise extension or MCP server fixes, update `CHANGELOG.md` in
   `telemetra-ext` under a *Security* heading.

## Releases and support window

- **Patch releases** (`vX.Y.Z+1`): *Proposed* monthly when there are fixes, and
  out of band for Critical issues. Tagging `v*` runs the release workflow, which
  publishes images, the SBOM and the notices.
- **Supported versions** (*Proposed*): the latest minor release receives all
  security fixes; the previous minor release receives Critical and High fixes
  for 3 months after a new minor ships.
- **4.3 base line** (*Proposed*): supported through upstream end of life
  (2027-07-20) and for **12 months after**, while a move to a newer base is
  planned. After 2027-07-20, there are no upstream `lts-4.3` fixes; every fix is
  ours and follows the clean-room rules.

## Disclosure

- Acknowledge private reports within 3 business days (`security.md`).
- After the fix is released, publish a GitHub security advisory with affected
  versions, the fix version and any mitigation, and credit the reporter if they
  agree.
- Release notes list security fixes under a *Security* heading with the CVE or
  advisory ID.

## Open decisions for the product owner

1. Approve or change the response targets.
2. Approve or change the patch cadence and supported-versions policy.
3. Approve or change the 4.3 support window (proposed: upstream EOL + 12 months).
4. Name a dedicated security contact or address for `security.md`.
