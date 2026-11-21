# Yalla Nel3ab: design system

The look grew out of the desktop app and the project deck: a dark "night pitch" navy, a field green, and warm off-white paper. It should feel sporty, confident and local, like a Beirut rooftop pitch at 9 p.m.: not a corporate SaaS page and not a neon gaming site.

This direction was chosen from the app's existing brand. It was not compared with real websites, because the UXKIN library is not connected.

## Color

| Token | Light | Dark | Role |
|---|---|---|---|
| `--ink` | `#13212E` | `#E8EEE9` | Headings and main text |
| `--text` | `#3F4B5A` | `#B9C7C0` | Body text |
| `--muted` | `#5E6B78` | `#8FA19A` | Captions, metadata |
| `--bg` | `#F5F6F1` | `#0E1822` | Page background |
| `--surface` | `#FBFBF8` | `#152331` | Cards, screenshots frame |
| `--surface-2` | `#E8EEE5` | `#1B2D3D` | Alternate section background |
| `--border` | `#D5DDD2` | `#2A3E50` | Dividers, card borders |
| `--primary` | `#1F7A45` | `#5BE08C` | Buttons, links, key numbers |
| `--primary-hover` | `#16613A` | `#7DEBA6` | Hover on primary |
| `--on-primary` | `#FBFBF8` | `#0E1822` | Text on primary buttons |
| `--night` | `#13212E` | `#0A131B` | The dark "pitch" band (hero, CTA) |
| `--mint` | `#5BE08C` | `#5BE08C` | Accent on dark bands only (never on light backgrounds) |
| `--warning` | `#F0B44C` | `#F0B44C` | Badges such as "full" or "pending" |
| `--error` | `#B42318` | `#F97066` | Errors |

Contrast: `--text` on `--bg` is 8.2:1, `--primary` on `--bg` is 4.9:1, white on `--primary` is 5.2:1, `--mint` on `--night` is 9.7:1. Dark mode follows `prefers-color-scheme`.

## Typography

- **Space Grotesk** (headings, numbers, buttons), weights 500 and 700
- **Inter** (body), weights 400 and 600
- Scale (size / line height): 14/20 caption · 16/26 body · 18/28 lead · 22/30 h4 · 28/36 h3 · 40/46 h2 · 56/60 h1 mobile · 76/78 h1 desktop
- Body lines at most 68 characters (`max-width: 68ch`)
- Eyebrows: 13px Space Grotesk 700, uppercase, letter-spacing 0.12em, in `--primary` (or `--mint` on night bands)

## Spacing

- 4-based scale: 4, 8, 12, 16, 24, 32, 48, 64, 96, 128
- Section padding: 96px desktop, 64px mobile
- Content width 1180px; text column 680px; side gutter 24px mobile, 40px desktop

## Shape and depth

- Radius: 6px (inputs, badges), 12px (buttons, small cards), 20px (large cards, screenshot frames), full (pills)
- One shadow: `0 18px 40px -18px rgba(19,33,46,.35)`, only for app screenshots
- Pitch lines: thin 1px white lines at 12% opacity on night bands, as a nod to field markings

## Components

- **Primary button**: `--primary` background, `--on-primary` text, 12px radius, 14px 22px padding, Space Grotesk 600; hover `--primary-hover`; focus ring 3px `--mint` with a 2px offset; disabled 45% opacity
- **Secondary button**: transparent, 1.5px border in `--ink` (or white on night), same size
- **Quiet button / link**: `--primary` text, underline on hover
- **Badge**: pill, 12px, 600, the same colors as the app's status badges (open = green, full/pending = amber, cancelled = red)
- **Card**: `--surface`, 1px `--border`, 20px radius, 32px padding
- **Navigation**: logo left, three anchor links, one primary button; it becomes a menu button under 760px
- **Footer**: night band, logo, course credit, links

## Imagery and icons

- Real screenshots of the app only, in a surface frame with the single shadow; no stock photos, no AI images
- Icons: Lucide style (1.75px stroke, rounded joins), inline SVG, 24px
- Sports are named in words, never as emoji
