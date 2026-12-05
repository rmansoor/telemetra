# MCP audit information and support

Updated: 2026-11-01. Durable audit is an explicitly configured remote-server
capability. It is locally verified and awaiting review; it is not enabled in the
running pilot/soak by this change.

## What is recorded

When enabled, the service records when a request was received/dispatched and
when an executed tool completed. Records contain generated request/correlation
IDs, server time, verified account/tenant/grant identifiers, the tool name,
result category, HTTP status and duration. An unauthenticated request does not
acquire an identity from unverified token claims.

This audit store excludes your question, tool arguments, device IDs/names,
telemetry keys/readings, passwords, API keys, tokens and raw headers/URLs.
Your AI client's own conversation/history policy is separate.

## If a request fails

Provide the safe error code, time/timezone and request/correlation ID when
available to your administrator through the approved support channel. Remote
responses expose `X-MCP-Request-Id`; tool errors also carry a correlation ID.
Do not send tokens, private configuration or telemetry logs to explain the error.

`AUDIT_UNAVAILABLE` or HTTP 503 can mean the required audit record could not be
stored. Successful tool data is withheld in that case. Retry later or ask your
administrator to restore audit storage. Reconnecting does not bypass this rule.

## Availability and limits

There is no end-user audit screen or self-service export. An authenticated
tenant administrator can use the locally verified [support lookup workflow](../testing/mcp-audit-operations.md)
to find attributable records within their tenant. Other tenants and unattributed
records are excluded. This operator feature is awaiting review/production rollout.

Retention has no default duration. Administrators need an approved policy and
separate maintenance credentials, then preview and explicitly confirm each
bounded deletion batch. A deletion cannot remove data from all backups by itself.
No customer retention duration or compliance certification is promised.
A dispatch record means an HTTP response was selected; it does not prove your
client received it. Some requests rejected by SDK validation have request records
without an executed-tool record.
