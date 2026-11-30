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
- Food database, barcode scanning, per-meal logging
- Ads, analytics

## 3. Features

### 3.1 First usable version

**Logging**
- Add a weight (kg) with a date and time. Several weigh-ins per day are allowed.
- Optional note on a weigh-in
- Optional body fat (%) on a weigh-in, for occasional use
- Add calories (kcal) as **one total per day**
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
- Charts: weigh-ins, trend line, goal line, projection, daily calories
- Estimated maintenance calories (5.6) and suggested daily intake for the current goal
- Weekly and monthly summaries
- Body fat trend and statistics
- Reminder notification (for example, morning weigh-in)
- Home screen widget for quick entry
- Health Connect integration (read weight from a smart scale)
- Automatic scheduled backup

## 4. Math input

Number fields behave like a spreadsheet cell, without the leading `=`.

| Typed | Shown |
|---|---|
| `450+620+300` | 1370 |
| `2*180+95` | 455 |
| `(600+250)/2` | 425 |

- Supports `+ − × ÷`, parentheses and the usual operator precedence.
- The result is previewed while typing. After saving, the **result** is shown, not the typed text.
- The typed expression is stored too. Editing a day shows it again, so `+350` can be appended after another meal **(proposed)**.
- Both `.` and `,` work as the decimal separator; no thousands separators **(proposed)**.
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
- Calorie statistics exclude today, because its total may still grow.

### 5.2 Adjustable settings
| Setting | Controls | Range | Default **(proposed)** |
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

### 5.6 Estimated maintenance calories (later)

```
maintenance ≈ average daily intake − (change in trend weight in kg × 7700) / days
```

The period runs from `earlier` to `latest` (5.5), and the intake is the average of the calorie values logged in it. The 7700 kcal per kg figure is a rule of thumb, and the result is only as good as the calorie logging.

## 6. Goals

### 6.1 Setting a goal
| Intention | Settings |
|---|---|
| **Lose** | target weight, planned rate (kg per week) |
| **Gain** | target weight, planned rate (kg per week) |
| **Maintain** | target weight, allowed range (default ±1 kg) |

- One active goal at a time, with a start date. The starting weight is the trend weight on that date.
- Earlier goals are kept, so changing intention does not rewrite history **(proposed)**.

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
- Importing the same file twice must not create duplicates.
- There is no calorie data to import.

### 7.2 App backup
One ZIP file with CSV files for weigh-ins, calories (including expressions) and goals **(proposed)**.

### 7.3 Keeping data safe
The data only exists on the phone, so:
- Uninstalling the app deletes its data.
- Updates keep the data only if the application ID and signing key stay the same. **Settle both before logging real data.**
- Back up the signing keystore somewhere outside this project, and do not commit it.
- Every database schema change needs a Room migration (no destructive fallback).
- The template has Android's automatic backup enabled, which may copy app data to your Google account. Decide whether to keep it.

## 8. Screens and UX

### 8.1 Screens

| Screen | Contents |
|---|---|
| **Today** (home) | Today's weight and calories, quick entry, trend weight, weekly rate, goal status |
| **History** | Days listed newest first; tap to edit |
| **Statistics** | Smoothing, prediction and weighting controls, averages, rate of change, projections; charts later |
| **Goal** | Set intention and targets, detailed comparison |
| **Settings** | Import/export, smoothing, prediction and weighting |

Bottom navigation between the main screens; Settings reached from the top bar. Dark theme follows the system.

### 8.2 UX priorities **(proposed)**

**Fast entry**
- Logging a weight from the home screen takes: tap the weight card, type, save.
- The keypad opens immediately, with no extra tap on a text field.
- Date and time default to now. Another day can be picked from the same sheet.
- The weight field starts with the last weight selected: type to replace it, or nudge it by ±0.1.
- Opening today's calories places the cursor after the existing expression, ready for `+350`.
- Long-pressing the app icon offers *Add weight* and *Add calories*.

**Occasional values stay out of the way**
- Body fat is added with one tap in the weight sheet. It adds no steps when left out, and starts empty every time.

**Comfortable to use**
- Keypad and Save button sit at the bottom, reachable with one thumb.
- Large touch targets and light vibration on key presses.

**Hard to make mistakes**
- Saving and deleting can be undone.
- A weight far from the last one asks for confirmation (catches typos).
- Today screen shows clearly what has and has not been logged today.

**Easy to tune**
- Smoothing and prediction can be stepped by one or typed directly, with results updating on the same screen.
- The weighting slider shows the trend weight changing as it is dragged.

**Easy to look back**
- History rows show weight, trend, calories, and body fat and note when present.
- Tapping an empty value in History fills it in.
- With ten years of data, History needs a quick jump to a month and year.

## 9. Technical design

### 9.1 Current project state
The Android Studio template app, with project setup done:

| Item | Value |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Android Gradle Plugin / Gradle | 9.5.3 / 9.6.0 |
| Kotlin | 2.2.10 |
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
| Database | Room (SQLite) | Reliable, supports schema migrations |
| Settings | DataStore | Smoothing, prediction, weighting and other preferences |
| Navigation | Navigation Compose | Standard |
| Dependency injection | Manual | A DI framework is unnecessary at this size |
| Expression evaluator | Own small parser | Little code, easy to test |
| Charts | Compose Canvas or a library such as Vico | Decide at the charts milestone |

### 9.3 Package layout
```
data/      database, DAOs, repository, import/export
domain/    models, statistics, goals, expression parser (plain Kotlin)
ui/        today/, history/, stats/, goal/, settings/, keypad/, theme/
```

### 9.4 Data model
```
weight_entry
  id              primary key
  measured_at     local date and time
  date            epoch day, indexed
  weight_grams    integer (avoids rounding errors)
  expression      text, optional
  body_fat        percent, optional
  note            text, optional

calorie_day
  date            epoch day, primary key
  kcal            integer (result)
  expression      text (as typed)

goal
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
- Migration tests once the schema changes.
- Manual testing on the OnePlus 13.

### 9.6 Installing on the phone
1. On the phone, enable Developer options (tap **Build number** seven times under *About device*).
2. Turn on **USB debugging** (or Wireless debugging).
3. Connect the phone, accept the prompt, and press **Run** in Android Studio.

For command-line builds, `JAVA_HOME` has to be set first (Java is not currently on the PATH; Android Studio ships its own JDK). In PowerShell:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug testDebugUnitTest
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
- [ ] **M1 – Logging:** database, expression parser and keypad, Today screen, History with edit/delete. Try the entry flows on the phone and adjust them before moving on.
- [ ] **M2 – Import and backup:** Libra import, app export and import (start logging real data after this)
- [ ] **M3 – Statistics:** trend, averages, rate of change, projections, smoothing, prediction and weighting settings
- [ ] **M4 – Goals:** set intention, compare progress
- [ ] **M5 – Charts**
- [ ] **M6 – Extras:** picked from 3.2

### Open questions
| # | Question | Current default |
|---|---|---|
| 1 | Starting settings for smoothing, prediction and weighting? | 7, 14 and 0 % |
| 2 | Which other Libra features matter to you? | None listed |
| 3 | App language? | English |
| 4 | Allow Google automatic backup? | Undecided |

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
