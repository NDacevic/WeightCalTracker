# Deep Ocean Telemetry Tactile — Android UI Implementation Specification

**Target Screen:** Home (Weight & Calorie Tracker)  
**Reference HTML:** `screens/deep-ocean-telemetry-tactile/DeepOceanTelemetryTactile.html`  
**Platform:** Android (Mobile, `390dp` baseline width, edge-to-edge dark mode)

---

## 1. Design Philosophy & Visual Direction

- **Theme Polarity:** Dark mode using deep abyssal navy tones (never pure `#000000` black, which causes light text halation on OLED displays).
- **Elevation Strategy:** Stepped tonal navy surfaces (`#060D1A` → `#0D192B` → `#13233C`) paired with `1dp` hairline borders (`#1E3557`) instead of heavy drop shadows. Only floating overlays (Snackbar and Bottom Navigation dock) use elevation shadows.
- **Hierarchy:** One vibrant Cobalt Blue hero card (`#1D4ED8`) anchors daily calorie intake at the top, followed by calmer dark-navy Weight and Goal cards below.
- **Data Scannability:** Every card uses a consistent three-zone vertical structure:
  1. **Header Row:** Small icon + section label on the left; contextual badge or average on the right.
  2. **Primary Metric Row:** Oversized `tabular-nums` value on the left; inline visualization or status readout on the right.
  3. **Divider Footer:** `1dp` horizontal divider separating secondary actions or status metadata below.

---

## 2. Color Tokens

| Token Name | Hex | Role & Usage |
| :--- | :--- | :--- |
| `abyss` | `#060D1A` | Root screen background |
| `ocean-surface` | `#0D192B` | Weight card, Settings button, Floating Bottom Nav dock |
| `ocean-elevated` | `#13233C` | Date pill, Goal card, Weight action pill |
| `ocean-border` | `#1E3557` | `1dp` hairline borders and card dividers on dark surfaces |
| `cobalt-accent` | `#1D4ED8` | Calories hero card background, active Bottom Nav capsule, Snackbar `Undo` text |
| `cobalt-soft` | `#3B82F6` | Calories progress bar track, Calories card divider |
| `cyan-soft` | `#163459` | Tinted pill background for `+0.6 kg (7 days)` and Goal `~16 wks` pace badge |
| `sky-accent` | `#38BDF8` | Card header icons/labels (Weight, Goal), 7-day sparkline stroke & fill, trend text |
| `sky-soft` | `#DBEAFE` | Secondary labels and units on the `cobalt-accent` Calories card |
| `ice-text` | `#F0F6FF` | Primary hero numbers, active nav text, Calories progress bar fill, `1 entry` pill fill |
| `mist-text` | `#93AECA` | Secondary units (`kg`), muted metadata (`Lose · no estimate`, `Latest morning check-in`), inactive nav items |
| `snack-surface` | `#E6F2FF` | High-contrast floating Snackbar background |
| `snack-ink` | `#081529` | Primary text on the floating Snackbar |

---

## 3. Typography & Number Formatting

### Font Families
- **Headline / Metrics:** `Space Grotesk` (Weights: `500`, `600`, `700`)
- **Body / UI Labels:** `Inter` (Weights: `400`, `500`, `600`)
- **Icons:** Google `Material Symbols Outlined` (`1em` optical size, `FILL` `0` default, `FILL` `1` for active `home` tab).

### Type Scale
| Token | Font | Size | Line Height | Tracking | Weight | Usage |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `display-hero` | Space Grotesk | `40sp` (`2.5rem`) | `1.05` | `-0.03em` | `700` | `500` (kcal), `98.0` (kg) |
| `metric-md` | Space Grotesk | `28sp` (`1.75rem`) | `1.10` | `-0.02em` | `600` | `11.8 kg` (Goal remaining) |
| `title-lg` | Space Grotesk | `24sp` (`1.5rem`) | `1.20` | `-0.02em` | `600` | Units (`kcal`, `kg`), Settings icon |
| `label-md` | Inter / Space Grotesk | `14sp` (`0.875rem`) | `1.35` | `0` | `500` | Date pill, card titles, `to 85.0 kg`, `~16 wks`, Snackbar |
| `label-sm` | Inter | `12sp` (`0.75rem`) | `1.30` | `0` | `500` | Averages, percentages, footer metadata, pill buttons, Bottom Nav labels |

### Critical Number Rule
- Apply **`tabular-nums`** (`fontFeatureSettings = "tnum"` in Jetpack Compose / `font-variant-numeric: tabular-nums` in CSS) to **all** numeric values, metrics, percentages, averages, and dates so digits align cleanly and never jitter when values update.

---

## 4. Layout, Spacing & Shapes

- **Screen Padding:** `20dp` horizontal (`px-5`), `24dp` top (`pt-6`), `112dp` bottom clearance (`pb-28`) so scrolled content never sits behind the floating Snackbar or Bottom Navigation dock.
- **Vertical Rhythm:** `16dp` (`gap-4`) between the header and cards, and between each card.
- **Corner Radii:**
  - Main Cards (Calories, Weight, Goal): `24dp` (`rounded-3xl`)
  - Settings Button & Pace Badge: `16dp` (`rounded-2xl`)
  - Pills, Progress Bars, Snackbar, Floating Bottom Nav: `9999dp` (`rounded-full`)

---

## 5. Component-by-Component Specification

### A. Top Header Bar
- **Layout:** Horizontal row (`justify-between`, `items-center`), `padding-bottom: 16dp`.
- **No Screen Title:** Do **not** render "Today" or any page title text.
- **Left:** Date pill (`Fri 4 Dec 2026`), `ocean-elevated` background, `1dp` `ocean-border`, `rounded-full`, `padding: 6dp 14dp`, `label-md` `ice-text`.
- **Right:** Settings icon button, `44x44dp` (`w-11 h-11`), `rounded-2xl`, `ocean-surface` background, `1dp` `ocean-border`, `settings` icon in `mist-text` (hover/active `sky-accent`).

### B. Card 1 — Calories Hero Card
- **Container:** `cobalt-accent` (`#1D4ED8`) background, `rounded-3xl`, `padding: 20dp`, vertical gap `16dp`.
- **Row 1 (Header):**
  - Left: `local_fire_department` icon (`14dp`) + `Calories` (`label-md`, `sky-soft`).
  - Right: `Avg. 2375 kcal (4d)` (`label-sm`, `sky-soft`, `tabular-nums`).
- **Row 2 (Hero Metric):**
  - Left: `500` (`display-hero`, `ice-text`, `tabular-nums`) + `kcal` (`title-lg`, `sky-soft`, baseline-aligned).
  - Right: `21% of avg` (`label-sm`, `sky-soft`, `tabular-nums`, vertically centered to the row).
- **Row 3 (Solid Progress Bar):**
  - Full-width track: `10dp` height (`h-2.5`), `rounded-full`, `cobalt-soft` (`#3B82F6`).
  - Fill bar: `ice-text` (`#F0F6FF`), `rounded-full`, width proportional to `current / avg` (e.g., `21%`, clamped `0%–100%`).
- **Row 4 (Divider Footer):**
  - Top border: `1dp` `cobalt-soft`, `padding-top: 12dp`, `justify-between`, `items-center`.
  - Left: Tappable pill button `1 entry >` (`ice-text` background, `cobalt-accent` text, `rounded-full`, `padding: 6dp 14dp`, `label-sm`, `chevron_right` icon).
  - Right: `1,875 kcal below 4d avg` (`label-sm`, `sky-soft`, `tabular-nums`).

### C. Card 2 — Weight Card
- **Container:** `ocean-surface` (`#0D192B`) background, `1dp` `ocean-border`, `rounded-3xl`, `padding: 20dp`, vertical gap `16dp`.
- **Row 1 (Header):**
  - Left: `monitor_weight` icon (`14dp`) + `Weight` (`label-md`, `sky-accent`). Do **not** render a dot before "Weight".
  - Right: Trend pill `+0.6 kg (7 days)` (`cyan-soft` background, `sky-accent` text, `rounded-full`, `padding: 4dp 12dp`, `label-sm`, `trending_up` icon, `tabular-nums`).
- **Row 2 (Metric + Sparkline):**
  - Left: `98.0` (`display-hero`, `ice-text`, `tabular-nums`) + `kg` (`title-lg`, `mist-text`).
  - Right: **7-day Area Sparkline** (`112dp × 40dp` viewport).
    - Stroke: `2.25dp` `sky-accent` (`#38BDF8`), rounded caps/joins.
    - Area Fill: Vertical linear gradient from `sky-accent` at `28%` opacity (top) to `0%` opacity (bottom).
    - Terminal Dot: `3.5dp` radius circle filled with `sky-accent` on the latest data point.
- **Row 3 (Divider Footer):**
  - Top border: `1dp` `ocean-border`, `padding-top: 12dp`, `justify-between`, `items-center`.
  - Left: Tappable pill button `1 weigh-in >` (`ocean-elevated` background, `1dp` `ocean-border`, `sky-accent` text, `rounded-full`, `padding: 6dp 14dp`, `label-sm`, `chevron_right` icon).
  - Right: `Latest morning check-in` (`label-sm`, `mist-text`).

### D. Card 3 — Goal Card
- **Interaction Model:** The **entire Goal card** acts as a single clickable surface that navigates to the Goal screen. Do **not** place any inner tappable buttons or links inside this card.
- **Container:** `ocean-elevated` (`#13233C`) background, `1dp` `ocean-border`, `rounded-3xl`, `padding: 20dp`, vertical gap `16dp`.
- **Row 1 (Metric + Estimated Pace):**
  - Left column:
    - Header: `flag` icon (`14dp`) + `Goal` (`label-md`, `sky-accent`).
    - Metric: `11.8 kg` (`metric-md`, `ice-text`, `tabular-nums`) + `to 85.0 kg` (`label-md`, `mist-text`, `tabular-nums`).
  - Right (Non-tappable Estimated Pace Readout):
    - Container: `cyan-soft` (`#163459`) background, `rounded-2xl`, `padding: 6dp 12dp`, right-aligned column.
    - Line 1: `~16 wks` (`label-md`, `sky-accent`, `Space Grotesk`, `tabular-nums`).
    - Line 2: `-0.7 kg/wk` (`label-sm`, `mist-text`, `tabular-nums`).
- **Row 2 (Divider Footer):**
  - Top border: `1dp` `ocean-border`, `padding-top: 12dp`, `justify-between`, `items-center`.
  - Left: `Lose · no estimate` (`label-sm`, `mist-text`).

### E. Floating Snackbar (Transient Feedback)
- **Position:** Horizontally centered, `80dp` (`bottom-20`) above the bottom edge, `z-index` above cards and below/equal to overlays, max width `350dp`.
- **Container:** `snack-surface` (`#E6F2FF`) background, `rounded-full`, `padding: 12dp 20dp`, elevation shadow.
- **Content:** `Saved 500 kcal` (`label-md`, `snack-ink`, `tabular-nums`) on the left; `Undo` text button (`label-md`, `cobalt-accent`) on the right.

### F. Floating Pill Bottom Navigation
- **Position:** Fixed/anchored at `12dp` (`bottom-3`) above the bottom navigation bar inset, horizontally centered, `width: calc(100% - 32dp)`, max width `384dp`.
- **Container:** `ocean-surface` (`#0D192B`) background, `1dp` `ocean-border`, `rounded-full`, `padding: 8dp 12dp`, elevation shadow.
- **Items (4 equal-width columns):**
  1. **Home** (`home` icon, `FILL=1` when active) — **Active state:** `cobalt-accent` (`#1D4ED8`) `rounded-full` pill background, `ice-text` icon and label.
  2. **History** (`format_list_bulleted` icon) — Inactive: `mist-text` icon and label.
  3. **Statistics** (`bar_chart` icon) — Inactive: `mist-text` icon and label.
  4. **Goal** (`flag` icon) — Inactive: `mist-text` icon and label.

---

## 6. Adaptive App Icon Assets

Two separated `1:1` layers are available in `images/` for Android Adaptive Icon (`mipmap-anydpi-v26`) configuration:
- **Background Layer:** `images/logo_background_layer.jpg` — Circular cyan-to-cobalt blue gradient dial with bold scale measurement ticks.
- **Foreground Layer:** `images/logo_foreground_layer.jpg` — Isolated white Android head and crossed chicken drumsticks on solid black (use as alpha/vector mask or trace to VectorDrawable).

---

## 7. Android Implementation Checklist for Coding Agent

1. **Edge-to-Edge & Insets:** Apply `WindowInsets.navigationBars` padding below the floating Bottom Navigation dock and `WindowInsets.statusBars` padding above the Top Header.
2. **Touch Targets:** Ensure the Settings icon button (`44dp` min, ideally `48dp` touch area), `1 entry` pill, `1 weigh-in` pill, full Goal card clickable surface, and each Bottom Nav tab meet Android's `48dp` minimum touch target guideline.
3. **Accessibility:** All foreground/background pairs defined above exceed WCAG AA `4.5:1` contrast (`3:1` for large `display-hero` numerals). Add `contentDescription` to the Settings button (`"Settings"`) and mark the Weight sparkline decorative (`importantForAccessibility = NO`) since the `+0.6 kg (7 days)` pill already conveys the trend.
4. **State Handling:**
   - Hide the Goal card's Estimated Pace badge or show `"No pace"` if weekly rate is `0` / undefined, while keeping `"Lose · no estimate"` in the footer.
   - Auto-dismiss or allow `Undo` on the `Saved 500 kcal` snackbar without shifting the floating Bottom Navigation dock.
