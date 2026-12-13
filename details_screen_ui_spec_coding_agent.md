# Details Screen — Android UI Implementation Specification

**Target Screen:** Details (Progress, Pace, Calorie Average & Rolling Averages)  
**Reference HTML:** `screens/details/Details.html`  
**Platform:** Android (Mobile, `390dp` baseline width, edge-to-edge dark mode, no bottom navigation bar)

---

## 1. Design Philosophy & Information Architecture

- **Screen Type:** Task Flow / Detail view opened from the Home screen. Uses a contextual header (back button + `"Details"` title) and **omits** the bottom navigation bar.
- **Consolidation Strategy:** Replaces 6 verbose text-heavy cards with **4 scannable cards** ordered by human decision priority:
  1. **Goal & Pace** (Leads with progress, pace status, start-to-now delta, target date, and short-term projections).
  2. **Calorie average** (Explains the *why* behind the current weight rate using a 2-column intake vs. target-delta layout).
  3. **Trend weight** (Merges current trend weight with 7-day and 30-day change pills).
  4. **Averages** (Clean 3-column rolling summary table for 7d / 14d / 30d).
- **Progressive Disclosure:** Long methodology footnotes (e.g., how trend lines or skipped days are calculated) are removed from card bodies and surfaced on tap via `(i)` info icon buttons (tooltip or modal bottom sheet).

---

## 2. Color Tokens

| Token Name | Hex | Role & Usage |
| :--- | :--- | :--- |
| `abyss` | `#060D1A` | Root screen background |
| `ocean-surface` | `#0D192B` | Calorie average, Trend weight, and Averages cards; Back button; Goal sub-tiles; Progress bar track |
| `ocean-elevated` | `#13233C` | Goal & Pace hero card background; 30d delta pill background |
| `ocean-border` | `#1E3557` | `1dp` hairline borders, card dividers, and table header divider |
| `ice-text` | `#F0F6FF` | Primary numerals, screen title, sub-tile values, table values, `0.6 kg done` label |
| `mist-text` | `#93AECA` | Secondary labels, dates, table headers, `info` icons, `11.2 kg left` label |
| `sky-accent` | `#38BDF8` | Card header icons & titles (`Goal & Pace`, `Calorie average`, `Trend weight`, `Averages`), Goal progress bar fill, 7d delta pill text |
| `cyan-soft` | `#163459` | Background for positive/neutral trend pills (`7d: -0.4 kg`) |
| `rose-accent` | `#FB7185` | Off-pace status text (`Off pace · +0.03 kg/wk`), over-target calorie delta (`+2,710 kcal`) |
| `rose-soft` | `#3B1526` | Background for the `Off pace` status pill |

---

## 3. Typography & Number Formatting

### Font Families
- **Headline / Numerals:** `Space Grotesk` (Weights: `500`, `600`, `700`)
- **Body / UI Labels:** `Inter` (Weights: `400`, `500`, `600`)
- **Icons:** Google `Material Symbols Outlined` (`1em` optical size, `FILL` `0`).

### Type Scale
| Token | Font | Size | Line Height | Tracking | Weight | Usage |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `display-hero` | Space Grotesk | `36sp` (`2.25rem`) | `1.05` | `-0.03em` | `700` | `96.2 kg` (Trend weight) |
| `metric-md` | Space Grotesk | `24sp` (`1.5rem`) | `1.15` | `-0.02em` | `600` | `Lose · 85.0 kg`, `2,494 kcal`, `+2,710 kcal` |
| `title-lg` | Space Grotesk | `22sp` (`1.375rem`) | `1.20` | `-0.02em` | `600` | `Details` header title, `arrow_back` icon |
| `label-md` | Inter / Space Grotesk | `14sp` (`0.875rem`) | `1.35` | `0` | `500` | Card titles, sub-tile values (`96.8 → 96.2 kg`, `25 May 2027`), Averages table rows |
| `label-sm` | Inter | `12sp` (`0.75rem`) | `1.30` | `0` | `500` | Status pills, dates, progress labels, projection footer, table column headers |

### Critical Number Rule
- Apply **`tabular-nums`** (`fontFeatureSettings = "tnum"` in Jetpack Compose) to **all** weights, calories, percentages, dates, and table cells so columns align cleanly.
- Format calorie values above 999 with thousand-separators (e.g., `2,494 kcal`, `+2,710 kcal`, `2,616 kcal`).

---

## 4. Layout & Spacing

- **Screen Padding:** `20dp` horizontal (`px-5`), `24dp` top (`pt-6`), `40dp` bottom (`pb-10`).
- **Vertical Rhythm:** `16dp` (`gap-4`) between cards.
- **Corner Radii:**
  - Cards: `24dp` (`rounded-3xl`)
  - Back Button & Nested Goal Sub-Tiles: `16dp` (`rounded-2xl`)
  - Status Pills & Progress Bar: `9999dp` (`rounded-full`)

---

## 5. Component-by-Component Specification

### A. Contextual Header
- **Layout:** Horizontal row (`items-center`, `gap: 12dp`), `padding-bottom: 16dp`.
- **Back Button:** `44x44dp` (`w-11 h-11`), `rounded-2xl`, `ocean-surface` background, `1dp` `ocean-border`, `arrow_back` icon in `ice-text` (hover/active `sky-accent`).
- **Title:** `Details` (`title-lg`, `ice-text`).

### B. Card 1 — Goal & Pace
- **Container:** `ocean-elevated` (`#13233C`) background, `1dp` `ocean-border`, `rounded-3xl`, `padding: 20dp`, vertical gap `16dp`.
- **Row 1 (Header):**
  - Left: `flag` icon (`14dp`) + `Goal & Pace` (`label-md`, `sky-accent`).
  - Right: Status pill `Off pace · +0.03 kg/wk` (`rose-soft` background, `rose-accent` text, `rounded-full`, `padding: 4dp 10dp`, `label-sm`, `tabular-nums`) + `info` icon button (`14dp`, `mist-text`).
- **Row 2 (Goal Summary):**
  - Left: `Lose · 85.0 kg` (`metric-md`, `ice-text`, `tabular-nums`).
  - Right: `Since 11 Dec 2026` (`label-sm`, `mist-text`).
- **Row 3 (Goal Progress Bar):**
  - Top labels (`justify-between`): `0.6 kg done` (`label-sm`, `ice-text`, `tabular-nums`) on left; `11.2 kg left` (`label-sm`, `mist-text`, `tabular-nums`) on right.
  - Track: Full width, `8dp` height (`h-2`), `rounded-full`, `ocean-surface` (`#0D192B`).
  - Fill: `sky-accent` (`#38BDF8`), `rounded-full`, width proportional to `done / totalToLose` (minimum visible width when `done > 0`).
- **Row 4 (2-Column Sub-Tiles):**
  - `grid-cols-2`, `gap: 12dp`.
  - Each tile: `ocean-surface` background, `1dp` `ocean-border`, `rounded-2xl`, `padding: 12dp`, vertical gap `2dp`.
  - Tile 1: Label `Started → Now` (`label-sm`, `mist-text`) / Value `96.8 → 96.2 kg` (`label-md`, `Space Grotesk`, `ice-text`, `tabular-nums`).
  - Tile 2: Label `Planned Target` (`label-sm`, `mist-text`) / Value `25 May 2027` (`label-md`, `Space Grotesk`, `ice-text`, `tabular-nums`).
- **Row 5 (Divider Footer — Projections):**
  - Top border: `1dp` `ocean-border`, `padding-top: 12dp`, `justify-between`, `items-center`.
  - Left: `Projection` (`label-sm`, `mist-text`).
  - Right: `2w: 96.2 · 4w: 96.3 · 12w: 96.5 kg` (`label-sm`, `ice-text`, `tabular-nums`).

### C. Card 2 — Calorie Average
- **Container:** `ocean-surface` (`#0D192B`) background, `1dp` `ocean-border`, `rounded-3xl`, `padding: 20dp`, vertical gap `16dp`.
- **Row 1 (Header):**
  - Left: `local_fire_department` icon (`14dp`) + `Calorie average` (`label-md`, `sky-accent`).
  - Right: `14 logged days` (`label-sm`, `mist-text`, `tabular-nums`) + `info` icon button (`14dp`, `mist-text`).
- **Row 2 (2-Column Comparison Grid):**
  - `grid-cols-2`, `gap: 16dp`.
  - Column 1 (Actual Average):
    - Value: `2,494 kcal` (`metric-md`, `ice-text`, `tabular-nums`).
    - Subtext: `Incl. today (prev. 2,593)` (`label-sm`, `mist-text`, `tabular-nums`).
  - Column 2 (Target Variance):
    - Value: `+2,710 kcal` (`metric-md`, `rose-accent`, `tabular-nums`).
    - Subtext: `Over target (since 30 Nov)` (`label-sm`, `mist-text`).

### D. Card 3 — Trend Weight
- **Container:** `ocean-surface` (`#0D192B`) background, `1dp` `ocean-border`, `rounded-3xl`, `padding: 20dp`, vertical gap `16dp`.
- **Row 1 (Header):**
  - Left: `monitor_weight` icon (`14dp`) + `Trend weight` (`label-md`, `sky-accent`).
  - Right: `28 Nov – 13 Dec (14d)` (`label-sm`, `mist-text`, `tabular-nums`).
- **Row 2 (Hero Metric + Stacked Delta Pills):**
  - Left: `96.2 kg` (`display-hero`, `ice-text`, `tabular-nums`).
  - Right (`flex-col items-end gap-1.5`):
    - Pill 1 (7-day delta): `trending_down` icon + `7d: -0.4 kg` (`cyan-soft` background, `sky-accent` text, `rounded-full`, `padding: 4dp 10dp`, `label-sm`, `tabular-nums`).
    - Pill 2 (30-day delta): `trending_up` icon + `30d: +0.1 kg` (`ocean-elevated` background, `1dp` `ocean-border`, `mist-text` text, `rounded-full`, `padding: 4dp 10dp`, `label-sm`, `tabular-nums`).

### E. Card 4 — Averages Table
- **Container:** `ocean-surface` (`#0D192B`) background, `1dp` `ocean-border`, `rounded-3xl`, `padding: 20dp`, vertical gap `12dp`.
- **Row 1 (Header):**
  - Left: `calendar_today` icon (`14dp`) + `Averages` (`label-md`, `sky-accent`).
  - Right: `info` icon button (`14dp`, `mist-text`).
- **Table Header (`grid-cols-3`, `gap: 8dp`, `padding-bottom: 8dp`, `border-bottom: 1dp ocean-border`):**
  - Col 1: `Window` (`label-sm`, `mist-text`, left-aligned).
  - Col 2: `Weight` (`label-sm`, `mist-text`, right-aligned).
  - Col 3: `Calories` (`label-sm`, `mist-text`, right-aligned).
- **Table Rows (`gap: 10dp` vertical between rows, `grid-cols-3`, `items-center`):**
  - Col 1: `Last 7d` / `Last 14d` / `Last 30d` (`label-md`, `Inter`, `ice-text`, `tabular-nums`, left-aligned).
  - Col 2: `96.5 kg` / `96.5 kg` / `95.9 kg` (`label-md`, `Space Grotesk`, `ice-text`, `tabular-nums`, right-aligned).
  - Col 3: `2,616 kcal` / `2,593 kcal` / `2,593 kcal` (`label-md`, `Space Grotesk`, `ice-text`, `tabular-nums`, right-aligned).

---

## 6. Dynamic States & Methodology Info Sheets

1. **Goal Pace Status Pill:**
   - **Off pace** (gaining when goal is Lose, or losing when goal is Gain): `rose-soft` (`#3B1526`) background + `rose-accent` (`#FB7185`) text.
   - **On pace** (moving toward goal): `cyan-soft` (`#163459`) background + `sky-accent` (`#38BDF8`) text.
2. **Calorie Variance Color:**
   - **Over target** (on Lose goal): `rose-accent` (`#FB7185`), prefixed with `+`.
   - **Under / On target** (on Lose goal): `sky-accent` (`#38BDF8`), prefixed with `-`.
3. **Info `(i)` Bottom Sheets / Tooltips:**
   - **Goal & Pace `(i)`:** *"Projections draw a straight line from your latest trend weight. Short windows react to daily fluctuations and can produce extreme estimates."*
   - **Calorie average `(i)`:** *"Calculated across logged days only; days without an entry are skipped. The previous figure excludes today's partial log."*
   - **Averages `(i)`:** *"Days without an entry are skipped, and calorie averages exclude today. If fewer days are logged than the window size, the average uses available days."*
4. **Android Edge-to-Edge & Accessibility:**
   - Apply `WindowInsets.statusBars` padding above the Contextual Header and `WindowInsets.navigationBars` padding at the bottom of the scroll container.
   - Give the Back button and all three `(i)` info buttons a `48x48dp` minimum touch target and descriptive `contentDescription` labels (`"Back"`, `"About goal projections"`, `"About calorie average"`, `"About rolling averages"`).
