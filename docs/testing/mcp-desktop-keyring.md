# MCP desktop and OS-keyring qualification

2026-11-25. CWTM-117 remains In Progress. This guide distinguishes observed CLI
keyring checks from desktop GUI evidence. Desktop support is not certified.

## Evidence rules and prerequisites

Record the exact app version/build from the application's own version display,
OS/architecture, CLI version if used, configured credential store, trust mechanism,
resource URL/registered client, callback and test time. Label each result as direct
GUI observation, owner-operated/owner-reported, CLI app-server, or controlled fixture.
One surface passing does not establish another. Record outcomes and counts only;
never publish tokens, credentials, Keychain contents or telemetry in evidence.

Computer Use denied this session access to `com.openai.codex` with:
“Computer Use is not allowed to use the app 'com.openai.codex' for safety reasons.”
Consequently an owner must operate the desktop app. Do not use shell automation,
app internals or another screen-capture path to bypass that restriction. An owner
version/result is reported evidence until separately observed through an allowed
surface. Do not infer the desktop version from the installed CLI binary.

Before the desktop test, the administrator must provide a fresh isolated QA
resource and provider, approved restricted user/grant, two expected devices, a
known hidden-device test ID and bounded synthetic telemetry. Verify that native
credentials, provider session, grant and certificates remain valid for the entire
exercise. The November 1 retained harness is not a ready fixture and its soak is
unqualified. Do not reissue/rebind old grants merely to make a desktop test pass.

Use an administrator-approved HTTPS endpoint trusted by the desktop process.
CLI `CODEX_CA_CERTIFICATE` evidence does not prove a running desktop process
inherited that variable or trusts the same CA. Never disable TLS validation. If a
browser shows a certificate interstitial, stop and have the owner/administrator
resolve trust; the agent cannot bypass the warning. Record the actual trust setup.

## Owner-operated desktop checklist

| Case | Owner action | Required evidence |
| --- | --- | --- |
| DK01 | Record exact app/build, OS, selected store and trust; configure only the isolated approved resource/client | Configuration reviewed; no production credentials added |
| DK02 | Start the app's normal OAuth authentication, sign in as the approved restricted test user and review consent | Login completes in GUI; exact callback/client/scopes; no shared admin/native key pasted into client |
| DK03 | Inspect the available tool catalog and call list, device details, latest temperature and bounded history for an allowed device | Exactly four curated tools; listing has exactly the two expected device IDs; all allowed calls succeed |
| DK04 | Request hidden-device details, latest and bounded history | Three DEVICE_UNAVAILABLE results; no hidden content or telemetry |
| DK05 | Keep the process open through actual token renewal, repeat DK03/DK04 | Provider refresh receipt/time plus successful scope checks; no fresh login |
| DK06 | Quit/reopen the desktop app through its normal UI and repeat DK03/DK04 | Saved keyring state reused; no unexpected JSON fallback or silent account switch |
| DK07 | Run two authorized processes with the same store through renewal | Both retain scope; record actual refresh serialization/failure behavior |
| DK08 | Administrator injects an isolated token-endpoint request loss; owner retries and restarts if necessary | Safe failure, recovery behavior and unchanged scope recorded; no global network changes |
| DK09 | Administrator tests a lost successful rotation reply separately | Explicit recovery result; strict rotation may require fresh OAuth login; restart alone must not be assumed sufficient |
| DK10 | Log out only the isolated test server, verify fresh-process denial, remove disposable setup | Logout/fixture cleanup confirmed without touching saved user servers |

Suggested bounded history input uses `keys: ["temperature"]`, a start/end window
under 24 hours and `limitPerKey: 10`. The administrator supplies real fixture IDs
privately. Do not run hidden-device checks against arbitrary real customer IDs.
The user guide describes the four tool names and ordinary inputs.

The owner should return: exact app/build, OS, store/trust, case IDs attempted,
timestamps, pass/fail and safe error codes. Use “not tested” for skipped cases.
A successful CLI `codex mcp login` does not count as GUI DK02. An owner-reported
screenshot or statement does not turn CLI app-server tests into direct GUI evidence.

## CLI/keyring fixture reproduction

From the platform checkout, on macOS with Codex CLI installed:

```sh
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-keyring-qa.mjs --run
```

The runner creates a random server name/resource, private temporary CODEX_HOME,
fresh private CA and a controlled local OAuth/API fixture. It uses explicit
`mcp_oauth_credentials_store = "keyring"`, a registered public client, PKCE and
strict single-use refresh tokens. It calls the actual CLI app-server without a
model, leaves the user's desktop/global Codex config unchanged, and checks absence
of `.credentials.json`. Saved credential reuse is tested in fresh CLI processes.
It logs out the random server through supported Codex CLI and removes fixtures.
The report is ignored at `telemetra-ext/target/live/codex-keyring-report.json`.

A sandboxed secure-storage failure is not proof the OS keyring is unusable on the
host. This session required an explicitly approved run outside the sandbox.
If macOS shows an unexpected access prompt, leave it for the owner; never change
Keychain ACLs, dump credentials or grant broad access automatically. Do not change
the store to `file` just to count a keyring test as passed. Report any fallback.

This controlled issuer is not real Keycloak or GUI consent evidence. The fixture
has short-lived access tokens and synthetic device data; it does not qualify idle
expiry, multi-day sessions, desktop concurrency, Windows/Linux keyrings, cloud
clients, OS lock/unlock or lost-successful-refresh-reply recovery. Earlier real
Keycloak/CLI-file results remain separately documented.

Sources: [official MCP setup](https://developers.openai.com/codex/mcp/),
[versioned OAuth implementation](https://github.com/openai/codex/blob/rust-v0.164.0/codex-rs/rmcp-client/src/oauth.rs)
and [store resolution](https://github.com/openai/codex/blob/rust-v0.164.0/codex-rs/rmcp-client/src/oauth/resolved_store.rs).
