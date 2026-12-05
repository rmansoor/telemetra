# Security Policy

## Reporting a vulnerability

Report security issues privately to the repository maintainers. Until a
dedicated security address exists, contact the owner of this repository
directly. Don't open issues for security problems.

Include:

- Steps to reproduce, with logs or screenshots if you have them.
- The affected version or commit.
- The impact you observed or expect.

We acknowledge reports within 3 business days and keep you updated until the
issue is fixed.

## Supported versions

Only the latest release on `product/main` receives security fixes. The proposed
patch process, response targets and support window for the 4.3 base line are in
[docs/security-patch-process.md](docs/security-patch-process.md).

## How we track vulnerabilities

- Every push and pull request runs a dependency and container scan
  (`.github/workflows/telemetra-security.yml`).
- Every build publishes a CycloneDX SBOM as a workflow artifact.
- Dependabot opens update pull requests weekly for Maven, npm, Docker and
  GitHub Actions dependencies.
