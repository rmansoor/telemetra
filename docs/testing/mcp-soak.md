# Operate the Codex MCP session soak

Updated: 2026-12-10. Tracking: CWTM-112 under the CWTM-109 production gate.
This is a local CLI/file-store qualification, without a model turn or GUI.

## What the run proves

The default target is **72 continuous observed hours**, with a checkpoint every
five minutes. One Codex process remains alive; another fresh process loads the
same stored OAuth credentials at each checkpoint. The actual remote handler,
PostgreSQL grants/encrypted credentials and scoped platform API serve the calls.

Every checkpoint requires all four permitted tools, the exact two assigned
fixture devices, three hidden-device denials and a fresh-process scoped list.
The pilot's normal access-token lifetime and rotation/reuse mode are copied into
an isolated issuer. No provider/verifier clock is advanced. The disposable
issuer's online SSO maximum is one hour; offline consent and managed renewal
must carry the active session beyond that boundary. Offline maximum and grant
expiry are bounded to the requested duration plus one day. The existing native
fixture key and retained grant must be valid through the requested duration.

This tests an actively renewed offline session. It does not certify a 30-day
idle timeout, desktop/OS-keyring storage, another CLI version or production load.
Only a completed full-duration run with successful cleanup can report `passed=true`.

## Recorded result (2026-12-08)

The 72-hour run started 2026-12-05 **completed with `passed=true`**.

| Item | Value |
| --- | --- |
| Run | realm `telemetra-mcp-codex-f1d4c740`, Codex CLI 0.164.0, file store |
| Window | started 2026-12-05T23:22:32Z; stopped 2026-12-08T23:27:43Z |
| Continuous qualified time | 259,499 s (72.08 h), one segment, no resets |
| Checkpoints | 866 of 866 passed (sequence 1–866, no gaps); each with four permitted tools, three hidden-device denials and a fresh-process scoped read |
| Renewals | 865 managed refreshes, all forwarded with provider status 200; access-token lifetime 240 s; offline token confirmed |
| Final token shape | issuer, audience, client, subject, grant, version and device scope all matched |
| Cleanup | grant revoked, realm deleted, isolated credentials removed, retained grant unchanged |
| Worker source | SHA-256 `23c4fe94…312c01f`, identical to `codex-soak-worker.mjs` on telemetra-ext `main` (last changed in `adcfbf1`) |

Evidence (ignored, owner-only, kept outside Git):
`telemetra-ext/target/live/codex-soak-report.json` (copy:
`telemetra-mcp-codex-f1d4c740-soak-report.json`), `codex-soak-checkpoints.jsonl`
and `codex-soak.log`. This qualifies MCP-SO01, MCP-SO02 and MCP-SO06 for the
CLI/file-store case only. It does not certify desktop/OS-keyring storage, a
30-day idle timeout, other client versions or production load; those remain
under CWTM-117, CWTM-118 and the CWTM-109 gate.

The earlier November 1 run was interrupted after about 45 minutes and stays
unqualified (`passed=null`); it is superseded by this run.

## Prerequisites

Keep the local PostgreSQL/Keycloak containers, isolated Telemetra backend and
HTTPS API bridge on 19444 running. Use the retained owner-only fixture files and
Node 22.19+ (validated with repository Node 22.22.2), with Codex on PATH. Ports
19547 (loopback issuer/resource gateway) and 19548 (exact OAuth callback) must be
free. No public listener, global trust change or global Codex setting is added.

The machine and services must remain available. Sleep, a host restart or service
loss can interrupt qualification. The runner does not change power settings or
install a system scheduler. It survives the launching terminal/session closing
through a detached local process; a host restart requires explicit resume.

## Commands

Run from the platform checkout:

```sh
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-soak.mjs start --hours 72 --interval-seconds 300
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-soak.mjs status
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-soak.mjs pause
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-soak.mjs resume
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-soak.mjs stop
```

`start` refuses to overwrite a live run or one with retained resources.
`pause` closes the worker and clients but keeps its disposable realm/grant and
private credential directory. `resume` uses that exact saved OAuth state without
a fresh login, reconciles durable checkpoint counters and starts a new continuous
qualification segment. It cannot extend expired grants or hide invalid refresh
credentials by logging in again. `stop` revokes the grant, deletes the realm and
removes the private credentials; it can also clean up an already stopped worker.
The controller checks the worker's command and random identity before signaling
its PID. Confirm pause/stop with `status`; a sent signal is not completion.

## Reports and interruption handling

Ignored files under `telemetra-ext/target/live/`:

- `codex-soak-report.json`: atomic, flushed current summary; status, worker
  identity, version/source digest, heartbeat, counters, expected completion and
  cleanup. `passed=null` while work is pending.
- `codex-soak-checkpoints.jsonl`: append-only flushed events and scoped checkpoint
  summaries. Each entry identifies its realm. Resume reconciles completed records
  and can remove only an incomplete final record; corruption elsewhere fails.
- `codex-soak.log`: safe lifecycle/checkpoint diagnostics, without token contents
  or telemetry. Logs remain owner-only.
- `telemetra-mcp-codex-*-soak-report.json`: completed/stopped fixture reports.
- `codex-soak-*` directories: isolated owner-only Codex configuration/OAuth files,
  retained during pause and deleted on completion/stop. Treat these as secrets.

A heartbeat is saved every 15 seconds. `status` marks a dead worker as interrupted
and a live worker with an old heartbeat as unresponsive. A restart resets the
continuous counter. A checkpoint gap longer than its interval plus 60 seconds,
a backward clock jump or a wall-clock/monotonic discrepancy also resets the
counter. A failed scoped check interrupts the run and preserves its state for
investigation/resume. Downtime does not earn qualified time; expected completion
moves accordingly. Successful earlier checkpoints remain in the journal.

If fixtures expire or credentials cannot refresh, stop/clean up and investigate;
do not label the run passed. A subsequent new run has a separate realm and report.
Do not delete a live credential directory or manually replace a refresh token.
Jira stays pending during the run; reading/updating the final Jira result requires
a later review of the report, not an assumed automatic notification.

## Smoke validation

```sh
ui-ngx/target/node/node telemetra-ext/mcp-server/tools/codex-soak.mjs start --smoke --hours 0.01 --interval-seconds 15
```

Smoke mode uses a short target and 12-second access tokens. Its result is
`smokePassed=true`, `passed=false`; it can never certify a multi-day run. A
completion/cleanup smoke, pause/resume/stop smoke and intentionally truncated
journal-tail recovery were exercised before the 72-hour run was launched.
