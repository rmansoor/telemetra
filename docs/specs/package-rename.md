# Spec: Linux package and service rename

| Item | Value |
|---|---|
| Spec author | Claude Code session, for the Telemetra product owner |
| Implementer | Same session |
| Reviewer | Product owner (pull request review) |
| Date signed off | Pending review |
| Overlaps with | None. This renames our own packaging; there is no ThingsBoard 4.4+ or PE feature involved |

## Sources used

| Source | Link or description | Date read |
|---|---|---|
| Telemetra repository | `packaging/java`, `msa/tb-node`, `msa/tb`, `docker/` at v0.1.0 | 2026-12-05 |

## Customer problem

The Linux package, systemd service, OS user and install folders were still named
`thingsboard`. Enterprise IT teams see these names immediately (package lists,
`systemctl`, file systems, process lists), and they contradict the trademark
separation. Renaming is cheapest now, before customer installations exist.

## Behavior

| Item | Before | After |
|---|---|---|
| Debian/RPM package | `thingsboard` | `telemetra` |
| Package file | `thingsboard.deb`, `thingsboard.rpm` | `telemetra.deb`, `telemetra.rpm` |
| systemd unit | `thingsboard.service` | `telemetra.service` |
| OS user and group | `thingsboard` | `telemetra` |
| Install folder | `/usr/share/thingsboard` | `/usr/share/telemetra` |
| Log folder and files | `/var/log/thingsboard/thingsboard.log` | `/var/log/telemetra/telemetra.log` |
| Config link | `/etc/thingsboard/conf` | `/etc/telemetra/conf` |
| Environment file | `thingsboard.conf` | `telemetra.conf` |
| Executable jar | `thingsboard.jar`, `thingsboard-<version>-boot.jar` | `telemetra.jar`, `telemetra-<version>-boot.jar` |
| Windows service | `thingsboard.exe` | `telemetra.exe` |
| Package maintainer | build machine user | `Telemetra` |

Docker images keep their names (`tb-node` and the others). Inside the images, the
paths and user change as above, and `docker/tb-node/conf/telemetra.conf` replaces
`thingsboard.conf`. Compose files mount logs at `/var/log/telemetra`.

## Our design

The package name and user come from the Maven properties `pkg.name` (application,
`msa/tb-node`, `msa/tb`) and `pkg.user` (root POM). Scripts and Dockerfiles already
use these properties, so most paths follow automatically. Remaining hard-coded
paths in Docker scripts, logback files and compose files were updated.

Kept unchanged on purpose:

- **Server config `thingsboard.yml`.** The server loads it through
  `spring.config.name=thingsboard`. The Gradle packaging now names it explicitly
  instead of deriving it from `pkg.name`.
- **Database name `thingsboard`** and default Valkey passwords in compose files.
  Changing them breaks existing data volumes and needs its own migration.
- Java packages, class names and `tb-*` image names.

## Upgrade notes

This is a breaking change for deployments created from v0.1.0:

- **Package installs:** install `telemetra` alongside, copy settings from
  `/usr/share/thingsboard/conf` into `/usr/share/telemetra/conf`, then remove
  `thingsboard`. The data folder and database are unchanged.
- **All-in-one `tb` image with embedded PostgreSQL:** the embedded database was
  initialized by the `thingsboard` role. Upgrading an existing data volume in place
  is not supported; export and re-import, or keep running v0.1.0.
- **Compose deployments:** rename `docker/tb-node/conf/thingsboard.conf` to
  `telemetra.conf` if you customized it. Log paths move to `/var/log/telemetra`.

## Out of scope

Database name, Valkey defaults, Java package names, image names, and an automatic
in-place migration of existing package installs.

## Declarations

- [x] The spec author did not read ThingsBoard 4.4+ or PE source code.
- [x] Every source above is public, or is black-box use of a licensed instance.
- [x] No text, images or assets were copied from ThingsBoard 4.4+ or PE.
