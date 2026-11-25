# Ask questions about your devices with Telemetra MCP

Updated: 2026-11-01. This guide covers the read-only pilot. Local connections and
the dedicated Keycloak HTTPS pilot have been verified with Codex CLI 0.164.0.
Public production rollout and desktop-app certification are still pending.

## What you can do

Connect an approved AI client to your Telemetra account to find devices, inspect
device details, read the latest telemetry and retrieve a bounded history window.
Your existing Telemetra permissions apply to every request. Restricted operators
see their assigned device groups; customer users see their own customer's
devices; tenant administrators see their tenant's devices.

The connection supports four read tools. It cannot change devices, send commands,
edit permissions, manage alarms or dashboards, or run arbitrary queries.

## Before you connect

Ask your administrator for your connection method, server address, approved client
and account. For a remote connection, the administrator must configure your
identity binding and propose an MCP grant; you must approve that grant through
the current operator-assisted workflow. Signing into Keycloak alone does not
create a Telemetra grant or device access. There is no end-user grant-management
screen in this pilot.

Use an AI client and model provider approved by your organization: device data
returned to that client can become part of the conversation. Keep passwords,
tokens and API keys out of chat messages and shared configuration files.

## Connect with Codex CLI to the local HTTPS pilot

These commands are for the retained development fixture on the same computer.
Your administrator must first start the platform, database, Keycloak and MCP
services and register the exact Codex callback. A fresh checkout does not include
the private fixture accounts, certificates or grants.

From the Telemetra platform directory:

```sh
cd telemetra-ext/mcp-server
tools/codex-local.sh mcp login telemetra --scopes openid,offline_access,telemetra:devices:read,telemetra:telemetry:read
tools/codex-local.sh
```

The `telemetra` MCP entry must already exist. Its local server URL is
`https://127.0.0.1:19443/api/mcp`, its registered client ID is
`telemetra-mcp-local`, and its callback is
`http://127.0.0.1:19446/callback`. The launcher trusts only the fixture CA for
that Codex process. It does not install browser trust or disable TLS checks.

In the browser, confirm the expected Keycloak service and sign in as your own MCP
user. Review and approve the requested read scopes. `offline_access` permits
client renewal after the browser session ends; approve it only under your
organization's session policy. Return to the terminal when login succeeds.
Use `/mcp` inside Codex to check that Telemetra and its four tools are available.

If the browser reports an untrusted development certificate, have your
administrator explain and resolve the certificate setup before proceeding.
For CLI 0.164.0, avoid an extra `oauth_resource` override: server discovery
already supplies the resource and duplicate values caused login rejection.

For an administrator-provided HTTPS deployment with trusted certificates, the
general registration command is below. Placeholders must be replaced with the
approved deployment's values; this does not deploy a server or approve a grant.

```sh
codex mcp add telemetra --url https://YOUR-MCP-HOST/api/mcp --oauth-client-id YOUR-REGISTERED-CLIENT-ID
```

The administrator must register the exact callback displayed by your client.
This general setup follows [official Codex MCP documentation](https://learn.chatgpt.com/docs/extend/mcp).
The local pilot remains the verified deployment; desktop clients need a separate
compatibility check.

## Connect through a local stdio client

Your administrator supplies the separate MCP package and a native API key for
your Telemetra user. Install its pinned dependencies with `npm ci --ignore-scripts`
using Node 22.19 or later. Configure your client's stdio entry with an absolute
Node path, an absolute path to `mcp-server/src/server.mjs`, and these private
environment values:

| Setting | Value |
| --- | --- |
| `TELEMETRA_MCP_ENABLED` | `true` |
| `TELEMETRA_URL` | Your administrator's HTTPS Telemetra origin |
| `TELEMETRA_API_KEY` | Your raw native user API key, without the `ApiKey` prefix |

Supply the secret through your client's private environment mechanism. Supply
exactly one credential: an API key or `TELEMETRA_ACCESS_TOKEN`. Reconnect after
replacing an expired credential; stdio does not automatically renew tokens.
See the package README for the client-agnostic JSON configuration example.

## Try your first questions

1. Ask: **“List the Telemetra devices I can access.”** Expect device names and
   IDs within your scope. Ask for another page when more results are available.
2. Ask: **“Show details for Pump North from that list.”** Use the returned ID
   when names are ambiguous.
3. Ask: **“Read the latest temperature for that device. Include the measurement
   timestamp and say if it is missing.”** Use telemetry keys provided by your
   administrator; key discovery is not a tool in this pilot.
4. Ask: **“Show temperature readings for the last hour, up to 50 points. State
   the timezone, exact start/end times, and whether the result may be incomplete.”**

The AI client translates your questions into tool calls. Check the device ID,
key and timestamps in its answer. A latest reading may be old; retrieval time
does not mean the device just reported. Ask for source timestamps when comparing
readings. No returned data means no data was found, not a zero reading.

## Available tools and limits

| Tool | Arguments and behavior |
| --- | --- |
| `telemetra_list_devices` | Optional `page` (starts at 0), `pageSize` (1–100, default 25), `search` (up to 200 characters). Returns a scoped page and total. |
| `telemetra_get_device` | `deviceId` from the list. Returns ID, name, label and type. |
| `telemetra_get_latest_telemetry` | `deviceId`, `keys` (1–8 distinct known keys). Returns timestamped values and missing-key information. |
| `telemetra_get_telemetry_history` | `deviceId`, `keys`, `startTs` and `endTs` (integer Unix milliseconds), optional `limitPerKey` (1–100, default 50). Window at most 24 hours; at most 500 requested points across all keys. |

History contains raw points in ascending time order. Reaching a per-key limit
means additional points may exist; ask for a narrower interval. Large text or
JSON readings may be visibly truncated. The service does not automatically
export the full history or calculate aggregates. A denied hidden-device request
does not reveal whether that device exists.

## Sign out, remove access or change accounts

Run `tools/codex-local.sh mcp logout telemetra` for the local pilot, or
`codex mcp logout telemetra` for a normal trusted deployment. Start a new client
session after signing into another account. Removing the MCP entry disables that
client's connection; it does not revoke a server grant.

For immediate server-side denial of subsequent calls, ask the administrator to
revoke your MCP grant. Revocation is permanent; reconnecting requires a newly
approved grant. Keycloak logout stops refresh, but an already-issued access
token can remain valid until expiry unless the grant is also revoked. Native
client logout removes saved credentials and does not invalidate copies held by
other clients. Offline provider sessions have their own cleanup policy.

When renewing credentials, clients must save the newest refresh token and avoid
using one refresh token concurrently. With strict provider rotation, an old-token
retry can invalidate the client session, and a lost successful reply can leave
the client needing fresh login. Actual Codex CLI 0.164.0 processes sharing a file-based credential store were
observed renewing serially, with scoped reads continuing under both the pilot
and strict rotation policies. Under the pilot policy, the same process recovered
after injected request loss or a lost reply. Under strict rotation, losing a
successful reply required a fresh OAuth login; restarting alone did not recover.
The CLI macOS keyring flow has since passed separate controlled-fixture checks;
desktop GUI and other OS stores still need qualification. A 72-hour CLI session
soak is being tracked separately; it remains pending until its real duration
and cleanup pass. Administrators can use the [soak status guide](../testing/mcp-soak.md).

## Troubleshooting

| Symptom | What to do |
| --- | --- |
| Telemetra tools absent | Check `/mcp`, the configured server, running services and launch environment. The local CA launcher must start the CLI process being used. |
| `AUTHENTICATION_REQUIRED` or login fails | Sign in again; for stdio replace the private credential and reconnect. Ask your administrator to inspect grant expiry/revocation. |
| Refresh fails with `invalid_scope` | Administrator must enable optional `offline_access` for the registered pilot client; then obtain fresh consent using the full login command above. |
| Repeated refresh errors after a connection drop or overlapping client sessions | Close extra sessions and sign in again. Ask support to check the provider rotation policy. A successful rotation whose reply was lost can require fresh login. |
| `ACCESS_DENIED` | Ask the administrator to check the approved grant, read scopes and current platform account. |
| `DEVICE_UNAVAILABLE` | List accessible devices again and use a returned ID. Assignment changes apply to subsequent calls. |
| Empty device list | Your current account may have no assigned devices. Reconnecting does not add permissions. |
| `INVALID_ARGUMENTS` | Check IDs, keys, time range and point limits. |
| `RATE_LIMITED` or `BUSY` | Reduce request frequency/concurrency and retry later. |
| `RESULT_TOO_LARGE` | Request fewer devices, keys or history points. |
| `UPSTREAM_UNAVAILABLE` | Ask support to check platform availability; retry later. |

For support, provide client/version, time and timezone, tool name, safe error
code and correlation ID when available. Share device IDs only through an
approved support channel. Never include passwords, API keys, token files or
unredacted debug logs.

For explicitly enabled remote deployments, see [audit information and support](mcp-audit.md).

Administrator references: [grant workflow](../specs/mcp-grant-storage.md),
[Keycloak setup](../specs/mcp-keycloak-integration.md),
[verified behavior and remaining checks](../verification/mcp-keycloak.md).

## Hosted connection availability

Use only the HTTPS MCP URL supplied by your administrator and the registered
client login flow above. Deployment packaging has passed private checks; this
does not mean a public endpoint is available. If the server is unavailable, retry
later and send support the time, client version and safe correlation ID. Only an
administrator can restore dependency readiness; reconnecting cannot add access.
Administrator install and upgrade steps: [HTTPS runtime guide](../testing/mcp-production.md).

## Credential maintenance and recovery

An administrator can rotate storage encryption keys while preserving your existing
approved permissions. Rotation does not grant access to additional devices.
Replacing your native platform API key changes the grant version; follow the
administrator’s sign-in instructions if your existing token stops working. During
backup recovery the service may remain unavailable until permission and revocation
checks finish. Never send a native key or encryption key to support or an AI client.

## Desktop and keyring compatibility

Codex CLI 0.164.0 on macOS 26.5 passed an isolated OS-keyring exercise with
synthetic data: login, saved-session reuse, renewal, concurrent processes and
recovery after a dropped refresh request. This is complementary CLI evidence.
Desktop GUI support remains unverified; use the [owner checklist](../testing/mcp-desktop-keyring.md)
before relying on a particular desktop build. Record the app's version separately
from the CLI version.

For an approved CLI profile, `mcp_oauth_credentials_store = "keyring"` selects
the explicit keyring policy; `auto` is not evidence that keyring storage was used.
If secure storage fails, ask the administrator to check OS permissions and the
client launch context. Do not disable TLS or change storage policy merely to hide
a failure. A running desktop app may use a different trust/launch environment
from the CLI. After a lost successful refresh reply under strict rotation, fresh
OAuth sign-in may still be needed; the new pre-delivery loss check does not change
that recovery rule. Never share credential-store files or Keychain contents.
