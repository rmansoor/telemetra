# Clean-room policy

Upstream ThingsBoard 4.4.0 and later is licensed under the Business Source
License 1.1. Code derived from it would bind Telemetra to that license. Several
features we plan to sell (white-labeling, role-based access, integrations,
reports, scheduler) exist in upstream 4.4+. We build our versions from scratch.
This policy keeps that work clean and gives us evidence that it is.

## Rules for everyone working on Telemetra

1. **Don't read the BSL source.** Don't open, browse, diff, search or
   paste from upstream `master`, any `v4.4*` or later tag, the `lts-4.4` branch,
   or ThingsBoard PE sources. This applies to people and to AI coding tools.
2. **Public docs and the running product are fine.** You may read public
   documentation and API references, and use a licensed ThingsBoard instance as
   a black box, to understand what a feature does. Write down what you learned
   as a functional spec in your own words before coding.
3. **Specs first, code second.** Each feature that overlaps with upstream 4.4+
   starts with a spec in `docs/specs/`. The spec cites the public sources it
   used. Implementation references only the spec and our own code.
4. **Separate roles when possible.** The person who studies upstream behavior
   writes the spec. A different person implements it.
5. **No upstream artifacts.** Don't use 4.4+ jars, Docker images, widget
   bundles, dashboards, translation files or images, even as test fixtures.
6. **Keep the local clone separate.** The original clone at
   `../thingsboard` tracks upstream `master`. Do Telemetra work only in this
   repository. Never add a remote that points at 4.4+ refs to this repository.
7. **AI sessions follow the same rules.** Start AI coding tools in this
   repository. A session (conversation, agent or chat) that has opened 4.4+ or
   PE source must not be used to design or write an overlapping feature; start
   a new one. Record any such exposure in `PROVENANCE.md`.
8. **Know who has been exposed.** Anyone who has read 4.4+ or PE source is
   listed in `PROVENANCE.md` under "Known exposures", with the scope. They may
   write specs from public sources, but should not implement the overlapping
   feature they were exposed to.

## Specs

Spec template and rules: [`specs/README.md`](specs/README.md).

## Automated checks

CI (`.github/workflows/telemetra-ci.yml`) enforces what a machine can check:

| Check | Fails when |
|---|---|
| History does not contain upstream 4.4+ commits | The upstream commit that introduced BSL (`31936b09d2`) is in our history |
| No code from BSL-licensed ThingsBoard | Names that exist only in upstream 4.4+ licensing code appear outside `docs/` |
| No Community Grant code | Community Grant code reappears |
| Modified upstream files are marked | An upstream file changed without its notice, or `MODIFICATIONS.md` is stale |
| License deny-list | A dependency is under BSL, SSPL or AGPL |
| Third-party notices | A dependency has no known license |

These checks catch accidents. They can't prove clean-room work; the specs and
the pull request checklist do that.

## Pull request checklist

Every pull request that touches a feature overlapping with upstream 4.4+ must
confirm:

- [ ] I did not view upstream 4.4+ or PE source while working on this change.
- [ ] The design is based on `docs/specs/<feature>.md`, which cites only public
      sources.
- [ ] No files, assets or text were copied from upstream 4.4+.

## If something slips

If BSL-licensed material is found in the repository, stop and tell the
maintainers. Remove it in a dedicated commit that names what was removed and
why. Re-implement the affected part with a different engineer, and record the
incident in `PROVENANCE.md`.

## Legal review

This policy is an engineering control, not legal advice. Have counsel review
it, the `NOTICE` file and `PROVENANCE.md` before the first commercial release.
