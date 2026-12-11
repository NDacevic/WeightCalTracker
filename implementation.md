# Implementation

## Vad identifierade agenten?

1. Återställning och sammanslagning av backup skrev poster och mål i två separata steg, så ett fel halvvägs kunde lämna data halvt återställd. Nu sker allt, även ångra, i en enda transaktion.
2. Magiska siffror och kopierade funktioner, till exempel omräkningar mellan kg och gram och kaloriberäkningar. De samlades på ett ställe.
3. Editorn läste om hela tabeller från databasen och filtrerade hela historiken vid varje tangenttryck, och statistiken räknades om helt vid varje drag i reglaget. Agenten hittade inga felaktiga sorteringar och bedömde att prestandan inte var akut.
4. Alla fem ViewModels skapades i huvudaktiviteten och skickades runt för hand, så en ändring på en skärm ritade om alla. Nu har varje skärm en egen ViewModel.
5. Tre nästan likadana kortkomponenter och andra dubblerade UI-delar slogs ihop till gemensamma komponenter.
6. All hårdkodad text flyttades till `strings.xml`, med pluralformer, och datum följer appens språk. Felmeddelanden från logiken blev typade fel som skärmarna översätter till text.

## Vad ville agenten göra som du stoppade och varför?

Inget, förbättringarna var sunda. Jag styrde i stället planen: jag valde de större alternativen och lade in en kommande UI-omdesign som nästa steg i projektplanen.

## Vad missade den?

Agenten visste inte att Android slår ihop flera mellanslag i strängresurser, så ett UI-test föll och fick rättas i en egen commit. Analysen missade också ett test som aldrig kördes (saknad `@Test`) och ett grammatikfel ("only 1 are logged"), men båda hittades under implementationen.

## Är projektet körbart efter implementationen?

Ja. Efter varje fas kördes 213 enhetstester och lint, därefter alla UI-tester på telefonen och några manuella kontroller, till exempel att återställa en backup och ångra. Två testfel berodde inte på koden och gick igenom vid omkörning.
