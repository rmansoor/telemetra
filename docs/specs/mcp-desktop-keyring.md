# Desktop and OS-keyring MCP acceptance

2026-11-25. CWTM-117 / CWTM-109.

Qualify each exact desktop build, OS, credential store and trust configuration
separately. Require real GUI login, exact four-tool/restricted-device acceptance,
hidden details/latest/history denial, renewal, restart, concurrent clients and
network recovery using the actual store. Preserve authorization identity and
report unsupported cases. No certification is inferred from CLI/file-store tests.

Computer Use app/security restrictions take precedence over automation convenience.
Owner-operated steps must be labelled owner-reported. CLI app-server tests with
explicit OS-keyring storage can supply complementary evidence, never a GUI pass.
Fresh local controlled OAuth/API fixtures must be distinguished from real provider,
platform and native-account checks. No retained soak or shared credential changes.

[Checklist and recovery](../testing/mcp-desktop-keyring.md) ·
[Recorded evidence](../verification/mcp-desktop-keyring.md).
