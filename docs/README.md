# Feature documentation

This folder records what we are building, the decisions we make, what has been
verified, and what remains open. Update it as work happens, not only at release.

| Feature | State | Design | Evidence |
| --- | --- | --- | --- |
| Tenant branding: authenticated workspace | Implemented and verified in an isolated local instance; not released to production | [Specification](specs/tenant-branding.md) | [Verification](verification/tenant-branding.md) |
| Tenant-branded login pages | In progress; design recorded before implementation | [Specification](specs/tenant-login-branding.md) | Verification pending |
| Custom domains and branded emails | Planned; no implementation | Follow-on scope in the branding specifications | None |

The [decision log](decisions/feature-decisions.md) records accepted choices,
their reasoning, alternatives and consequences. The [enterprise roadmap](enterprise-roadmap.md)
provides the wider context; [extension integration](extensions.md) lists core hooks.

## Working convention

1. Before coding, create/update `specs/<feature>.md` with source/provenance,
   user behavior, scope, API/data model, acceptance checks and open questions.
2. Record consequential decisions in `decisions/feature-decisions.md` when
   made. Distinguish accepted decisions from proposals. If a choice changes,
   mark the old entry superseded and link the replacement rather than erasing it.
3. Keep the specification and this status table aligned with the implementation.
4. Record observed checks, environment, failures, fixes and limitations in
   `verification/<feature>.md`. Distinguish unit, simulated-runtime, real-API
   and actual-browser evidence. Do not treat compilation as end-to-end proof.
5. Keep passwords, tokens and local databases out of tracked documentation.
   Link to ignored local artifacts where appropriate and state that those
   artifacts are not available in a fresh checkout.

Commercial source stays in the separate extension repository. The platform's
`docs/` remains the central feature and decision record, even when a feature's
implementation and tests live elsewhere. Follow [the clean-room policy](CLEAN_ROOM.md)
for overlapping features and update `PROVENANCE.md` when adding core hooks.
