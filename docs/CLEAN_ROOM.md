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
