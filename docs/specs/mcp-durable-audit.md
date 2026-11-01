# Durable MCP request and tool audit

2026-11-01. Implementation story CWTM-113; retention/support CWTM-114;
production roles CWTM-116; final release gate CWTM-109. Coordinates with the wider
CWTM-22 compliance work; this does not claim platform-wide compliance.

## User and operator behavior

An explicitly configured remote MCP runtime persists redacted request and tool
metadata to a separate PostgreSQL audit schema. A server-generated request ID
connects request receipt/dispatch with executed-tool completion. An audit storage
failure prevents serving data: receipt must persist before request processing;
tool completion must persist before returning successful tool data. The caller
gets a safe AUDIT_UNAVAILABLE result/503 and can provide the request/correlation
ID to support. Local stderr diagnostics alone remain non-durable.

## Data and trust boundary

Store only generated event/request/correlation UUIDs, server time, event kind,
verified tenant/user/grant UUIDs, fixed tool/outcome categories, HTTP status and
duration. Never store tokens, credentials/references, IdP subject, raw URL/headers,
query parameters, device IDs/names, telemetry keys/values, tool arguments, prompts,
stack traces or raw database/provider/API errors. The repository rejects unknown
fields and malformed values. Anonymous/rejected requests have no inferred tenant
or user; only a successfully verified current grant supplies identity.

Events: request_received, request_dispatched, tool_completed. Dispatch records
HTTP status selection, not client receipt or completed stream transmission. Tool
completion is independently awaited, including errors/budget denials that reach
the executor. SDK validation failures may have request records without a tool
record; unsupported/incomplete network traffic outside the handler belongs to
proxy/deployment monitoring. This is a bounded application audit slice.

## Configuration and storage

Default behavior stays unchanged; durable audit is explicit through a supplied
repository. Schema migration is a separate command, not application startup.
Use separate `telemetra_mcp_audit` schema; QA uses only a randomly named audit
schema. No migration or restart of the running soak. Immutable event updates are
rejected. Production runtime should have INSERT only, with migration and retention
maintenance roles separate; role provisioning/certification is CWTM-116.
Concurrency and DB timeouts bound append attempts; failures are safe and contain
no raw DB detail. No unbounded queue, fire-and-forget write or wider read retry.

## Acceptance and follow-on work

Verify persisted request/tool correlation, denied requests, trusted identity,
strict redaction, pre-processing and completion audit failure, safe errors and
cleanup with both SDK tests and an independent real PostgreSQL schema. Ensure
existing 33 regressions pass and the live soak remains healthy.

CWTM-114 now implements locally verified authenticated tenant-scoped lookup,
bounded filters/pagination and explicit preview/confirmed retention. See
[audit operations](mcp-audit-operations.md) and its pending review. No arbitrary retention period,
tenant-visible audit UI, compliance certification, tamper-proof administrator
storage, SIEM integration or production role hardening is implied by CWTM-113.

## Sources and ownership

Original extension implementation using existing platform authorization/REST
contracts; no new core hook or upstream/PE code. Async context follows the
[Node AsyncLocalStorage contract](https://nodejs.org/api/async_context.html).
Storage privilege boundaries follow [PostgreSQL privileges](https://www.postgresql.org/docs/current/ddl-priv.html).
Local tests use repository Node 22.22.2 and the retained development PostgreSQL;
production topology and roles require their own evidence.
