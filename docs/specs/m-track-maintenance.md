# Spec: M-track, sensor-driven maintenance (CMMS layer)

| Item | Value |
|---|---|
| Spec author | AI agent (Claude Code, clean-room rules applied), 2026-10-29 |
| Implementer | <name; a different person where possible> |
| Reviewer | <name> |
| Date signed off | <YYYY-MM-DD> |
| Overlaps with | No ThingsBoard 4.4+ or PE feature. Overlaps with commercial CMMS products (MaintainX, Fiix, UpKeep, Limble, IBM Maximo, SAP PM) as described publicly |
| Product context | `docs/differentiation-plan.md`, `docs/enterprise-priorities.md` (C4, B2, B3, A3, P3, P5, D1, D3) |
| Jira | Epic CWTM-89; M1–M6 = CWTM-90 to CWTM-95; decisions spike CWTM-96 |

## Sources used

Only public material.

| Source | Link or description | Date read |
|---|---|---|
| MaintainX CMMS product page | https://www.getmaintainx.com/use-cases/cmms-software | 2026-10-29 |
| Telemetra roadmap | `docs/differentiation-plan.md`, `docs/enterprise-priorities.md` | 2026-10-29 |
| ThingsBoard 4.3 CE (our Apache 2.0 base) | Alarms (with assignee and comments), assets and relations, calculated fields, notification center, rule engine | 2026-10-29 |

## Customer problem

Industrial and utility customers run two systems that do not talk to each other:
an IoT or SCADA system that knows how equipment is *behaving*, and a CMMS that
knows what *work* is done on it. A technician sees an alarm on one screen, types a
work order into another, closes it from memory, and nobody can tell whether the
repair fixed anything.

Commercial CMMS products start from the work order and add sensors as an
afterthought. MaintainX's CMMS page describes condition-based maintenance as
"alerts from out-of-spec meter data", and its "Industrial Controls and IoT" and
"AI-Powered Maintenance" pages are headlines with no described capability.
Telemetra already owns the telemetry, the asset model, the alarms and the rule
engine. We start from the data.

Pilot: **GasCo** (`specs/a-track-overview.md`). A gas utility needs
regulator-station inspections, cathodic-protection readings and leak-survey
records that stand up to a regulator. The facts we need from them are listed
under Open questions.

## Positioning

**"Maintenance that starts from the sensor."** We do not build another general
CMMS to compete feature for feature. We build the maintenance layer that a CMMS
cannot: the data opens the work, verifies it, and measures it. Customers who
already run a CMMS keep it, and Telemetra drives it through connectors (M6).

Five things make this design ours:

1. **Alarm → work order, with evidence.** A work order raised by an alarm carries
   a frozen snapshot of the asset's telemetry before the fault.
2. **Verified fix.** A work order closes only when the data stays normal for a
   verification window. If the condition returns, it reopens as a failed repair.
3. **Runtime-based PM.** Usage triggers come from measured run hours, cycles and
   starts, not hand-entered meter readings.
4. **Live checklists.** Checklist reading fields pre-fill from live telemetry, and
   readings a technician types become telemetry too.
5. **Works offline and air-gapped**, including on Telemetra Edge at remote sites,
   with the same local-first AI as Track A.

## Behavior

### M1 Work orders

- A **work order** belongs to a tenant and targets one asset or device (optionally
  several). Fields: title, description, priority, type (corrective, preventive,
  inspection, request), status, assignee or team, due date, estimated and actual
  labour, parts used (free text plus quantity and unit cost), attachments
  (photos), comments, and a full status history.
- Status flow: `Requested → Open → In progress → On hold → Done → Verified`, plus
  `Cancelled`. `Verified` exists only when verification is configured (M4).
- **Alarm → work order rule:** an asset profile or rule chain can say "when alarm
  type X reaches severity Y, open a work order from template T". One open work
  order per asset, alarm type and template; repeats add an occurrence count to the
  open one instead of creating duplicates. Clearing the alarm does not close the
  work order.
- **Evidence snapshot:** at creation, the work order stores the selected telemetry
  keys for a configurable window before the alarm (default 24 hours, capped by
  tenant limits) and links the alarm. The snapshot is read-only.
- Work orders appear on the asset's page, in a tenant work-order list with
  filters, and in a calendar by assignee.
- Notifications use the existing notification center: assignment, due soon,
  overdue, status changes.
- Permissions follow P2 scoped access: a contractor role sees only work orders on
  assets in its scope.

### M2 Preventive maintenance and checklists

- A **PM schedule** attaches a work-order template to an asset, an asset profile or
  a group. Triggers, combinable with "whichever comes first":
  - calendar (every N days, weeks or months; fixed or floating from last done);
  - **runtime** (every N run hours, cycles or starts), counted from a telemetry
    key or a calculated field;
  - **condition** (a threshold or alarm, which is M1's rule).
- Work orders are generated a configurable lead time ahead. Skipped or late PMs
  count against PM compliance.
- **Checklists** are reusable templates of steps: check/pass-fail, text, number
  with unit and limits, photo, signature, and **live reading** (pre-filled from a
  telemetry key at the moment the step is opened; the technician confirms or
  overrides, and both values are kept).
- Numbers a technician enters are also written to the asset as telemetry (key
  prefix `insp_`), so manual readings chart next to sensor data.
- A failed step can open a follow-up corrective work order.

### M3 Technician app and work requests

- A mobile-first web app (installable as a PWA) for technicians: my work orders,
  checklists, photo capture, comments, and an asset page with live values.
- Works offline for assigned work orders and syncs when the connection returns.
  Conflicts keep both versions and flag the work order.
- **QR asset tags:** each asset gets a printable QR code. Scanning shows the
  asset's live status and, for users with the requester role, a short request
  form that creates a `Requested` work order. Requester and viewer accounts are
  free in every edition.
- Branding follows P1 white-labeling.
- The native D3 app reuses this flow later; it is not a prerequisite.

### M4 Verified fix and maintenance KPIs

- A work-order template can define a **verification rule**: telemetry keys and
  limits that must hold for a window after `Done` (for example, outlet pressure
  within range for 72 hours). The work order moves to `Verified` automatically,
  or reopens as **failed repair** if the alarm condition returns inside the window.
- **Downtime from data:** an asset profile can define a "running" condition. Down
  periods are measured from telemetry and linked to the work orders that overlap
  them.
- KPIs per asset, profile, site and technician: MTBF, MTTR, PM compliance,
  first-time fix rate (verified ÷ done), backlog, labour and parts cost, and
  downtime hours. They are defined in the B2 KPI builder when it exists, and as
  calculated fields with a starter dashboard until then.
- Scheduled e-mail of the maintenance dashboard uses P4.

### M5 Predictive work orders (needs B3 and A3)

- When B3 flags an anomaly or forecasts a limit crossing, it can **propose** a
  work order. The proposal goes through the A0 change-plan review: a person
  approves it, and AI keys can propose but never approve.
- The A3 assistant drafts the work order: the likely cause from the evidence
  snapshot and the asset's work-order history, and suggested checklist steps.
  Every draft is shown as a draft.
- MCP tools (A1) expose work orders read-only, plus "propose work order".

### M6 CMMS and ERP connectors

- Outbound sync for customers who keep their CMMS: Telemetra creates and updates
  work orders in the external system and reads back status, so verified fix (M4)
  still works. First targets are chosen with customers from IBM Maximo, SAP PM and
  the MaintainX public API.
- Parts cost and purchase orders stay in the customer's ERP, through the P3
  integration framework.

### Limits and errors

- Tenant limits: open work orders, evidence-snapshot size, attachment storage,
  and PM schedules per asset. Hitting a limit refuses the action with a message;
  it never stops telemetry or alarms.
- If the evidence snapshot cannot be read, the work order is still created and
  marked "snapshot unavailable".
- Deleting an asset archives its work orders; they are never hard-deleted while
  the audit log retention period applies.

## Our design

- **Where it lives:** a module in `telemetra-ext` (`maintenance`), gated by
  `EditionGate`. No core edits beyond the existing extension hook.
- **Data:** extension-owned tables for work orders, templates, checklists,
  checklist results, PM schedules, verification rules and connector state, all
  keyed by tenant ID and entity ID. Inspection numbers are also saved as
  ordinary telemetry.
- **Rule engine:** two rule nodes: *Create or update work order* (M1) and
  *Runtime counter* (M2), plus a sidecar timer for calendar PM and verification
  windows (or P5's scheduler once it exists).
- **APIs:** REST controllers in the extension package, described in OpenAPI so
  A1's generated read tools pick them up.
- **UI:** an Angular module under **Maintenance** in the Telemetra menu (work
  orders, calendar, PM schedules, checklists, KPIs), an asset-page tab, and the
  technician PWA. Copper Line (P0) styling.
- **Audit:** every status change and checklist result goes to the C3 part 2
  tamper-evident audit log when present.
- **Edge:** the module runs on Telemetra Edge (D1) with sync to the server, so
  remote sites keep working offline.

## Editions

| Capability | Community | Standard | Enterprise |
|---|---|---|---|
| M1 work orders, alarm → work order, evidence snapshot | ✓ | ✓ | ✓ |
| M2 calendar PM and checklists | ✓ | ✓ | ✓ |
| M2 runtime and condition PM, live readings | | ✓ | ✓ |
| M3 technician app, QR requests | | ✓ | ✓ |
| M4 verified fix, data-based downtime, KPIs | | ✓ | ✓ |
| M5 predictive work orders | | | ✓ |
| M6 CMMS and ERP connectors | | | ✓ |

This proposal needs confirming against `docs/pricing-strategy.md`. Pricing is
per asset, never per technician; requester and viewer accounts are free.

## Build order and estimates

| Step | Scope | Estimate | Depends on |
|---|---|---|---|
| M1 | Work orders, alarm → work order, evidence snapshot, list, asset tab, notifications | 5 weeks | Extension hook (CWTM-8), P2 for contractor scope |
| M2 | PM schedules (calendar, runtime), checklists, live readings, inspection telemetry | 4 weeks | M1; P5 or the sidecar timer |
| M3 | Technician PWA, offline, QR requests | 4 weeks | M1, M2; P1 for branding |
| M4 | Verified fix, data-based downtime, KPIs, starter dashboard | 3 weeks | M1; B2 optional |
| M5 | Predictive proposals, assistant drafts, MCP tools | 3 weeks | B3, A3, A0, A1 |
| M6 | First CMMS connector, ERP parts via P3 | 3 weeks per connector | M1, M4; P3 |

M1 and M2 ship inside the first C4 vertical pack (gas / GasCo, CWTM-15):
maintenance is what gives a pack a measurable return.

Roadmap effect: D3, the native mobile app, moves up from wave 4 if pilot
technicians need features a PWA cannot offer (background location, push on iOS
without a home-screen install).

## Exit criteria

On the GasCo pilot data:

- A low-pressure alarm on a regulator station opens one work order with a
  24-hour evidence snapshot, however many times the alarm repeats.
- A technician completes a regulator-station inspection checklist on a phone
  without connectivity. Live readings pre-fill, and the entered readings appear
  as telemetry after sync.
- A repair is marked `Verified` automatically after the verification window, and
  a repeat fault reopens it as a failed repair.
- MTBF, MTTR, PM compliance and first-time fix rate show on a dashboard without
  custom code.

## Out of scope

- Full inventory management, purchasing, vendor invoicing and procurement. These
  belong in the customer's ERP (M6 and P3).
- Resource planning beyond assignee calendars (shift rosters, skills matrices).
- Replacing an enterprise CMMS for customers who keep one. We drive it instead.
- Copying any CMMS vendor's terminology, layouts, text or images.

## Open questions

1. **GasCo:** which inspections are regulated, the required record format
   and retention period, and whether they already run a CMMS (which decides
   whether M6 comes before M3).
2. Edition split and pricing (see Editions).
3. PWA first, or the native D3 app first, for technicians.
4. The first M6 connector target.
5. Evidence-snapshot defaults: window, keys, and storage cap per tenant.

## Declarations

- [x] The spec author did not read ThingsBoard 4.4+ or PE source code.
- [x] Every source above is public, or is black-box use of a licensed instance.
- [x] No text, images or assets were copied from ThingsBoard 4.4+ or PE, or from
      any CMMS vendor.
