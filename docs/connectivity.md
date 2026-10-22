# Outbound connections

Every place where the platform contacts a third-party service by default, and
what we did about it in Phase 0. Customers' security teams will ask for this
list, so keep it current.

| Feature | Default target | When it connects | Sends | Phase 0 status |
|---|---|---|---|---|
| Community Grant enrollment | `license.thingsboard.io` | Admin-started flow | Instance report; could download and run a signed binary | **Removed** |
| Update checker | `updates.thingsboard.io` | Hourly, automatic | Random instance id, platform, version | **Off by default.** Set `UPDATES_ENABLED=true` and `UPDATES_BASE_URL` to use our own update server. |
| UI help pages | `raw.githubusercontent.com/thingsboard/thingsboard-ui-help` (`UI_HELP_BASE_URL`) | When a user opens a help panel | Nothing beyond the HTTP request | Kept. Public Apache-licensed content. Replace with our own docs in Phase 1. |
| Documentation links | `https://thingsboard.io/docs/...` (`brand.docsBaseUrl`) | When a user clicks a help link | Nothing beyond the HTTP request | Kept until our docs site exists. Change `docsBaseUrl` in `brand/brand.json`. |
| Gateway dashboard sync | `github.com/thingsboard/gateway-management-extensions-dist` (`TB_GATEWAY_DASHBOARD_SYNC_*`) | Periodic git fetch | Nothing beyond the git request | Kept. Public content. Mirror it to our own repository in Phase 1. |
| IoT Hub marketplace | `iot-hub.thingsboard.io` (`IOT_HUB_BASE_URL`) | When a user opens IoT Hub | Browser requests to the hub | Kept. Its content upsells ThingsBoard PE. Replace or hide in Phase 2. |
| Mobile app QR / store links | `demo.thingsboard.io`, ThingsBoard Live store listings (`TB_MOBILE_APP_*`) | When a user opens the mobile QR widget | Nothing | Kept. Points at the vendor's app. Replace when we ship our own app. |
| Email images | `media.thingsboard.io` | When a recipient opens an API-usage email | Recipient's mail client fetches images | Kept. Inline or self-host the images in Phase 1. |
| Map tiles | OpenStreetMap, ArcGIS, CARTO | When a map widget renders | Tile requests | Kept. Standard map providers. |
| Docker base image | `thingsboard/openjdk25` on Docker Hub | At image build time | n/a | Kept. Replace with an image we build from `eclipse-temurin` in Phase 1. |
| Maven artifacts | `repo.thingsboard.io` and `org.thingsboard.*` on Maven Central (TBEL, langchain4j fork) | At build time | n/a | Kept. Mirror to our own artifact repository in Phase 1 so builds don't depend on the vendor. |
