# WeightCalTracker – granskning med AI-agent

WeightCalTracker är en Android-app (Kotlin, Jetpack Compose, Room, DataStore) för att logga vikt och kalorier. Den här filen dokumenterar en granskning av kodbasen som gjordes med en AI-agent (Claude Code) i tre kategorier. För varje kategori står vad agenten hittade och vilka commits som åtgärdar fynden.

| Kategori | Status | Commits med åtgärder |
|---|---|---|
| 1. Arkitektur | Granskad, 3 fynd åtgärdade | `7798d31`, `796a033`, `c9e608c` |
| 2. Säkerhet | Granskad, 5 fynd åtgärdade | `9c13c89`, `a60782a`, `22490d5`, `9c6f405`, `d80a595` |
| 3. Kodkvalitet | Granskad, 4 av 5 fynd åtgärdade | `4e82477`, `909b1e6`, `76bbe6b`, `cef80c1` |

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
- Efter åtgärderna läser bara `Today` klockan (då i `ui/AppState.kt`, numera `ui/Today.kt`), och `ui/` importerar inte längre `CALORIE_TARGET_RANGE` från `data/`.
- UI-testerna på telefonen körs separat med `sandbox\update-test-install.ps1`.

### Kvar att åtgärda
Fynd 1 och 7–11. Föreslagen ordning: flytta inmatningsvalideringen och kaloriringens beräkning ut ur composables (8), ge Settings och Details en ViewModel var (7, 9), gör datumformaten i `Formats` icke-globala (1) och dela upp de största skärmfilerna per kort (11).

---

## 2. Säkerhet

### Hur granskningen gjordes
Agenten sökte efter fem saker:
- hårdkodade hemligheter
- saknad inputvalidering
- injection (SQL, kommandon, path traversal)
- känsliga data i loggar
- osäkra standardvärden

Genomgången omfattade appkoden, manifestet, byggfilerna, sandlådeskripten och git-historiken. Agenten läste dessutom all kod som tar emot data utifrån: backup-återställningen, Libra-importen och filhanteringen. Att backupen saknade intervallkontroll bekräftades med ett tillfälligt test: en manipulerad backup med negativ vikt, 999,9 % kroppsfett, −5 kcal och en anteckning på 5 miljoner tecken återställdes utan fel. Radnumren nedan gäller koden före åtgärderna (commit `3536627`).

Sökvägar: `P` = `app/src/main/java/dev/nebojsadacevic/weightcaltracker`.

### Fynd

| # | Allvar | Område | Fynd | Var | Status |
|---|---|---|---|---|---|
| S1 | Medel | Saknad inputvalidering | En backup återställdes utan intervallkontroll. Bara formatet kontrollerades, så editorns gränser kunde kringgås (vikt 1–500 kg, kroppsfett 1–75 %, kalorier 0–50 000, målets takt 0,1–2 kg/vecka). | `P/data/Backup.kt:105-131` | **Åtgärdat i `9c13c89`** |
| S2 | Medel | Osäkert standardvärde | Appen med de riktiga hälsodata installerades som ett debugbart bygge (`installDebug`). Den som har adb-åtkomst till telefonen kan då läsa databasen med `run-as`. | `app/build.gradle.kts:53-55`, `sandbox/update-test-install.ps1:148` | **Åtgärdat i `d80a595`** |
| S3 | Låg | Injection (CSV) | Fält i backupens CSV-filer som börjar med `=`, `+`, `-` eller `@` neutraliserades inte. En anteckning kan komma från en Libra-fil som någon annan har skapat, och den körs som formel om CSV-filen öppnas i ett kalkylprogram. | `P/data/Csv.kt:8`, `P/data/LibraImport.kt:75` | **Åtgärdat i `22490d5`** |
| S4 | Låg | Saknad inputvalidering | Anteckningar hade ingen längdgräns i editorn, i Libra-importen eller i backupen. Det enda taket var filgränsen på 20 MB. | `P/ui/editor/EditorScreen.kt:294`, `P/data/LibraImport.kt:75`, `P/data/Backup.kt:109` | **Åtgärdat i `a60782a`** |
| S5 | Låg | Känsliga data i meddelanden | Undantagens egna meddelanden visades för användaren och kunde avslöja sökvägar och interna detaljer. | `P/ui/settings/SettingsViewModel.kt:161`, `P/data/Backup.kt:152` | **Åtgärdat i `9c6f405`** |
| S6 | Info | Osäkert standardvärde | Databasen och inställningarna lagras okrypterade. Det dämpas av appens sandlåda och `allowBackup="false"`. | `P/data/Database.kt:248` | Accepterat |
| S7 | Info | Osäkert standardvärde | `MainActivity` är exporterad (det krävs för startikonen), så andra appar kan öppna editorn via genvägarnas actions. Inget sparas utan att användaren gör det själv. | `P/MainActivity.kt:44` | Accepterat |
| S8 | Låg | Utvecklingsverktyg | Sandlådans editorlösenord skrivs ut i konsolen, och workspace trust är avstängd. Porten publiceras bara till 127.0.0.1. | `sandbox/start.ps1:50`, `sandbox/start-editor.sh:17` | Accepterat |

### I linje
- **Hårdkodade hemligheter:**
  - Inga hittades. Signeringsnyckeln och lösenorden läses från `keystore.properties`, som tillsammans med `*.jks` är gitignorerad (`.gitignore:13-17`, `app/build.gradle.kts:12-17`).
  - `PLAN.md` innehåller bara platshållare.
  - Historiken är kontrollerad: den enda borttagna konfigurationsfilen innehöll bara proxyinställningar.
- **SQL-injection:** Alla Room-frågor använder parametrar (`P/data/Database.kt:70-195`). Migreringarna är statisk SQL, och `RawQuery` används inte.
- **Kommandoinjection:** Ingen `Runtime.exec` eller `ProcessBuilder`. Uträkningar i fälten tolkas av en egen parser med längdgräns (`P/domain/Expression.kt:22`), inte med `eval`.
- **Path traversal och zip-bomber:**
  - Zip-filnamnen används bara som nycklar i en map och skrivs aldrig till disk (`P/data/Backup.kt:147`).
  - Den uppackade storleken är begränsad till 20 MB (`P/data/Backup.kt:144`).
  - Filer öppnas bara via URI:er som användaren själv valt.
- **Loggar:** Ingen `Log`, `println` eller `printStackTrace` i appkoden.
- **Standardvärden:**
  - `allowBackup="false"`, och reglerna för dataexport utesluter allt.
  - Manifestet begär inga behörigheter, inte ens internet.
  - Libra-importen kontrollerade redan vikt och kroppsfett.

### Åtgärdat

**`9c13c89` – Restore only values the app allows from a backup** (S1)
Den nya filen `domain/Validity.kt` samlar gränserna som varje sparad post följer, hämtade från editorns och målformulärets regler. `Backup.read` kontrollerar varje rad mot dem. En rad utanför gränserna räknas som en skadad rad, och då återställs ingenting.

**`a60782a` – Limit notes to 1000 characters** (S4)
`MAX_NOTE_LENGTH` (1000 tecken) ligger i `domain/`:
- editorn behåller de första 1000 tecknen
- Libra-importen behåller början av en längre anteckning
- en backup-rad med längre anteckning räknas som skadad

**`22490d5` – Keep backup fields from running as spreadsheet formulas** (S3)
`Csv.protect` lägger en inledande apostrof på fält som kan tolkas som formler, som OWASP rekommenderar. `Csv.unprotect` tar bort den vid återställning. Backupformatet blev version 3; version 1 och 2 läses som förut. `PLAN.md` 7.2 beskriver det nya formatet.

**`9c6f405` – Show file problems in the app's words, never the system's** (S5)
Skärmens egna fel (filen kan inte öppnas eller skrivas, filen är för stor) är nu en `FileProblem` med en strängresurs. Alla andra fel visar en fast text i stället för systemets meddelande. En skadad zip-fil sparar inte längre systemets orsak.

**`d80a595` – Stop the installed debug build from being debuggable** (S2)
Debug-bygget, som installeras på telefonen, är inte längre debugbart. Testappen `uiTest` (separat app-id med testdata) förblir debugbar, så UI-testerna körs som förut. De sammanslagna manifesten bekräftar ändringen. Commiten ändrar `app/build.gradle.kts` på uttrycklig begäran.

### Verifiering
- Varje åtgärd har egna enhetstester. Totalt 297 enhetstester gick igenom.
- `assembleDebug`, `lintDebug` (inga nya varningar) och `compileUiTestAndroidTestKotlin` lyckades.
- UI-testerna på telefonen körs separat med `sandbox\update-test-install.ps1`.

### Att tänka på
- En backup som gjorts med den nya versionen (format 3) kan inte läsas av en äldre version av appen.
- En äldre backup återställs bara om alla värden håller sig inom gränserna. Värden som gjorts i appen gör det, utom en eventuell anteckning över 1000 tecken.

---

## 3. Kodkvalitet

### Hur granskningen gjordes
Agenten letade efter fyra saker:
- funktioner som gör mer än en sak
- otydlig namngivning
- saknad felhantering för externa anrop
- kod som är svår att läsa utan kommentarer

Ett skript mätte längden på alla funktioner. Agenten sökte upp varje anrop till Room och DataStore och kontrollerade om fel fångas, gick igenom namnen på klasser, variabler och filer, och läste de mest täta algoritmerna. Därefter valdes de fem allvarligaste problemen, rangordnade efter vad de kan kosta användaren. Radnumren gäller koden före åtgärderna (commit `bfc6fba`).

Sökvägar: `P` = `app/src/main/java/dev/nebojsadacevic/weightcaltracker`.

### De fem allvarligaste problemen

| # | Kategori | Problem | Var | Status |
|---|---|---|---|---|
| K1 | Saknad felhantering för externa anrop | Läsningen av DataStore saknade felhantering. Alla flöden var `store.data.map { … }` utan `.catch`, och `preferencesDataStore` saknade `corruptionHandler`. En skadad inställningsfil fick appen att krascha vid varje start, och den enda utvägen, att rensa appens data, raderar även vikt- och kaloriloggen. | `P/data/SettingsRepository.kt:54-92`, `:114` | **Åtgärdat i `4e82477`** |
| K2 | Saknad felhantering för externa anrop | Skrivningar till Room och DataStore saknade felhantering: spara och ta bort i editorn, mål, inställningar och ångra. Om lagringen är full kraschar appen, och det inskrivna värdet går förlorat. | `P/ui/editor/EditorViewModel.kt:264`, `P/ui/goal/GoalViewModel.kt:57,62`, `P/ui/stats/StatisticsViewModel.kt:162-199`, `P/ui/UndoMessages.kt:24` | **Åtgärdat i `909b1e6`** |
| K3 | Funktioner som gör mer än en sak | `WeightChart` (148 rader) höll state, hade en egen gestigenkänning på 70 rader, animerade och lade ut två diagram. `MainScreens` (186 rader) skötte navigering, skärmtitlar, topprad, bottenrad och åtta skärmar. | `P/ui/chart/WeightChart.kt:120`, `P/ui/AppRoot.kt:161` | **Åtgärdat i `76bbe6b`** |
| K4 | Otydlig namngivning | `recentWeight` är en viktning (0–100 %), inte en kroppsvikt, men läses lätt som det. `StatSettings` innehöll bara trendinställningar. `stats` betydde två olika typer. Filen `AppState.kt` innehöll ingen `AppState`. `LogRepository` hette bara `repository`. | `P/domain/Trend.kt:10,16`, `P/ui/today/TodayViewModel.kt:68`, `P/ui/settings/SettingsScreen.kt:65`, `P/ui/AppState.kt`, `P/WeightCalApplication.kt:29` | **Åtgärdat i `cef80c1`** |
| K5 | Svår att läsa utan kommentarer | Layouten i `CardHeader` mäter `measurables[2]`, `[0]` och `[1]` med magiska index, i en annan ordning än innehållet deklareras, och räknar ut placeringen utan förklaring. | `P/ui/stats/DetailsScreen.kt:603-621` | Kvar |

Värt att nämna, men inte bland de fem: `EditorViewModel.saveWeight` och `SettingsViewModel.work` gör flera saker var, men är korta och läsbara. Trendformeln och gesthanteringen är däremot välkommenterade.

### Åtgärdat

**`4e82477` – Open with default settings when the settings file cannot be read** (K1)
När inställningsfilen inte går att läsa (`IOException`) används standardvärden. En skadad fil ersätts av en tom (`resetDamagedSettings`), vilket bara återställer inställningarna; vikt- och kaloridata påverkas inte. Ett test bekräftar att samma skadade fil utan hanteraren ger `CorruptionException`.

**`909b1e6` – Say when a change cannot be saved instead of crashing** (K2)
`UndoMessages` heter nu `AppMessages`, och ångra är valfritt i ett meddelande. Den nya funktionen `AppMessages.attempt` kör en skrivning och visar "Not saved. The phone's storage may be full." om den misslyckas. Editorn förblir då öppen med det inskrivna värdet, och reglaget för viktning går tillbaka till det sparade värdet. Ett ångra som misslyckas säger det.

**`76bbe6b` – Split the chart's gestures and the main screens' frame into parts** (K3)
- Gesterna ligger nu i `ui/chart/ChartGestures.kt` (`Modifier.chartGestures`); glidningen efter ett svep är en egen funktion. `WeightChart` krympte från 148 till 91 rader.
- `MainScreens` (39 rader) håller nu bara state och ramen; `MainTopBar`, `MainNavBar`, `MainNavHost` och `detailTitle` sköter var sin del.

**`cef80c1` – Give the trend settings and a few other things clearer names** (K4)
- `recentWeight` heter nu `weighting`, och `StatSettings` heter `TrendSettings`.
- Sektionerna i inställningarna heter `TrendSettingsSection` och `CalorieSettingsSection`, så att de inte längre krockar med andra klassnamn.
- `stats` heter nu `trendSettings` eller `statistics`, beroende på typ.
- Appens `repository` heter `entries`.
- `AppState.kt` är uppdelad i `Today.kt` och `LogStore.kt`.

Lagrad data påverkas inte: DataStore-filen och nyckeln behåller sina gamla namn (`stat_settings`, `recent_weight`).

### Verifiering
- Nya enhetstester täcker oläsbara och skadade inställningar, misslyckade skrivningar i editorn, målen och inställningarna, samt ett misslyckat ångra. Totalt gick 303 enhetstester igenom.
- `assembleDebug`, `lintDebug` (inga nya varningar) och `compileUiTestAndroidTestKotlin` lyckades.
- Gesterna i diagrammet täcks av UI-testerna (svep och nyp), som körs på telefonen med `sandbox\update-test-install.ps1`.

### Kvar
- **K5:** `CardHeader` behöver namngivna mätvärden i stället för index, och kommentarer som förklarar placeringen.
- **Läsfel:** fel vid läsning av databasen (editorns inläsning och `LogStore`) hanteras fortfarande inte. Appen kan inte fungera utan sin databas.
