# Telemetra

Telemetra is an IoT platform for device connectivity, data processing, dashboards
and device management. It is based on ThingsBoard Community Edition 4.3.1.7 and
licensed under the Apache License 2.0.

The product name and brand settings live in `brand/brand.json`. To change them, edit
`brand/brand.json` and run `python3 brand/apply_brand.py`.

## Repository guide

| Path | What it is |
|---|---|
| `PROVENANCE.md` | Upstream baseline, licensing rationale and change log. Read this first. |
| `docs/README.md` | Feature status, specifications, implementation decisions and verification records. |
| `docs/CLEAN_ROOM.md` | Rules for building features that also exist in upstream 4.4+. Required reading for contributors. |
| `docs/phase-0.md` | Phase 0 plan, status and follow-ups. |
| `docs/connectivity.md` | Every outbound connection the platform makes by default. |
| `brand/` | Brand configuration and the script that applies it. |
| `NOTICE` | Attribution required by the Apache License. |

## Build

Requirements: JDK 17 or newer, Maven 3.9, Docker (for images and integration tests).

```bash
# Compile everything, skip tests and OS packages
mvn -T6 install -DskipTests -Dpkg.skip=true

# Fast unit tests (common modules, rule engine, transports)
mvn test -pl='!application,!dao,!ui-ngx,!msa/js-executor,!msa/web-ui' -T4
```

`TEST_FAST.md` lists the full test matrix.

## Run locally

```bash
cd docker
./docker-install-tb.sh --loadDemo
./docker-start-services.sh
```

Images come from `ghcr.io/crosswalk-data/telemetra` (set in `docker/.env`).

## Branches

- `product/main`: the product. Protected; changes go through pull requests.
- Tags `vX.Y.Z` trigger a release build that pushes Docker images.

## License

Apache License 2.0, see `LICENSE` and `NOTICE`. ThingsBoard is a trademark of
ThingsBoard, Inc. This project is not affiliated with ThingsBoard, Inc.
