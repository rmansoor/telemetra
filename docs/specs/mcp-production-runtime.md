# Deployable MCP HTTPS runtime

2026-11-24. CWTM-115; final release gate CWTM-109 remains open.

## Deployment boundary

Provide an explicitly enabled standalone Node HTTPS runtime and container package.
The configured public resource is an exact HTTPS `/api/mcp` URL, with one pinned
HTTPS issuer/JWKS and an HTTPS platform API origin. TLS is required for inbound
traffic, provider/platform fetches and both grant/audit database connections.
Require durable audit and approved encrypted grant storage. No startup migrations.
No development bridge, loopback DB TLS exception or global TLS bypass is allowed.

The service terminates TLS itself. A reverse proxy must re-encrypt to it and
preserve the configured canonical Host; it must remove forwarded/identity headers.
This first deployment mode rejects Forwarded/X-Forwarded-* and proxy identity
headers rather than trusting forwarded scheme/host/client identity. Only exact
configured browser Origins are allowed; native clients can omit Origin.

Bind loopback by default; explicit bind address permits an isolated container
network. Serve only MCP/resource metadata and exact `/health/live`, `/health/ready`
GETs. Reject hostile Host/Origin/proxy headers before health/auth/body processing.
Health responses contain fixed state only, no credentials, identifiers or failure
causes. Readiness periodically probes DB privileges/write path (rolled back),
issuer keys and TLS-validated platform reachability; it gates data dispatch and
becomes unavailable during shutdown. Liveness reports process state separately.

Validate cert/key matching, certificate time and configured hostname before bind.
Read secrets only from an owner-controlled mounted JSON file, not CLI values or
image layers. Explicit trust bundles can extend TLS verification for private CAs;
never disable verification. Bounded payload/header/request/DB/probe/shutdown limits
and safe error logging are required. No public production deployment is implied.

## Verification

Unit and real HTTPS wire tests: invalid/default-off config, expired/wrong-host or
untrusted certificates, required dependencies/audit, proxy/Host/Origin abuse,
route allowlist, health state transitions, payload budgets and graceful shutdown.
Private production-shaped validation must use fresh disposable TLS and schema
fixtures, not the retained November 1 harness. Document container build/runtime
restrictions, installation, explicit migration, upgrades, trust renewal, readiness,
disable and shutdown. CWTM-116/118/119/120 own production secrets/roles,
load/recovery, full rollback and final release acceptance respectively.

Operator steps: [guide](../testing/mcp-production.md). Verified results: [evidence](../verification/mcp-production.md).
