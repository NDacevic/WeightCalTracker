# WeightCalTracker – Plan

Living document. Requirements are still being worked out, so expect changes (see the [change log](#11-change-log)).

Items marked **(proposed)** are defaults that have not been confirmed yet.

---

## 1. Goal

A personal Android app to log body weight and calorie intake, set an intention (lose, maintain or gain), and see how actual progress compares with it, using averages, trends and projections.

It takes inspiration from the **Libra** weight tracking app and continues its weight history. Calorie logging starts fresh.

**Main priority: ease of use and functionality** (section 8). Visuals such as charts come later.

## 2. Scope

**In scope**
- One user, one device: OnePlus 13 (CPH2653)
- Works fully offline, data stored on the phone **(proposed)**
- Installed directly from this PC (no Play Store)

**Out of scope for now**
- Accounts, cloud sync, backend server
- Support for other phones, tablets or iOS
- Food database, barcode scanning
- Ads, analytics

## 3. Features

### 3.1 First usable version

**Logging**
- Add a weight (kg) with a date and time. Several weigh-ins per day are allowed.
- Optional note on a weigh-in
- Optional body fat (%) on a weigh-in, for occasional use
- Add calories (kcal) as **one or more entries per day**, each with a short note about the meal; the day's total is their sum (8.3)
- Number fields accept math (section 4)
- Add or change values for past dates

**History**
- List of days with weight and calorie total
- Edit and delete entries

**Import and backup**
- Import weight history from Libra (section 7)
- Export all app data to a file and import it again

**Statistics** (section 5)
- Trend weight and moving averages
- Rate of change
- Projected weight
- Manual smoothing and prediction settings (1–60 values)
- Slider for how much recent values count

**Goals** (section 6)
- Set an intention: lose, maintain or gain
- Compare actual progress with the goal

### 3.2 Later / ideas
- Weekly and monthly summaries, for example every four weeks: "From 3 Aug to 31 Aug you lost 2,0 kg, at 0,5 kg/week. 6,0 kg to go"
- Body fat trend and statistics
- Body fat from tape measurements (US Navy method): log waist, neck and, for women, hip; sex and height in Settings. Men: 86,010 × log₁₀(waist − neck) − 70,041 × log₁₀(height) + 36,76; women: 163,205 × log₁₀(waist + hip − neck) − 97,684 × log₁₀(height) − 78,387 (inches). Shown beside the body fat logged by hand, with a trend
- Home screen widget for quick entry
- Health Connect integration (read weight from a smart scale)
- Calculators for calorie values (8.4), including the ones in the Caloriecounters spreadsheet: target average, weekday/weekend split both ways, extended average, diet break and reverse diet planning
- Protein suggestion: a daily amount of protein shown with the calorie target or the intake for the goal, worked out from the calorie goal, with nothing to type in. For example 30 % of the calories at 4 kcal per gram (1800 kcal gives 135 g); to decide before building whether to use a share of the calories or grams per kg of the trend weight (1,6–2,2 g/kg). No macros or protein are logged
- Past goals on the weight chart: each ended goal's target line (and planned path, or range for maintain) drawn over the dates it was active, so the history shows what you were aiming for at the time (6.1)

### 3.3 Guessed calories
Some days the calories can only be guessed, such as a dinner out. Working out such a day from the burn and the weight a few days later was looked into and left out: one day's surplus moves the weight by about 0,1 kg per 1000 kcal, while water, salt and food in the gut move it 0,5–2 kg from day to day, so the estimate would be off by thousands of kcal. Instead, a guess is marked and kept out of what it would distort.

- **Each calorie entry** has a *Guess meal?* switch in the editor, right-aligned like the day's, without a description.
- **The calorie day** has a *Guess day?* switch, at the right under the total. It is on while every entry of the day is a guess: turning it on marks them all, turning it off unmarks them all. While it is on, a new entry starts as a guess; unmarking it turns the day's switch off and leaves the other entries marked.
- **A day with any guessed entry is a guessed day**, as a day cannot be half left out.
- **Counted**, as the week's eating still happened: Home's *Eat N*, the over or under on Home and Details, the calorie interval's average, and the target and what-if calculators.
- **Left out**: the estimated burn (a week needs its 4 days of calories without them), the 7, 14 and 30-day averages on Details, and History's month averages.
- **Shown** with a `~` in front of the number, such as *~2500 kcal*: on a guessed entry and the day's total, on Home's calorie card when any of today's entries is a guess, in History, and in the chart readout. The day's calorie bar has a wave across its top, like the `~`.
- Database version 5 and backup format version 5 add it; every earlier entry is counted.

## 4. Math input

Number fields behave like a spreadsheet cell, without the leading `=`.

| Typed | Shown |
|---|---|
| `450+620+300` | 1370 |
| `2*180+95` | 455 |
| `(600+250)/2` | 425 |

- Supports `+ − × ÷`, parentheses and the usual operator precedence.
- The result is previewed while typing. After saving, the **result** is shown, not the typed text.
- The typed expression is stored too. Editing an entry shows it again, so it can be corrected or added to **(proposed)**.
- Both `.` and `,` work as the decimal separator when typing; no thousands separators. Every number the app shows uses a decimal comma (`95,4 kg`), and the keypad's decimal key is `,`.
- An unfinished or invalid expression, or a negative result, cannot be saved.
- Calories are rounded to whole kcal.
- Applies to all number fields: weight, body fat, calories and goal values.
- The app needs its own keypad with digits and operators, because Android's numeric keyboard does not reliably offer them.

## 5. Statistics

### 5.1 Values and windows
- A **value** is one day that has data. Several weigh-ins on one day make one value, their average. All of them are kept and shown in History.
- Every window counts **values, not calendar days**. "Last 7 values" means the 7 most recent logged days, however far apart they are, so forgotten days do not shrink or distort a window.
- After a long break a window reaches back to older data, so the app shows the dates it covers.
- If there are fewer values than a window asks for, the available ones are used and their number is shown.
- Days without an entry are never counted as zero.
- A day's calorie value is the sum of its entries.
- Calorie statistics exclude today, because its total may still grow.

### 5.2 Adjustable settings
| Setting | Controls | Range | Default |
|---|---|---|---|
| **Smoothing** `N` | how many values are averaged into the trend weight | 1–60 | 7 |
| **Prediction** `M` | how many previous values back the rate of change is measured | 1–60 | 14 |
| **Recent weighting** `R` (slider) | how much more recent values count in the trend weight | 0–100 % | 0 % |

All are set manually, are remembered, and update the results immediately.

### 5.3 Trend weight
Daily weight fluctuates with water, salt and food, so the app shows a smoothed **trend weight**: a moving average of the last `N` values, with adjustable weighting towards recent ones.

**(proposed)** formula:
```
k          = age of a value: 0 for the newest, N−1 for the oldest
weight(k)  = (1 − k / N) ^ p          p = R / 25, so 0 to 4
trend      = sum of weight(k) × value(k) / sum of weight(k)
```

How much each value counts with `N` = 5 (rounded):

| Slider | Newest | 2nd | 3rd | 4th | Oldest |
|---|---|---|---|---|---|
| 0 % (plain average) | 20 % | 20 % | 20 % | 20 % | 20 % |
| 25 % | 33 % | 27 % | 20 % | 13 % | 7 % |
| 50 % | 45 % | 29 % | 16 % | 7 % | 2 % |
| 100 % | 64 % | 26 % | 8 % | 2 % | 0.1 % |

- `N` = 1 means no smoothing, and the slider then has no effect.
- With fewer than `N` values available, `N` in the formula is the number available.
- The trend will not exactly match the one shown in Libra.

### 5.4 Averages **(proposed)**
These are plain averages; the slider does not affect them.

| Statistic | Windows |
|---|---|
| Weight average | last 7, 14, 30 values |
| Calorie average | last 7, 14, 30 values |
| Change in trend weight | compared with 7 and 30 values ago |

### 5.5 Rate of change and projection **(proposed)**

```
latest         = most recent value
earlier        = the value M values before latest
weekly rate    = (trend(latest) − trend(earlier)) / days between them × 7    [kg per week]
projected(+n)  = trend(latest) + weekly rate × n / 7                         [kg, n days after latest]
```

- `M` decides which values are used. The actual dates only turn the change into a per-week rate, so a gap does not inflate it.
- Projection horizons: 2, 4 and 12 weeks.
- The projection is a straight-line extrapolation. It gets less reliable the further ahead it goes, and the UI should say so.
- Low settings react to daily fluctuations and can produce extreme projections.
- Needs at least 2 values.

An alternative to compare later: a linear regression over the same values.

### 5.6 Estimated burn (TDEE)

Decided after analysing the "TDEE variant with bf 3.06" spreadsheet (2026-12-13), with two changes to it that avoid its weak spots.

- **Weeks:** Monday to Sunday, as the calorie average. Only weeks that are over count, so today's unfinished calories never do; the estimate changes on Mondays.
- **Raw burn of a week** = average logged calories that week − (average weight that week − average weight the week before) × 7716 ÷ 7. 7716 kcal per kg is the spreadsheet's 3500 kcal per lb.
- **Shown burn** = the plain average of the raw burn of the last 12 weeks, rounded to 25 kcal. The number of weeks is a setting under Calories (2 to 52). The spreadsheet instead averages each week's raw burn with the earlier *shown* values, which smooths so much that an early outlier lingers for months.
- **Thin weeks are skipped**, not filled in: a week needs at least 4 days with calories and 2 days with a weigh-in, and so does the week it is compared with. The spreadsheet fills a missing day with the day before, which counts unlogged days as eaten.
- **Before there is enough data:** no estimate until 2 weeks have a raw burn (the spreadsheet starts from weight × 28,66 kcal). Details says how many more weeks it needs; Home shows nothing.
- **Daily intake for a goal** = shown burn − the goal's weekly rate × 7716 ÷ 7 (rounded to 5; 0,5 kg/week is 550 kcal), or plus it for a gain goal; the burn itself for maintain.
- **Where it shows:** with the related figures, at the bottom of Details' Calorie average card: "Estimated burn 2350 kcal/day" and, with a goal, "To lose 0,5 kg/week · Eat 1800 kcal/day" ("To maintain" for maintain; no intake line for a goal without a planned rate). On Home's Calories card, "Est. burn 2350 kcal/day" rests on the divider under the figure, taking no extra height. The Calorie average (i) explains it.
- **Auto-adjust:** a checkbox in Settings under the daily calorie target. While it is on and there is an estimate, the target in use everywhere (Home's ring and "Eat N", Details' over/under, the calorie chart's target line) is the intake for the goal, or the burn without a goal; the target field shows it and cannot be typed in. It is worked out, not stored, so it changes as soon as the estimate does. Until there is an estimate, the target set by hand is used. Turning it off keeps the target it set, so nothing jumps back.
- The result is only as good as the calorie logging; the 7716 figure is a rule of thumb.

## 6. Goals

### 6.1 Setting a goal
| Intention | Settings |
|---|---|
| **Lose** | target weight, planned rate (kg per week) |
| **Gain** | target weight, planned rate (kg per week) |
| **Maintain** | target weight, allowed range (default ±1 kg) |

- One active goal at a time, with a start date. The starting weight is the trend weight on that date.
- Earlier goals are kept in the database and backups, so changing intention does not rewrite history. They are not shown yet; the idea is to draw them on the weight chart later (3.2).

### 6.2 Comparing progress **(proposed)**

**Lose and gain**
- Actual weekly rate (5.5) compared with planned rate
- Status: *on track* (within 0.1 kg per week of the plan), *faster*, *slower* or *wrong direction*
- Planned weight for today (start weight + planned rate × weeks elapsed) compared with trend weight
- Amount done and amount remaining
- Estimated date of reaching the target, at the current rate and as planned. No estimate if the current rate is near zero or points the wrong way.

**Maintain**
- Whether trend weight is inside the range, and how far from the target
- Whether the current rate is heading out of the range

## 7. Import and backup

### 7.1 Libra import
The export is in `samples/Libra.csv` (ignored by git, since it is personal health data).

**Format**
```
#Version: 6
#Units: kg

#date;weight;weight trend;body fat;body fat trend;muscle mass;muscle mass trend;log
2016-09-01T05:57:00.000Z;82.7;82.7;;;;;
```

| Property | Observed |
|---|---|
| Encoding | UTF-8; notes contain non-English characters |
| Separator / decimals | `;` / `.` |
| Time | UTC (`Z`), with both 3 and 6 digits of fractional seconds |
| Size | 1877 weigh-ins, 2016-09-01 to 2026-11-28 |
| Body fat | present on 265 rows |
| Muscle mass | always empty |
| Notes (`log`) | present on 13 rows |

**Import rules**
- Import date and time, weight, body fat and note. Imported body fat appears in History.
- Convert UTC to the phone's time zone before deciding which day an entry belongs to.
- Accept any number of fractional-second digits.
- Libra's trend values are not imported; the app calculates its own.
- Check the `Version` and `Units` header lines and warn if they differ from the above.
- Show a summary before importing (number of entries, date range, rejected rows).
- Ask each time whether to **merge** (add what is missing) or **replace** the app's weigh-ins with the file's. Calories are never changed by this import. Either can be undone.
- Importing the same file twice must not create duplicates: a weigh-in at a date and time the app already has is skipped.
- There is no calorie data to import.

### 7.2 App backup
One ZIP file, exported and restored from Settings:

| File | Contents |
|---|---|
| `format.csv` | Marks the file as a backup and gives the format version (5) |
| `weigh_ins.csv` | date and time, weight in grams, expression, body fat in tenths, note |
| `calorie_entries.csv` | date, kcal, expression, meal note, whether it is a guess (version 5) |
| `goals.csv` | type, start and end date, target, planned rate, range (version 2) |
| `foods.csv` | name, category, unit, kcal per unit, item name, when last picked (version 4) |

- Goals came with M4 as format version 2, which still reads version 1 (a version 1 backup has no goals).
- Saved foods came with format version 4; earlier versions restore without foods. A file with two foods of the same name (capitals not counting) counts as damaged.
- Guessed calories came with format version 5; in earlier versions every entry is counted. Merging does not add an entry that only differs in being a guess.
- Version 3 protects the CSV files against spreadsheet formulas: a field starting with `=`, `+`, `-`, `@`, a tab, a carriage return or `'` gets a leading `'`, which restoring removes. Versions 1 and 2 still read as before.
- A damaged or unknown file restores nothing. Neither does one with a value the app does not allow when typing (such as a weight outside 1–500 kg or a note over 1000 characters): it counts as a damaged row.
- Restoring asks each time whether to **merge** or **replace**:
  - *Merge* adds the entries the app does not have. A weigh-in counts as present if there is one at the same date and time; a calorie entry has to be identical, so one edited since the backup is added again. A food counts as present if one has the same name, and the app's own is kept.
  - *Replace* removes everything in the app first, goals and foods included.
- Imports and restores can be undone from the message that follows.

### 7.3 Daily backup
The same ZIP file as an exported backup (7.2), saved by itself each day to a folder on the phone. Keeping a copy elsewhere is left to whatever syncs that folder.

- **Folder:** picked once in Settings with the system's folder picker; the app keeps its access after restarts. Changing it gives up the old folder's access; the backups already there stay.
- **Time:** once a day at a set time, **04:00** at first, using an alarm that is not exact (an exact one needs a permission granted by hand), so it can come some minutes late while the phone sleeps. Choosing a folder backs up at once.
- **Missed days:** if the time passes without a backup, such as with the phone off, one is made when the phone starts or the app is opened. The alarm is set again after a restart, an app update and a change of the clock or time zone.
- **Files:** named by the date and time to the minute, `weightcaltracker-YYYY-MM-DD-HHMM.zip`, as Export backup names them too.
- **Backups kept:** set in Settings, **7** at first (1–99). After each backup that worked, the oldest beyond that number are deleted, by the time in their names, so a backup exported by hand to the folder counts and outlasts that morning's. Only files with such names count; nothing else in the folder is ever touched (not even exports named by the day alone, as before), and nothing is deleted when the backup failed.
- **Failures:** a folder that is gone or cannot be written to, or a file that cannot be saved, is shown in Settings and as a warning card at the top of Home, until a backup works. There are no notifications.
- Settings shows the folder, the time, the number kept and the last backup, with *Back up now* and *Turn off*. Turning off keeps the files.
- No password: the file is the same as an exported one.

### 7.4 Keeping data safe
The data only exists on the phone, so:
- Uninstalling the app deletes its data.
- Updates keep the data only if the application ID and signing key stay the same. **Settle both before logging real data.**
- Back up the signing keystore somewhere outside this project, and do not commit it.
- Every database schema change needs a Room migration (no destructive fallback).
- Android's automatic backup is **off**, including transfer to another phone. The daily backup (7.3) and exported files are the only backups, so keep a recent one somewhere else.

## 8. Screens and UX

### 8.1 Screens

| Screen | Contents |
|---|---|
| **Today** (home) | Today's weight and calories, quick entry, trend weight, weekly rate, goal status |
| **Weigh-ins** | Today's weigh-ins, to add or edit (opened from the weight card) |
| **Calorie day** | One day's calorie entries and their total, to add or edit (8.3). The calorie editor's Foods button opens a picker: recently used foods (5), then all by category, a search and New food. A food's amount (grams, cl or items, on the keypad, with its kcal shown) is added to the kcal field as `239×1,5`, after a + when something is there, and names the meal if it has none |
| **Calculators** | A tab between Home and Graph: the period average, target and estimated burn, then a tile per calculator that opens it in a sheet with its answer, inputs and keypad (8.4) |
| **Foods** | A tab between Calculators and Graph (saved foods redesign): the number of saved foods, a search with Add food, and the foods by category (categories in Swedish alphabetical order, No category last). A food opens the food form in a sheet: name, category (one in use, a new one, or none), unit (per 100 g, per cl, per item, with an optional item name), kcal per unit on the keypad, Save and Delete (with Undo). A category exists while a food is in it. Changing or deleting a food leaves logged entries as they are |
| **Graph** | The weight and calorie charts (8.5). Its top bar opens History and Details |
| **History** | Days listed newest first, grouped by month with the month's averages (history redesign): a date tile (cobalt for today) beside a card with the weight, body fat, calories and notes. This month and the last are open; older months are one row each until tapped. Tap the weight or calories to edit, or the + pill to add. Opened from Graph's top bar, not a tab of its own |
| **Details** | Four cards (`details_screen_ui_spec_coding_agent.md`): Goal & Pace (status and rate, progress bar, started → now, planned target date, projections; without a goal a Pace card with the rate and projections), Calorie average (with today, and over or under the target since the interval began), Trend weight (with the change over 7 and 30 logged days), Averages (7, 14 and 30 logged days). How each is worked out sits behind an (i) in the top right corner of every card, which opens a bottom sheet. Opened from Graph's top bar and Home's goal card |
| **Goal** | No screen of its own. Set, changed and ended in a Goal card at the top of Settings, which opens into the form and closes once saved. How it is going is on Details. Home shows a card (title line: kind and target; large figure: kg to go; then "status · rate") that opens Details |
| **Settings** | The goal card (elevated, with Change goal and End goal, or Set goal), then cards under Trend (smoothing and prediction steppers, the weighting slider), Calories (weeks, daily target, the auto-adjust switch, burn weeks) and Data (the daily backup, 7.3; Libra import, backup export and restore), as in the settings redesign |

Bottom navigation between the main screens: Home, Calculators, Foods and Graph; Settings reached from the top bar. Dark only.

Built so far: Today, Weigh-ins, Calorie day, History, Statistics, Goal and Settings (data only).

### 8.2 UX priorities **(proposed)**

**Fast entry**
- Logging a weight from the home screen takes: tap the weight card, type, save. This holds for the first weigh-in of the day; once the day has one, the card opens the list instead (below).
- The keypad opens immediately, with no extra tap on a text field.
- Date and time default to now. Another day can be picked from the same editor sheet.
- A new weigh-in starts with an empty weight field. The editor shows no "last weight" line (dropped with the entry redesign).
- The editor is a sheet rising over the screen it was opened from (entry redesign): date and time pills, the weight with body fat always beside it (7 to 3; left empty, no body fat is saved), the note always shown with an × to clear it, *Save weigh-in* and, when editing, *Delete* beside it, and the keypad with ( ) ⌫ ÷, digits, × − +, and = which turns a calculation into its result. Adding and editing differ by the title and the Delete button.
- Cards on Today can be tapped anywhere. Empty ones say *Tap to log*, and a chevron marks what opens for editing.
- The weight card stays small: it shows the day's average and the number of weigh-ins. While the day has no weigh-in, tapping anywhere on the card opens a new one. Once it has one, tapping anywhere on the card opens the list, with *Add weigh-in* at the top and each weigh-in below it for editing.
- The calorie card works like the weight card: it shows the day's total and the number of entries. While the day has none, tapping anywhere on the card adds an entry; after that it opens the day's list (8.3).
- Long-pressing the app icon offers *Add weight* and *Add calories*.

**Occasional values stay out of the way**
- Body fat has its own box beside the weight in the weight editor, always shown. Left empty, the weigh-in is saved without body fat; it starts empty for each new weigh-in.

**Comfortable to use**
- Keypad and Save button sit at the bottom, reachable with one thumb.
- Large touch targets and light vibration on key presses.

**Hard to make mistakes**
- Saving and deleting can be undone from a message shown for about 10 seconds.
- A weight more than 3 kg from the previous one asks for confirmation (catches typos).
- Today screen shows clearly what has and has not been logged today.

**Easy to tune**
- Smoothing and prediction can be stepped by one or typed directly, with results updating on the same screen.
- The weighting slider shows the trend weight changing as it is dragged.

**Easy to look back**
- History rows show weight, trend, calories, and body fat and note when present.
- Tapping an empty value in History fills it in.
- With ten years of data, History needs a quick jump to a month and year.

### 8.3 Calorie day view

On Today, tapping the calorie card starts a new entry while the day has none, and opens the list once it has one.
In History, tapping a calorie value works on that day:

- A day without entries opens a new entry directly, so logging a single number stays quick.
- A day with entries opens as a list.

```
←  Today's calories

[            Add entry             ]

  Total                      1420 kcal

  570 kcal                          ›
  450+120
  Breakfast

  850 kcal                          ›
  Pasta
```

**Entries**
- A day can have several calorie entries.
- Every calorie field accepts math (section 4).
- Each entry has a small note field saying which meal it is.
- The note is optional. An entry needs calories to be saved.

**Adding and editing**
- Same pattern as weigh-ins: each entry has its own editor sheet, with *Save calories*.
- The newest entry is listed first **(proposed)**.
- A saved calculation opens with the cursor at its end, so that it can be added to. A single number opens selected.
- Changing the date in the editor moves the entry to that day.
- Entries are deleted individually from the editor, with undo.

**Today and History**
- Today shows the day's total and the number of entries; History shows only the total.

### 8.4 Calculators

A tab in the bottom navigation, *Calculators*, between *Home* and *Graph*, built from the calculators redesign. It shows the period average, the daily target and the estimated burn, then one tile per calculator with its answer in short. A tile opens its calculator in a sheet: the answer on top, the inputs two to a row (marked *App* while the app's value, *Edited* once typed over, with *App values* to go back), and the keypad (the one without operators for the diet break). More will be added to the list over time.

| Calculator | What it works out | Filled in from the app |
|---|---|---|
| **Target average** | What can be eaten per day on the remaining days so that the average over a chosen number of days lands on a chosen target. Example: 6 days averaging 1783, 2300 wanted over 7 days → 5402 for the last day | The logged days of the current interval and their total; the daily calorie target as the target. Home's "Eat N" is this calculation for the current settings |
| **What-if average** | The reverse of the target average: the average if the next N days are eaten at X kcal. Example: the logged days and 7 days at 2157 → 2137 | The logged days of the current interval |
| **Weekdays and weekends** | One calculator with a switch for which part is fixed: from the average and the weekday value, each weekend day ((average × 7 − weekday × 5) ÷ 2); or from the average and the weekend value, each weekday ((average × 7 − weekend × 2) ÷ 5). Example: weekends at 3000, average 2361 → 2105 on weekdays | The daily calorie target as the average |
| **Training and rest days** | A week's calories split into different values for training days and days off | The daily calorie target as the average |
| **Diet break planner** | Counting from the diet's start, picked in the calculator, the week of the diet and how many are left before a planned break after N weeks: "Week 9 of 16, break in 7 weeks". Calories for the break: the estimated burn (5.6) | The estimated burn |
| **Reverse diet planner** | A schedule from the current calorie target up to the estimated burn, in chosen steps (for example +50 kcal every 2 weeks), with the date of each step. With auto-adjust (5.6) on, it can step the daily target itself | The daily calorie target; the estimated burn |

Decided (2026-12-15):
- **Design first:** built once a calculators design is in `redesign_docs`.
- **Number entry:** the app's own keypad, as in the entry editor, so math works (section 4).
- **Target and what-if average** fill in from the logged days of the interval Home's calorie card uses (from the Monday N weeks back, 5.2), and the length runs to this coming Sunday. So the target average answers "what can I eat per day for the rest of this week to land on my target". Every value filled in can be changed.
- **Reverse diet:** it can also be started. It is then saved, and the daily target follows the schedule's step for each day (its first value until its start date) until the last step comes; auto-adjust waits meanwhile. Starting it sets the target set by hand to where it ends, so the target stays there afterwards unless auto-adjust is on. It is stopped in its calculator, after a confirmation, and the target set by hand stays at the step it had reached. Settings shows the target as set by the reverse diet while it runs.
- **Diet break:** the weeks before the break are saved as typed. Week 1 is the start date's first 7 days, and the break starts on the start date plus those weeks.
- **Diet break target:** the diet break can also set the daily target while the break runs.
  - The calculator gains: the break's length in weeks (2 to start with), the break's calories (a typed value, or a *Use estimated burn* checkbox), and a *Use for my target* switch. All of them, and the diet's start date, are saved.
  - With the switch on, the break calories become the daily target in use from the break date until the break ends, without anything to press: Home's calorie card and "Eat N", Details' over/under, the calorie chart's target line and the calculators. Home's calorie card shows a small *Diet break* flag meanwhile.
  - It takes precedence over auto-adjust and a running reverse diet for its dates. With *Use estimated burn* but no estimate yet, the typed value is used; without that either, the target stays as it is.
  - One break: afterwards the target goes back to normal and the planner shows the break as passed. A new break is planned by changing the start date or the weeks.
  - Home's "Eat N" and Details' over/under count each logged day of the interval at the target it had (diet days at the diet target, break days at the break target, reverse diet days at their step), rather than every day at today's. Settings shows the target as set by the diet break while it runs. The diet's start is empty until it is picked (it may be ahead, to plan a diet); no break is planned without it. In the diet break's sheet, *Stop/Clear* takes the place of *App values* and clears the whole break: its start, weeks, length, calories and switches.
- **Not possible / already over:** the target average says when even eating nothing leaves the average above the target; weekdays and weekends, and training days, say when the fixed part or the extra leaves less than nothing.
- The Caloriecounters spreadsheet has worked examples of the target average ("Target Kcal Ceiling Calc"), the weekday/weekend split both ways, the extended average (here the what-if average), diet break and reverse diet.
- Left out from the spreadsheet: the weekly and two-week averages and the meal sum, which the app already does; the diet and break calories from weight × 27 and × 35, replaced by the estimated burn (weight × 28,66 may serve as a first guess until there are enough weeks of data); and the macro calculator, as nothing in the app asks for macros or protein (a protein suggestion is in 3.2).

### 8.5 Chart view (M5) **(proposed)**
The Statistics tab, now called Graph, shows only the charts, without a card, filling the screen between the top bar and the floating navigation:
- Weight chart: the trend line is the main line. Each weighed day has a vertical bar from the trend line to that day's weigh-ins, with a dot for each weigh-in, so the bar reaches above the line on heavier days and below it on lighter ones. The bars and dots show only when zoomed in: hidden while a day is under 4 dp wide, fully shown from 7 dp, fading in between (on a 360 dp phone about 75 and 45 days); the tapped day always shows. Also the projection as a dashed line to the right, and the goal (target or range, and for lose and gain the planned path).
- Daily calories chart below it, on the same time axis, shown once calories have been logged: one bar a day, sky blue like the trend line for the days in the calorie average (from its first Monday up to today) and a dimmer blue before that, today's paler as the day is not over, and the target as a dashed line. Dragging, pinching or a range button moves both charts. A tap picks a weighed day, and the readout shows that day's calories as well.
- A range selector (1M, 3M and 1Y up to a little after today, so part of the projection shows, and All). The button stays lit until the chart is moved by hand. The chart moves only the way the finger moves it: a drag on the weight chart moves it sideways and up and down, and it glides on after a flick; on the calorie chart a drag moves only the time. A pinch zooms time as the fingers spread sideways and the weights as they spread up and down. The weight axis stays where it is put; it can go at most half a plot past the lightest and heaviest weight (and the goal), and its span is 1 kg up to 20 kg, or twice what the data needs. When the weight line is wholly above or below the plot, a round arrow at that edge points to it; tapping it, a double tap or a range button fits the weights to what is shown. The calorie axis fits the days shown once the chart is at rest, never while it moves. Axis ticks follow the zoom.
- A **Details** icon in the top bar, beside the settings gear, opens the figures on their own screen: trend weight and its basis, calorie average, averages, change in trend weight, rate and projections.
- Smoothing, prediction, weighting, the calorie weeks and the daily target are on the Settings screen, under Trend and Calories, above Data. (Decided against a sheet beside the charts; a live preview in Settings can be added if it is missed.)
- The Goal screen gets no chart.

### 8.6 UI overhaul **(proposed)**
The app gets a new look one screen at a time, starting with Today, which is designed already.
- The Deep Ocean colours and card shape apply to every screen from the Today build on. Each remaining screen gets its own layout and styling when its design is supplied.
- The top bar, bottom navigation and snackbar changed for every screen together with the Today build. The editor gets its styling with the other screens.
- The app is dark only. A light theme may be added later; the colours are defined in one place, so it would be a second set of the same colour roles.
- The test tags and texts that the UI tests look for are kept, or the tests change together with the screen.
- Charts (M5) are built in the new design.
- Once the last screen has moved, the old theme and components are deleted. Two looks side by side are kept for as short a time as possible.

## 9. Technical design

### 9.1 Current project state
Logging (M1) and import and backup (M2) work; statistics (M3) work, and Today's trend follows the smoothing setting; goals are set on the Goal screen, with progress on Today.

| Item | Value |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Android Gradle Plugin / Gradle | 9.5.3 / 9.6.0 |
| Kotlin / KSP | 2.4.21 / 2.3.14 |
| Libraries | Compose BOM 2026.09.00 (the latest needs a newer compile SDK), Room 3.0.3, Navigation 2.10.2 |
| compileSdk / targetSdk / minSdk | 37 / 37 / 35 (Android 15) |
| Application ID and package | `dev.nebojsadacevic.weightcaltracker` |
| Signing | personal key read from `keystore.properties` (9.7); debug key if the file is missing |
| Version control | git, branch `main` |
| Phone | CPH2653 (EEA), Android 17 (API 37) as of 2026-11-30 |

Only one phone is supported, and the OnePlus 13 launched with Android 15, so no compatibility code for older versions is needed.

### 9.2 Choices **(proposed)**

| Concern | Choice | Reason |
|---|---|---|
| Architecture | Single module, ViewModel + StateFlow | Simple, standard |
| Database | Room 3 (SQLite) | Reliable, supports schema migrations; schemas are committed in `app/schemas/` |
| Settings | DataStore | Smoothing, prediction, weighting and other preferences |
| Navigation | Navigation Compose | Standard |
| Dependency injection | Manual | A DI framework is unnecessary at this size |
| Expression evaluator | Own small parser | Little code, easy to test |
| Charts | Compose Canvas, drawn by the app | Decided 2026-12-03: full freedom to customise (dashed projection, goal band, dots) and no new dependency. Vico was the alternative: it has scrolling and zooming built in, but customising it is more limited. Scrolling, zooming and axes are written by us (8.5) |

### 9.3 Package layout
```
data/      database, DAOs, repository, import/export
domain/    models, statistics, goals, expression parser (plain Kotlin)
ui/        today/, history/, editor/, keypad/, theme/
           (later: stats/, goal/, settings/)
```

### 9.4 Data model
```
weight_entry
  id              primary key
  measured_at     local date and time
  date            epoch day, indexed
  weight_grams    integer (avoids rounding errors)
  expression      text, optional
  body_fat_tenths integer, tenths of a percent, optional
  note            text, optional

calorie_entry         (replaced calorie_day in database version 2)
  id              primary key
  date            epoch day, indexed
  kcal            integer (result)
  expression      text (as typed)
  note            text, optional (which meal)
  guess           boolean, 0 for counted (added in database version 5, 3.3)

goal                  (added in M4, with a migration)
  id                  primary key
  type                lose | maintain | gain
  start_date          epoch day
  end_date            epoch day, empty while active
  target_grams        integer
  weekly_rate_grams   integer, lose and gain only
  range_grams         integer, maintain only
```

Daily weights, trends and statistics are calculated from these tables, not stored.

### 9.5 Testing
- Unit tests for the expression parser, statistics and goal comparison: precedence, invalid input, gaps in data, too few values, settings of 1 and 60, slider at 0 and 100 %, month and year boundaries.
- Libra import tested against a real export.
- Each schema change gets a migration test. Version 2 turns each stored daily total into a single calorie entry.
- UI tests on the OnePlus 13 cover logging, editing, undo, pickers, notes and the typo warning. They install as a separate app (`.uitest`), so the real app's data is not touched. The phone must be unlocked.
- Manual testing on the OnePlus 13.
- The Android emulator does not run on this PC: its hypervisor driver is not installed.

### 9.6 Installing on the phone
1. On the phone, enable Developer options (tap **Build number** seven times under *About device*).
2. Turn on **USB debugging** (or Wireless debugging).
3. Connect the phone, accept the prompt, and press **Run** in Android Studio.

For command-line builds, `JAVA_HOME` has to be set first (Java is not currently on the PATH; Android Studio ships its own JDK). In PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug testUiTestUnitTest lintDebug   # build, unit tests, checks
.\gradlew.bat connectedUiTestAndroidTest                   # UI tests on the phone
.\gradlew.bat installDebug                                 # install the app
```

### 9.7 Signing key
Create it once, in a folder outside the project. The command asks for a password.

```powershell
New-Item -ItemType Directory -Force "$HOME\keys"
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore "$HOME\keys\weightcaltracker.jks" -alias weightcaltracker -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=WeightCalTracker"
```

Then create `keystore.properties` in the project root (ignored by git), using forward slashes in the path:

```properties
storeFile=C:/Users/<user>/keys/weightcaltracker.jks
storePassword=<password>
keyAlias=weightcaltracker
keyPassword=<password>
```

Keep a copy of the `.jks` file and the password somewhere other than this PC. If either is lost, the installed app cannot be updated without uninstalling it, which deletes its data.

## 10. Milestones and open questions

### Milestones
- [x] **M0 – Setup**
  - [x] Application ID
  - [x] minSdk 35
  - [x] git
  - [x] Debug build and unit tests pass
  - [x] Signing key (9.7)
  - [x] Template app running on the phone
- [x] **M1 – Logging**
  - [x] Database, expression parser and keypad
  - [x] Today screen and History with edit, delete and undo
  - [x] App icon shortcuts
  - [x] Try the entry flows on the phone and adjust them
  - [x] Calorie day view with several entries and meal notes (8.3)
- [x] **M2 – Import and backup:** Libra import, app export and restore (real data can be logged from here)
- [x] **M3 – Statistics:** trend, averages, rate of change, projections, smoothing, prediction and weighting settings
  - [x] Calculations (5.3 to 5.5)
  - [x] Settings saved with DataStore
  - [x] Statistics screen with the controls and results
  - [x] Today's trend uses the settings
- [x] **M4 – Goals:** set intention, compare progress
  - [x] Goal model and comparison (6.2)
  - [x] Goals in the database (version 3)
  - [x] Goal screen and Today card
  - [x] Goals in the backup (format version 2)
- [ ] **UI overhaul** (next, before M5; 8.6): a new look, one screen at a time
  - [x] Today designed (Deep Ocean; its spec, `ui_implementation_spec_coding_agent.md`, has since been replaced by the Details spec)
  - [x] Deep Ocean theme, dark only, with its colours on every screen
  - [x] Today, now called Home, built in the new design
  - [x] Top bar, bottom navigation and snackbar moved to the new design
  - [x] App icon in the new design
  - [x] Details designed and built (`details_screen_ui_spec_coding_agent.md`, `screens/deep-ocean-telemetry-tactile/details.html`)
  - [x] Styling for the other screens, one by one, from your designs: History, Weigh-ins, Calorie day, the editor and Settings
  - [x] Old components removed once the last screen has moved (AppCard, Detail, Line)
  - [ ] Light theme (optional, when you decide to do it)
- [x] **M5 – Charts** (Statistics becomes the chart view, 8.5)
  - [x] Decide how the charts are drawn: Compose Canvas
  - [x] Chart data calculations (points, trend line, projection, goal line, calories per day)
  - [x] Chart gestures and axes on Canvas: drag to scroll, pinch to zoom, tick spacing that follows the zoom (days, weeks, months, years), touch readout
  - [x] Weight chart on Statistics with a range selector (1M, 3M, 1Y, All)
  - [x] Daily calories chart sharing the time axis
  - [x] Details button in the Statistics top bar, opening the figures on their own screen; the statistics settings moved to the Settings screen
- [ ] **M6 – Extras:** picked from 3.2
  - [x] Saved foods (database version 4, backup format version 4)
  - [x] Guessed calories (3.3; database version 5, backup format version 5)
  - [x] Daily backup to a folder (7.3)
- [x] **Calculators** (8.4): target average, what-if average, weekdays and weekends, training and rest days, diet break planner, reverse diet planner

### Open questions
| # | Question | Current default |
|---|---|---|
| 1 | Starting settings for smoothing, prediction and weighting? | Settled: 7, 14 and 0 % |
| 2 | Which other Libra features matter to you? | Settled: none are needed |
| 3 | App language? | Settled: English only |
| 4 | How are the charts drawn? | Settled: Compose Canvas (see 9.2) |

## 11. Change log

| Date | Change |
|---|---|
| 2026-11-29 | First draft |
| 2026-11-29 | Calories as one daily total; math input; several weigh-ins per day; Libra import; goals with progress comparison; trend weight by exponential smoothing |
| 2026-11-29 | Libra format taken from the real export; no calorie import; charts stay in M5; UX priorities added; notes on weigh-ins |
| 2026-11-29 | Windows count logged values, not days; manual smoothing and prediction (1–60); trend changed to a plain moving average |
| 2026-11-29 | Occasional body fat logging moved into the first version |
| 2026-11-29 | Slider for weighting recent values in the trend; one value per day confirmed |
| 2026-11-29 | Setup: application ID set, minSdk 35, signing configuration, git |
| 2026-11-30 | Setup complete: signed template app runs on the phone |
| 2026-11-30 | Logging built (M1), awaiting feedback |
| 2026-11-30 | Calories changed from one daily total to several entries per day, each with math input and a meal note |
| 2026-11-30 | Calorie day view confirmed: opens as a list with Add at the top; History shows totals, meals visible on opening |
| 2026-11-30 | After trying it on the phone: new weigh-ins start empty, ±0.1 buttons removed, adding and editing made distinct, plus icons on Today cards replaced |
| 2026-11-30 | Weigh-ins moved from the weight card to their own view; *Add weigh-in* button removed from the card |
| 2026-11-30 | Calorie day view built; entries are added and edited one at a time, like weigh-ins |
| 2026-11-30 | Calorie card shows the number of entries, which opens the list; tapping elsewhere on the card adds an entry |
| 2026-11-30 | M1 complete. M2 built: Libra import, backup export, restore with a choice to merge or replace; Android automatic backup turned off |
| 2026-11-30 | Libra import asks whether to merge or replace, like restoring a backup |
| 2026-11-30 | Idea added for later: a Calculators view with calorie calculators (8.4) |
| 2026-11-30 | M2 complete: import, export and restore checked on the phone; signing key and password backed up |
| 2026-12-02 | Today shows the average calories of the last 7 logged days (today left out, a day logged as 0 counts) and the trend weight change with an arrow. Both use a fixed window of 7 until the M3 settings exist |
| 2026-12-03 | Statistics screen: trend weight, smoothing and prediction (stepped or typed, 1 to 60), recent-weighting slider, averages, change in trend weight, weekly rate and projections. The settings are saved with DataStore |
| 2026-12-03 | On Today, a card adds the day's first weigh-in or calorie entry; once the day has one, the whole card opens the list |
| 2026-12-03 | M3 complete: Today's trend moves over as many weighed days as the smoothing setting, and uses the recent weighting. The calorie average on Today stays at 7 days |
| 2026-12-03 | M4 under way: goals (lose, maintain, gain) are set on a new Goal tab, with progress against the plan, estimated dates and earlier goals; Today shows a goal card. Database version 3 |
| 2026-12-03 | M4 complete: backups include goals (format version 2, version 1 still restores). Merging adds missing goals, replacing swaps them, and undo restores the old ones |
| 2026-12-03 | M5 planned: Statistics becomes the chart view with Details and Settings buttons (8.5). How the charts are drawn is an open decision to settle before any chart work |
| 2026-12-03 | Charts will be drawn with Compose Canvas, not a library, for freedom to customise. Scrolling and zooming are part of M5 |
| 2026-12-11 | UI overhaul planned as the next milestone, before M5: a new look introduced one screen at a time, starting with Today (8.6) |
| 2026-12-12 | Home built in the Deep Ocean design, with its colours, top bar, bottom navigation and snackbar on every screen, and a new app icon. Styling the other screens and a light theme stay open until you take them up |
| 2026-12-12 | Chart data calculated (M5). The weight chart shows the trend line with a bar on each weighed day reaching to that day's weigh-ins, a dot per weigh-in |
| 2026-12-12 | Weight chart drawn on Canvas at the top of Statistics: sideways drag moves it, pinch zooms, the weight axis fits what is on screen, and a tap shows a day's weigh-ins and trend above the chart. Opens on the last 90 days up to two weeks ahead |
| 2026-12-12 | Range buttons above the weight chart: 1M, 3M, 1Y and All slide the chart to that window. It opens on 3M |
| 2026-12-12 | Daily calories chart under the weight chart, sharing its time axis and gestures; bars in one colour with the target as a dashed line. The readout adds the picked day's calories |
| 2026-12-13 | M5 complete: Statistics shows only the charts, with a Details icon in the top bar opening the figures. The trend and calorie settings moved to the Settings screen |
| 2026-12-13 | Statistics renamed Graph, with a line-graph icon. The charts fill the screen without a card; the gesture hint was dropped |
| 2026-12-13 | History moved off the bottom navigation: it opens from a button in Graph's top bar, between Details and Settings. The bottom navigation is now Home, Graph and Goal |
| 2026-12-13 | Goal tab removed; the bottom navigation is Home and Graph. The goal is set, changed and ended in a card at the top of Settings, and its progress moved to Details, which Home's goal card now opens. Goals read "Lose · 80.0 kg", without the maintain range. Earlier goals are no longer shown, though still stored |
| 2026-12-13 | Decimal comma everywhere numbers are shown, and on the keypad; typing a point still works. No thousands separators. The chart readout lists weigh-ins with " · " between them |
| 2026-12-13 | Details redesigned to the Details spec: Goal & Pace, Calorie average, Trend weight and Averages cards, with (i) explanations in bottom sheets. Dropped: planned for today, planned rate, reached at current rate, the change card's rows, the rate basis and the trend basis warnings |
| 2026-12-13 | Graph: flick to pan; the days' bars and dots fade in only when zoomed in (4 to 7 dp a day); calorie bars in the average are sky blue |
| 2026-12-13 | Ideas from the TDEE and Caloriecounters spreadsheets added: estimated burn with auto-adjust (5.6 rewritten with the decisions), four-weekly summaries, body fat from measurements, saved foods (per 100 g, per cl and per item, in groups), a protein suggestion from the calorie goal, calculators (8.4): target average, what-if average, weekday/weekend split both ways, diet break planner, reverse diet planner. No macro or protein input |
| 2026-12-13 | Estimated burn built (5.6): weekly estimates from finished weeks, averaged over 12, shown on Details' Calorie average card with the intake for the goal, and on Home's Calories card. Auto-adjust still to build |
| 2026-12-13 | Auto-adjust built (5.6): the calorie target follows the estimated burn and the goal while on, and keeps its value when turned off. The weeks the burn averages are a setting |
| 2026-12-14 | Graph: the weight axis no longer refits while panning. A drag moves the chart in any direction and the axis stays put; a pinch zooms each axis by the way the fingers spread; an arrow finds the line when it is off the chart, and a double tap or range button fits it. The calorie axis refits only at rest |
| 2026-12-14 | Details: the cards alternate in shade, so Trend weight is raised like the first card; its header shows only the dates of the days the trend is made of, which fit between the title and the (i) |
| 2026-12-15 | Details: the Goal & Pace badge shows only the status, and the rate has its own row above the projections. The Calorie average captions break onto a second line by design ("Over target" / "since 1 Dec") |
| 2026-12-15 | History: a day's note, body fat and weigh-in count start at the left edge, under the date, instead of under the weight |
| 2026-12-15 | History redesigned: date tiles and day cards, month headers with averages, older months closed until tapped. No colouring of values over the target. The weigh-in count is gone from the list; the app's decimal comma and no thousands separator kept |
| 2026-12-15 | Body fat is written "18,0% bf" everywhere (History and the weigh-ins list); in History it sits on the same baseline as the weight and calories |
| 2026-12-15 | Entry redesign: the editor is a sheet with the keypad in Ocean colours, an = key, the note always shown with an × to clear it, and Delete beside Save when editing; the "last weight" and "already logged" lines are gone. Today's weigh-ins and calories are cards under a summary header, newest first. The snackbar is dark with an Undo pill on every screen |
| 2026-12-15 | Calculators (8.4): wait for a design; app keypad; target and what-if average from Home's interval up to Sunday; the reverse diet can step the daily target |
| 2026-12-16 | Settings redesigned: the goal card on the elevated surface with Change goal and End goal side by side, Trend, Calories and Data as cards under sky-blue headers, steppers whose number can still be typed, a slider and a switch in Ocean colours, and Data rows with icon badges. The goal form keeps its fields, restyled. The last old components are removed |
| 2026-12-16 | Calculators built (8.4), from the calculators redesign: a tab between Home and Graph with six tiles, each opening a sheet. A started reverse diet sets the daily target until its last step, with auto-adjust waiting; the diet break's weeks are remembered |
| 2026-12-16 | Reminder notifications dropped from the ideas: not wanted |
| 2026-12-16 | Saved foods built from the saved foods redesign: a Foods tab between Calculators and Graph, categories made by the user (one exists while a food is in it), and a picker in the calorie editor that adds a portion's calculation. Database version 4 and backup format version 4 add foods. The app starts without foods |
| 2026-12-16 | Open questions 2 and 3 settled: no other Libra features are needed, and the app is in English only |
| 2026-12-16 | Diet break target decided (8.4): a length in weeks, break calories typed or from the estimated burn, and a switch that makes them the daily target everywhere from the break date to its end, with a Diet break flag on Home's calorie card; one break, then back to normal |
| 2026-12-16 | Diet break target built: break length, break calories (typed or the estimated burn) and a switch in the calculator; a Diet break flag on Home's calorie card; each logged day of the calorie interval counts at the target it had |
| 2026-12-17 | Open question 1 settled: smoothing 7, prediction 14 and recent weighting 0 % are the defaults (5.2) |
| 2026-12-19 | Guessed calories (3.3): estimating a day from the burn and the weight was left out as too inexact. Entries and whole days can be marked as a guess instead; they count toward the week's budget but are left out of the burn and the averages. Database version 5 and backup format version 5 |
| 2026-12-19 | Daily backup (7.3): to a folder picked in Settings, once a day at a set time (04:00 at first), catching up after a missed day; the 7 newest kept (settable), failures shown in Settings and on Home. Backup files, exported ones too, are named by the date and time, and the oldest by that time are deleted first |
