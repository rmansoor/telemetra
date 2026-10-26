# Extension hook: how a module plugs into the platform

The platform loads Telemetra's own modules and the optional closed-source
`telemetra-ext` jar through one hook with three parts: Java beans, SQL
migrations and UI features. A module never edits ThingsBoard files to plug
in. This is decision overview-4 in `docs/specs/a-track-decisions.md`.

Two kinds of module use the hook:

- **Community modules** live in this repository under `telemetra/<name>`
  (Maven `com.telemetra:telemetra-<name>`, Java package
  `com.telemetra.<name>`, Apache 2.0, header `license-header-telemetra.txt`).
  UI code goes in `ui-ngx/src/app/modules/telemetra/`.
- **`telemetra-ext` modules** live in the private repository, in package
  `com.telemetra.ext.<name>`. Their jar is either on the classpath or not.
  The platform works the same both ways; without it, everything paid stays
  off and Community keeps working.

## 1. Java beans

`ThingsboardServerApplication` imports
`com.telemetra.platform.TelemetraModulesConfiguration`, which runs a
component scan of `com.telemetra`. So:

- Any `@Component`, `@Service`, `@RestController` or `@Configuration` under
  `com.telemetra` is loaded into tb-core, just like platform beans.
- `telemetra-ext` needs nothing extra: its classes are under
  `com.telemetra.ext`, so dropping its jar on the classpath is enough.
- The controller test base (`AbstractControllerTest`) imports the same
  class, so platform integration tests see the module beans too.

To add a module:

1. Create `telemetra/<name>/pom.xml` with parent `com.telemetra:telemetra`
   and add `<module><name></module>` to `telemetra/pom.xml`.
2. Add the artifact to the root `pom.xml` `dependencyManagement` and to
   `application/pom.xml`.
3. Put the code under `com.telemetra.<name>`.

### Defaults that `telemetra-ext` can replace

A Community default that a paid module may replace goes in an
**auto-configuration**: a class annotated `@AutoConfiguration`, listed in
`src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`,
with its bean marked `@ConditionalOnMissingBean`. The scan skips
auto-configuration classes. Spring evaluates them after every scanned bean,
so the default backs off whenever `telemetra-ext` supplies its own bean. Do
not put `@ConditionalOnMissingBean` on scanned classes, because there the
result depends on scan order.

`EditionGate` works this way (`telemetra/edition`,
`EditionAutoConfiguration`).

### Edition checks

`com.telemetra.edition.EditionGate` reports the edition (`COMMUNITY`,
`STANDARD`, `ENTERPRISE`), the licence state (`NONE`, `VALID`, `LAPSED`) and
the set of paid capabilities that are on. Without `telemetra-ext` the
`CommunityEditionGate` is active: Community, no licence, no paid
capabilities. `telemetra-ext` ships its licensed gate as an ordinary bean.

To guard a paid feature, declare its capability once and check it before
storing anything:

```java
static final Capability AUTO_APPLY = Capability.of("changeplan.autoApply", Edition.STANDARD,
        "Auto-apply rules need Telemetra Standard or Enterprise");

editionGate.require(AUTO_APPLY); // throws EditionRequiredException
```

The platform's error handler (`ThingsboardErrorResponseHandler`) turns
`EditionRequiredException` into HTTP 403:

```json
{"status":403,"message":"Auto-apply rules need Telemetra Standard or Enterprise",
 "errorCode":"EDITION_REQUIRED","capability":"changeplan.autoApply",
 "requiredEdition":"STANDARD","timestamp":1761350400000}
```

This works whether or not the controller extends `BaseController`. Tests can
replace the gate with their own `EditionGate` bean (an edition stub).

## 2. SQL migrations

A module that needs tables ships its own SQL migrations. You never edit
ThingsBoard's `schema-entities.sql` or `schema_update.sql` for a module.

1. Put the files in `src/main/resources/telemetra/schema/<module>/`, named
   `V<version>__<description>.sql`, for example `V1__create_change_plan.sql`
   and `V2__add_plan_hash.sql`. Versions are whole numbers and are compared
   as numbers, so V10 runs after V2. They must be PostgreSQL.
2. Add a class that implements `com.telemetra.platform.schema.ModuleSchema`:
   ```java
   public class ChangePlanSchema implements ModuleSchema {
       public String getModule() { return "changeplan"; }
       public int getOrder() { return 100; }
   }
   ```
3. Register it in
   `src/main/resources/META-INF/services/com.telemetra.platform.schema.ModuleSchema`
   (one class name per line). This uses Java's `ServiceLoader` rather than a
   Spring bean because the installer does not start module beans.

When the migrations run:

- **Fresh install** (`install` script): after the platform's own tables.
- **Upgrade** (`upgrade` script): after the platform's schema upgrade.
- **Every start of tb-core**: any pending migrations run while the
  application context starts. This covers Telemetra patch releases and a
  `telemetra-ext` jar added to an existing install. To turn this off, set
  `telemetra.schema.migrate_on_startup=false`
  (`TELEMETRA_SCHEMA_MIGRATE_ON_STARTUP=false`). A bean that reads module
  tables while it initialises should declare
  `@DependsOn(ModuleSchemaStartupMigration.BEAN_NAME)`.

Rules:

- **Order:** lower `getOrder()` first, then module ID, then version. If a
  module uses another module's tables, give it a higher order. Community
  modules use 100–499; `telemetra-ext` modules use 500–899.
- **Once only:** every applied file is recorded in
  `telemetra_module_migration` (module, version, checksum, time) and never
  runs again. Running install, upgrade or startup again is harmless.
- **Atomic:** each file runs in one transaction together with its record.
  If it fails, nothing from that file stays and the run stops. So statements
  that cannot run in a transaction (for example
  `CREATE INDEX CONCURRENTLY`) are not supported.
- **Cluster-safe:** a PostgreSQL advisory lock makes sure that nodes
  starting together apply each file once.
- **Never edit a released file.** If a recorded file's checksum changes, the
  run stops with an error. Put the change in a new version instead. Line
  endings do not affect the checksum.
- **Removed modules are ignored:** if `telemetra-ext` is removed, its
  records and tables stay and nothing fails.
- If no module ships migrations, the database is not touched; the record
  table is not even created.

## 3. UI features

Telemetra UI features are lazily loaded Angular modules. Their code is only
downloaded when a user opens one of their pages.

1. Create the feature module in
   `ui-ngx/src/app/modules/telemetra/<feature>/`, with its own
   `RouterModule.forChild(...)` routes (`path: ''` for its main page). Set
   `data.auth` on those routes as platform pages do.
2. Add one entry to `telemetraCommunityFeatures` in
   `ui-ngx/src/app/modules/telemetra/telemetra-features.ts`:
   ```ts
   {
     id: 'change-plans',
     path: 'change-plans',                       // served at /change-plans
     loadChildren: () => import('./change-plans/change-plans.module').then(m => m.ChangePlansModule),
     menu: [{
       authorities: [Authority.TENANT_ADMIN],
       afterId: MenuId.audit_log,                // or parentId: MenuId.settings to nest it
       section: { id: 'telemetra_change_plans', name: 'telemetra.change-plans', type: 'link',
                  path: '/change-plans', icon: 'mdi:clipboard-check-outline' }
     }]
   }
   ```

That is all. `TelemetraRoutingModule`, which `HomePagesModule` imports,
turns each feature into a lazy route under the home layout, so the
platform's auth guard covers it. `MenuService` adds each menu entry for the
listed authorities, either after `afterId` or inside the `parentId` toggle
section. If that parent section is hidden for the user, the entry is hidden
too. Menu IDs should start with `telemetra_`, and the `name` is a
translation key, so add it to the locale files.

`telemetra-ext` features are listed in
`ui-ngx/src/app/modules/telemetra/ext/telemetra-ext-features.ts`. That file
is empty in the Apache build. The `telemetra-ext` UI build replaces it with
its own list in the same shape, using Angular `fileReplacements`, and needs
no other change to `ui-ngx`.

The Telemetra licence header applies to everything in
`ui-ngx/src/app/modules/telemetra/`.

## Where the hook touches ThingsBoard files

Each of these files carries the modification notice and is listed in
`MODIFICATIONS.md`:

| File | Change |
|---|---|
| `pom.xml` | `telemetra` module, dependency versions, licence header sets for `**/src/app/modules/telemetra/**` and `**/java/com/telemetra/**` |
| `application/pom.xml` | Depends on `telemetra-platform` and `telemetra-edition` |
| `ThingsboardServerApplication.java` | `@Import(TelemetraModulesConfiguration.class)` |
| `ThingsboardInstallApplication.java` | Scans `com.telemetra.platform.schema` (the migrator only) |
| `ThingsboardInstallService.java` | Runs module migrations on install and upgrade |
| `ThingsboardErrorResponseHandler.java` | `EditionRequiredException` → 403 `EDITION_REQUIRED` |
| `AbstractControllerTest.java` | Same import as the server, for integration tests |
| `ui-ngx/.../home-pages.module.ts` | Imports `TelemetraRoutingModule` |
| `ui-ngx/.../menu.service.ts` | Adds Telemetra menu entries |

`com.telemetra.hook.TelemetraEntryPointsTest` fails if an upstream merge
drops the hook from an entry point.
