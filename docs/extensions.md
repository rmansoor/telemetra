# Optional commercial extensions

The Apache platform builds without commercial extension source or jars.
Commercial implementation belongs in a separately versioned checkout.
The initial local checkout is `telemetra-ext/`, excluded from this repository.
It has its own README, provenance record, backend tests and UI lifecycle checks.
Do not commit that implementation into the platform repository.

## Frontend integration contract

- `APPLICATION_BRANDING` in `ui-ngx/src/app/core/extensions/branding.ts`
  supplies an observable containing optional name, image and navigation colors.
  Its default emits no overrides. Values affect only authenticated Home chrome.
- `EXTENSION_MENU` optionally supplies settings menu entries for the current
  authenticated principal. Its default supplies none.
- The `@telemetra/extensions` alias resolves first to the ignored generated
  entry point, then to `core/extensions/no-extensions.ts`. That module exports
  `extensionProviders` and `extensionRoutes`; both are empty by default.
- `CoreModule` registers optional providers; admin routing registers optional
  routes; `MenuService` adds optional entries under Settings. Existing route
  authorization remains in effect. The backend independently enforces access.
- `HomeComponent` consumes the branding stream and scopes color changes to
  the header and navigation. `LogoComponent` accepts an accessible label and
  contains wide/tall images within its existing bounds.
- `TitleService` uses the same branding stream for the browser title, including
  immediate fallback on logout. Literal extension page titles are supported.

The extension's `tools/integrate_ui.py --platform /path/to/telemetra` stages
sources into `ui-ngx/src/generated/telemetra-ext/`. Run it after each extension
UI change. `--disable` removes only marked integration output, restoring the
fallback module. Verify both enabled and disabled builds when changing hooks.

## Backend integration

No backend core hook is required for tenant branding. The extension jar uses
Spring Boot auto-configuration discovery, existing authenticated principals,
the existing tenant-scoped administration settings service and the audit log.
Only core/monolith processes load it. Install the jar in the server's configured
`LOADER_PATH` extension directory and ship the UI built with matching sources.

The first feature's contract and acceptance checks are in
[specs/tenant-branding.md](specs/tenant-branding.md). Custom-domain routing and
pre-login branding need separate designs before being enabled.
