# MCP HTTPS runtime: operator guide

2026-11-25. CWTM-115 implementation; CWTM-109 release approval remains open.

## Prepare

The verified target is a Linux Node 22 container on Docker Desktop, with PostgreSQL
17 over verified TLS. Other hosts, orchestration platforms and client versions need
qualification. This package does not create DNS, ingress, certificates or accounts.
Use the existing approved grant/consent workflow and registered OAuth client.

Copy `telemetra-ext/mcp-server/deploy/config.example.json` to a private directory
outside the checkout. Replace every placeholder: exact HTTPS resource ending in
`/api/mcp`, issuer, same-origin JWKS, registered client IDs, platform origin,
explicit token profile, grant/audit database identities and encrypted-grant keyring.
Set grants.keyringFile to a separate private keyring JSON file. Each key is
base64 encoding of 32 random bytes; preserve old decrypt keys during rotation. Use a certificate chain whose leaf SAN matches the resource hostname and
a matching private key. Database certificates must match their configured hostname.
Database URLs cannot contain query parameters; SSL verification is mandatory.

Mount the directory read-only at `/run/secrets/mcp`. Compose runs UID/GID 1000;
provision directory traversal and file ownership for that identity. Use mode 0700
on the directory and 0600/0400 on config/private key (0440 with controlled group
read is also accepted). Never put credentials in image layers, CLI arguments or
source control. Optional `tls.outboundCaFile` and `tls.databaseCaFile` extend the
built-in roots; the outbound bundle must also trust the service certificate for
its healthcheck. Certificate renewal requires a controlled restart.

## Build and migrate explicitly

From the platform checkout:

```sh
docker build --target production -t telemetra-mcp:review telemetra-ext/mcp-server
docker build --target maintenance -t telemetra-mcp-maintenance:review telemetra-ext/mcp-server
```

Review and record immutable image digests in your own registry before deployment.
The Dockerfile pins the Node base digest and installs the exact npm lockfile.
The serving image contains no migration entrypoint. Neither image starts a schema
migration implicitly. Prepare a separate private migration config with approved
migration identities, then run the maintenance image once:

```sh
docker run --rm --read-only --cap-drop ALL --security-opt no-new-privileges:true \
  --mount type=bind,source=/absolute/private/migration-secrets,target=/run/secrets/mcp,readonly \
  -e TELEMETRA_MCP_ENABLED=true \
  -e TELEMETRA_MCP_CONFIG_FILE=/run/secrets/mcp/config.json \
  telemetra-mcp-maintenance:review
```

Use migration credentials only for this operation. Runtime grant access and audit
INSERT credentials must be separate from schema administration. Apply the reviewed production role policy after migrations and provision separate
logins as described in the [storage security runbook](mcp-storage-security.md).
The QA owner account is not a production role template. Do not point fixture QA at retained databases.

## Start and route

Set `TELEMETRA_MCP_IMAGE` to the reviewed image digest and
`TELEMETRA_MCP_SECRETS_DIR` to the absolute runtime secret directory, then:

```sh
docker compose -f telemetra-ext/mcp-server/deploy/compose.yaml config --quiet
docker compose -f telemetra-ext/mcp-server/deploy/compose.yaml up -d
```

The template binds only host loopback port 19449 to container 8443. Keep bindHost
`0.0.0.0` inside this isolated container; native startup defaults to loopback.
Native entrypoint is `node src/production-server.mjs` with the same two environment
variables. Startup is disabled without explicit enablement and valid private config.

An approved reverse proxy must verify TLS to this service, preserve its configured
canonical Host (including a nondefault port), and strip Forwarded, X-Forwarded-*,
X-Real-IP and identity headers. The service rejects them. Do not use an HTTP bridge.
Only exact `/api/mcp`, its protected-resource metadata route and `/health/live`,
`/health/ready` are exposed; query strings and extra paths are rejected. Configure
exact HTTPS browser Origins when needed; native clients may omit Origin.

## Observe, upgrade and stop

Health routes accept GET with the canonical Host and return only fixed status.
Liveness indicates the process; readiness verifies grant schema, rolled-back audit
write, issuer keys, certificate lifetime and platform reachability. A missing or
stale successful probe blocks data dispatch. Audit write failure suppresses tool
data. Do not put tokens or response bodies into health monitors/logs.

Before an upgrade, record image/config versions and approved backup/recovery
instructions, run explicit compatible migrations with the maintenance identity,
then recreate the service and verify readiness plus a scoped client read. Keep old
encryption keys needed for stored grants. Full rollback/recovery rehearsal remains
CWTM-119; do not assume schema changes can be undone by swapping an image.

SIGTERM removes readiness, drains requests and bounds forced cancellation (default
10 seconds); Compose allows 30 seconds for termination and dependency closure.
`docker compose -f telemetra-ext/mcp-server/deploy/compose.yaml stop` stops it.
Remove explicit enablement to prevent restart. No public rollout is authorized by
these commands or by passing private QA.

## Reproduce private checks

```sh
ui-ngx/target/node/node --test telemetra-ext/mcp-server/test/*.test.mjs
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/production-qa.mjs --run
```

Build both QA tags expected by the runner first: `telemetra-mcp:cwtm-115-qa` and
`telemetra-mcp-maintenance:cwtm-115-qa`. The runner creates fresh private CA,
controlled TLS issuer/backend and disposable TLS PostgreSQL, then removes them.
It requires Docker Desktop host.docker.internal. The safe ignored report is
`telemetra-ext/target/live/mcp-production-report.json`.
