# WeightCalTracker – granskning med AI-agent

WeightCalTracker är en Android-app (Kotlin, Jetpack Compose, Room, DataStore) för att logga vikt och kalorier. Den här filen dokumenterar en granskning av kodbasen som gjordes med en AI-agent (Claude Code) i tre kategorier. För varje kategori står vad agenten hittade och vilka commits som åtgärdar fynden.

| Kategori | Status | Commits med åtgärder |
|---|---|---|
| 1. Arkitektur | Granskad, 3 fynd åtgärdade | `7798d31`, `796a033`, `c9e608c` |
| 2. Säkerhet | Ej påbörjad | – |
| 3. Kodkvalitet | Ej påbörjad | – |

Varje commit-meddelande beskriver också fyndet det åtgärdar och vilken princip det gäller.

---

## 1. Arkitektur

### Hur granskningen gjordes
Kodbasen granskades mot de 16 arkitekturprinciper som står i [CLAUDE.md](CLAUDE.md) (avsnittet *Architecture principles*). Agenten sökte igenom alla Kotlin-filer under `app/src/main` efter importer mellan lagren, klockanrop, singletons, dispatchers och publika muterbara flöden. Den läste också alla ViewModels och de största composables. Radnumren nedan gäller koden före åtgärderna (commit `d64ce38`).

Sökvägar: `P` = `app/src/main/java/dev/nebojsadacevic/weightcaltracker`.

### Brott mot principerna

| # | Princip | Fynd | Var | Status |
|---|---|---|---|---|
| 1 | P12: inga globala muterbara singletons | `object Formats` har en `@Volatile var dates` som sätts globalt via `useDateLocale()` när appen startar. | `P/ui/Formats.kt:47`, `P/WeightCalApplication.kt:49` | Kvar |
| 2 | P11: bara `Today` läser klockan | `LocalDate.now()` anropas direkt i en composable för backupens filnamn. | `P/ui/settings/SettingsScreen.kt:108` | **Åtgärdat i `796a033`** |
| 3 | P11 | Editorn har en egen klocka (`LocalDateTime::now`) vid sidan av `Today`. | `P/ui/editor/EditorViewModel.kt:42` | **Åtgärdat i `796a033`** |
| 4 | P9: ViewModels skapas via `AppViewModels` | `DayViewModel` skapas inline i navigeringen, inte i fabriken. | `P/ui/AppRoot.kt:288`, `:300` | **Åtgärdat i `7798d31`** |
| 5 | P13: varje ViewModel har ett enhetstest | `DayViewModel` saknade test. | `P/ui/today/DayViewModel.kt` | **Åtgärdat i `7798d31`** |
| 6 | P5: regler ligger i `domain/` | `CALORIE_TARGET_RANGE` (en affärsregel) låg i `data/`, och klampningen gjordes i en ViewModel. | `P/data/SettingsRepository.kt:52`, `P/ui/today/TodayViewModel.kt:93` | **Åtgärdat i `c9e608c`** |
| 7 | P9: en ViewModel per skärm | Inställningsskärmen använder tre ViewModels och Details två. `StatisticsViewModel` delas av tre skärmar. | `P/ui/AppRoot.kt:279-285`, `:316-319` | Kvar |
| 8 | P7: composables varken räknar eller validerar | Textfält parsar och intervallkontrollerar inmatning, målformuläret validerar i composablen och kaloriringens förlopp räknas ut vid ritning. | `P/ui/stats/StatisticsScreen.kt:166-211`, `P/ui/goal/GoalCards.kt:93`, `P/ui/today/TodayScreen.kt:110` | Kvar |
| 9 | P7: composables får state och skickar händelser | `SettingsScreen`, `TrendSettings` och `CalorieSettings` tar emot hela ViewModels i stället för state och lambdas. | `P/ui/settings/SettingsScreen.kt:62-68`, `P/ui/stats/StatisticsScreen.kt:64,109` | Kvar |
| 10 | P6: ViewModels har inga egna affärsregler | Små regler i ViewModels: vad som händer med målet när automatiskt mål stängs av, och vad som sparas från editorn (uträkning och trimmad notering). | `P/ui/stats/StatisticsViewModel.kt:163-170`, `P/ui/editor/EditorViewModel.kt:216-219` | Kvar |
| 11 | P16: filer och composables går att läsa i ett svep | Stora filer: `DetailsScreen.kt` (643 rader), `WeightChart.kt` (570), `TodayScreen.kt` (478). | `P/ui/stats/`, `P/ui/chart/`, `P/ui/today/` | Kvar |

### I linje med principerna
- **P1–P2:** `domain/` importerar bara `kotlin.*`, `kotlinx.coroutines` och `java.*`, och inget från `data/` eller `ui/`.
- **P3–P4:** `ui/` når aldrig DAO:er, `AppDatabase`, Room eller DataStore. Entiteter och DAO:er stannar i `data/`, och repositories returnerar domänmodeller via `Mappers.kt`. `data/` importerar inget från `ui/`.
- **P5:** Statistik, trend, mål och beräknad förbränning är rena funktioner i `domain/` (`Statistics.kt`, `Trend.kt`, `Goal.kt`, `Burn.kt`, `ChartData.kt`).
- **P8:** Text och enheter formateras i `ui/Formats.kt` och `ui/UiText.kt`, aldrig i `domain/`.
- **P10:** Alla ViewModels exponerar läsbar `StateFlow`; den muterbara är privat.
- **P12 (i övrigt):** Alla beroenden skapas en gång i `WeightCalApplication` och skickas via konstruktorer. Inget DI-ramverk används.
- **P13–P15:** ViewModels testas med fakes, och varje domänfil med logik har test. Dispatchers, scopes och klocka är konstruktorparametrar.
- **P7 (positivt):** Editorns validering delegeras till `domain/NumberField`.

### Åtgärdat

**`7798d31` – Create the day lists' view model through AppViewModels** (fynd 4 och 5)
`DayViewModel` skapas nu av `AppViewModels`. Datumet läses från navigeringsargumentet via `SavedStateHandle`, och utan datum visas dagens lista. Det nya testet `DayViewModelTest` täcker dagens datum, ett givet datum, en tom dag och tolkningen av argumentet.

**`796a033` – Read the date and the time only through Today** (fynd 2 och 3)
`Today` har nu appens enda klocka. Datumet byts fortfarande bara vid `refresh()`, medan den nya `time()` läser klockslaget på nytt varje gång. Editorn tar tiden från `Today`, och `SettingsViewModel.exportFileName()` namnger backupen efter `Today`s datum. Nya tester täcker `time()` och filnamnet.

**`c9e608c` – Keep the calorie target's range in domain** (fynd 6)
`CALORIE_TARGET_RANGE` har flyttats till `domain/Burn.kt`. Där håller `calorieTarget()` själv ett automatiskt mål inom intervallet. Repositoryt och inställningsfältet läser konstanten från `domain/`. Ett nytt test täcker båda gränserna.

### Verifiering
- Varje commit byggdes och testades för sig med `./gradlew assembleDebug testUiTestUnitTest`. Slutläget kördes dessutom med `lintDebug` och `compileUiTestAndroidTestKotlin`: 286 enhetstester gick igenom, och lint gav inga nya varningar.
- Efter åtgärderna läser bara `ui/AppState.kt` (`Today`) klockan, och `ui/` importerar inte längre `CALORIE_TARGET_RANGE` från `data/`.
- UI-testerna på telefonen körs separat med `sandbox\update-test-install.ps1`.

### Kvar att åtgärda
Fynd 1 och 7–11. Föreslagen ordning: flytta inmatningsvalideringen och kaloriringens beräkning ut ur composables (8), ge Settings och Details en ViewModel var (7, 9), gör datumformaten i `Formats` icke-globala (1) och dela upp de största skärmfilerna per kort (11).

---

## 2. Säkerhet
*Ej påbörjad.*

---

## 3. Kodkvalitet
*Ej påbörjad.*
