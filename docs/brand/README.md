# Telemetra brand: Copper Line

Chosen on 2026-10-25 from three directions (Field Instrument, Control Room,
Copper Line). The reference screen is
[`copper-line-mockup.html`](copper-line-mockup.html): a gas network overview
with sample data, in the design canvas's component format (open it in the
canvas, or read it as HTML).

**Idea:** utility infrastructure, made warm. Copper from pipes and wiring,
slate from steel, generous white space. Navigation runs across the top so
dashboards get the full width.

**Why it differs from ThingsBoard:** ThingsBoard uses Material indigo with a
deep-orange accent, Roboto, and a left side menu. Copper Line changes the
palette, the typefaces, the navigation position and the component shapes,
while keeping ThingsBoard's entities, menu names and workflows so customers
can migrate.

## Colors (light theme)

| Token | Hex | Use |
|---|---|---|
| Chalk | `#FBFAF8` | Page background |
| Surface | `#FFFFFF` | Cards, panels, navigation bar |
| Line | `#E7E2DA` | Borders and dividers |
| Ink | `#1C1B1A` | Main text |
| Muted | `#6B655D` | Secondary text (5.5:1 on Chalk) |
| Copper | `#A9481F` | Brand and primary action |
| Copper tint | `#FFF7F2` | Background of change plans and highlights |
| Slate | `#34506F` | Data series and secondary action |
| Normal | `#2E7D4F` | Healthy state |
| Warning | `#8A4B00` on `#FDF1DC` | Warning badges |
| Alarm | `#B42318` on `#FCE9E7` | Critical badges and alarm marks |

A dark theme is still to be designed, from the same hues.

## Typography

| Role | Typeface |
|---|---|
| Headings, KPI numbers | Space Grotesk 500–700 |
| Interface and body text | Inter 400–600 |
| Readings, IDs, diffs | Space Mono 400–700 |

All three are under the SIL Open Font License and are self-hosted in the
product (no calls to Google Fonts from customer installs).

## Shapes

- Cards: 6 px corners, 1 px Line border, no shadow.
- Buttons and search fields: fully rounded (pill), 44 px tall.
- Badges: pill, tinted background with a darker text color.
- Logo mark: a copper circle with a white valve-like cross and ring.
