# Uppgift 2 – granskning av WeightCalTracker med AI-agent

WeightCalTracker är en Android-app (Kotlin, Jetpack Compose, Room, DataStore) för att logga vikt och kalorier. En AI-agent (Claude Code) granskade kodbasen i tre kategorier och åtgärdade fynd i varsin commit. Varje commit-meddelande beskriver fyndet det åtgärdar.

| Kategori | Fynd | Åtgärdade | Commits |
|---|---|---|---|
| 1. Arkitektur | 11 | 3 | `7798d31`, `796a033`, `c9e608c` |
| 2. Säkerhet | 8 | 5 | `9c13c89`, `a60782a`, `22490d5`, `9c6f405`, `d80a595` |
| 3. Kodkvalitet | 5 | 4 | `4e82477`, `909b1e6`, `76bbe6b`, `cef80c1` |

Radnumren gäller koden innan respektive fynd åtgärdades.

---

## 1. Arkitektur

**Metod:** Koden jämfördes med de 16 arkitekturprinciperna i [CLAUDE.md](CLAUDE.md). Agenten sökte efter importer mellan lagren, klockanrop, singletons och publika muterbara flöden, och läste alla ViewModels.

**Fynd**

| # | Princip | Fynd | Var | Åtgärd |
|---|---|---|---|---|
| A1 | P12 Inga globala singletons | `Formats` har ett globalt muterbart datumformat | `Formats.kt:47` | – |
| A2 | P11 Bara `Today` läser klockan | `LocalDate.now()` anropas i en composable | `SettingsScreen.kt:108` | `796a033` |
| A3 | P11 | Editorn har en egen klocka | `EditorViewModel.kt:42` | `796a033` |
| A4 | P9 ViewModels via fabriken | `DayViewModel` skapas utanför `AppViewModels` | `AppRoot.kt:288` | `7798d31` |
| A5 | P13 Varje ViewModel testas | `DayViewModel` saknade test | `DayViewModel.kt` | `7798d31` |
| A6 | P5 Regler i `domain/` | Kalorimålets intervall låg i `data/` | `SettingsRepository.kt:52` | `c9e608c` |
| A7 | P9 En ViewModel per skärm | Inställningsskärmen använder tre ViewModels | `AppRoot.kt:279` | – |
| A8 | P7 Composables räknar inte | Validering och beräkningar sker i composables | `StatisticsScreen.kt:166`, `TodayScreen.kt:110` | – |
| A9 | P7 State in, händelser ut | Composables får hela ViewModels | `SettingsScreen.kt:62` | – |
| A10 | P6 ViewModels utan affärsregler | Små regler ligger i ViewModels | `StatisticsViewModel.kt:163` | – |
| A11 | P16 Läsbara filer | Mycket stora filer (upp till 643 rader) | `DetailsScreen.kt`, `WeightChart.kt` | – |

**I linje:** Lagren är rena: `domain/` är ren Kotlin, och `ui/` når aldrig Room eller DataStore. Beräkningarna är rena funktioner, ViewModels exponerar läsbar `StateFlow`, beroenden skickas via konstruktorer, och domänlogiken är testad.

**Åtgärder**
- **`7798d31`:** `DayViewModel` skapas av `AppViewModels` och har fått ett eget test.
- **`796a033`:** All tid och alla datum läses via `Today`.
- **`c9e608c`:** `CALORIE_TARGET_RANGE` har flyttats till `domain/`, som också håller målet inom intervallet.

---

## 2. Säkerhet

**Metod:** Agenten sökte efter hårdkodade hemligheter, saknad inputvalidering, injection, känsliga data i loggar och osäkra standardvärden. Den gick igenom koden, manifestet, byggfilerna och git-historiken. Ett tillfälligt test bekräftade fynd S1: en manipulerad backup med negativ vikt och −5 kcal återställdes utan fel.

**Fynd**

| # | Allvar | Fynd | Var | Åtgärd |
|---|---|---|---|---|
| S1 | Medel | En backup återställdes utan intervallkontroll | `Backup.kt:105` | `9c13c89` |
| S2 | Medel | Appen med riktiga hälsodata var debugbar, så databasen kunde läsas via adb | `build.gradle.kts:53` | `d80a595` |
| S3 | Låg | CSV-injection: fält i backupen kunde köras som formler i ett kalkylprogram | `Csv.kt:8` | `22490d5` |
| S4 | Låg | Anteckningar hade ingen längdgräns | `EditorScreen.kt:294`, `LibraImport.kt:75` | `a60782a` |
| S5 | Låg | Systemets felmeddelanden visades för användaren | `SettingsViewModel.kt:161` | `9c6f405` |
| S6 | Info | Databasen lagras okrypterad, vilket dämpas av appens sandlåda | `Database.kt:248` | Accepterat |
| S7 | Info | Andra appar kan öppna editorn, men inget sparas utan användaren | `MainActivity.kt:44` | Accepterat |
| S8 | Låg | Sandlådeskriptet skriver ut editorns lösenord | `start.ps1:50` | Accepterat |

**I linje:**
- **Hemligheter:** Inga i kod eller historik; signeringsnyckeln ligger i en gitignorerad fil.
- **Injection:** All SQL använder parametrar, och inga kommandon körs.
- **Zip-filer:** De skrivs aldrig till disk, så path traversal är inte möjligt, och storleken är begränsad.
- **Loggning och standardvärden:** Ingen loggning, `allowBackup="false"` och inga behörigheter.

**Åtgärder**
- **`9c13c89`:** Varje återställd rad kontrolleras mot appens gränser (`domain/Validity.kt`). En ogiltig rad gör att ingenting återställs.
- **`a60782a`:** Anteckningar får högst 1000 tecken.
- **`22490d5`:** Fält som kan bli formler får en inledande apostrof, som tas bort vid återställning (backupformat 3).
- **`9c6f405`:** Fel visas med appens egna texter.
- **`d80a595`:** Bygget som installeras på telefonen är inte längre debugbart. Testappen är det fortfarande.

---

## 3. Kodkvalitet

**Metod:** Agenten letade efter funktioner som gör mer än en sak, otydliga namn, saknad felhantering för externa anrop och svårläst kod. Ett skript mätte funktionernas längd, och alla anrop till Room och DataStore gicks igenom. De fem allvarligaste problemen valdes ut efter vad de kan kosta användaren.

**Fynd**

| # | Kategori | Problem | Var | Åtgärd |
|---|---|---|---|---|
| K1 | Felhantering | En skadad inställningsfil kraschade appen vid varje start | `SettingsRepository.kt:54` | `4e82477` |
| K2 | Felhantering | Skrivningar till databasen saknade felhantering; full lagring kraschade appen | `EditorViewModel.kt:264`, `GoalViewModel.kt:57` | `909b1e6` |
| K3 | Gör mer än en sak | `WeightChart` (148 rader) och `MainScreens` (186 rader) skötte state, gester, layout och navigering | `WeightChart.kt:120`, `AppRoot.kt:161` | `76bbe6b` |
| K4 | Namngivning | `recentWeight` var en viktning, inte en vikt; `StatSettings` och `stats` var vaga; `AppState.kt` innehöll ingen `AppState` | `Trend.kt:10`, `AppState.kt` | `cef80c1` |
| K5 | Svårläst | Layouten mäter med magiska index utan förklaring | `DetailsScreen.kt:603` | – |

**Åtgärder**
- **`4e82477`:** Oläsbara inställningar ger standardvärden, och en skadad fil ersätts. Vikt- och kaloridata berörs inte.
- **`909b1e6`:** Misslyckade skrivningar visar ett meddelande i stället för att krascha. Editorn behåller det inskrivna värdet.
- **`76bbe6b`:** Gesterna har flyttats till `ChartGestures.kt`, och `MainScreens` är uppdelad i topprad, bottenrad och navigering.
- **`cef80c1`:** Namnen är nu `weighting` och `TrendSettings`, och `Today` och `LogStore` har fått egna filer. Lagrad data påverkas inte.

---

## Verifiering

- **Enhetstester:** Varje åtgärd har egna tester. Alla 303 enhetstester går igenom, och varje commit i arkitekturdelen byggdes och testades för sig.
- **Bygge och lint:** Bygget lyckas, och lint ger inga nya varningar.
- **UI-tester:** De körs på telefonen med `sandbox\update-test-install.ps1`.
