---
name: rating-engine
description: Regole matematiche, modelli di dominio e regole di anonimato del motore di valutazione (media delle categorie + bonus).
---

# Skill: Motore di Valutazione e Logica di Dominio

Usa questa specifica ogni volta che implementi calcoli di punteggio, form di inserimento o riepiloghi di valutazione.
L'implementazione di riferimento è `app/src/main/java/com/rankly/app/domain/ScoreEngine.kt` (coperta da test JUnit).

## 1. Configurazione del gruppo
Scelta dall'Amministratore alla creazione (`FriendGroup` / tabella `groups`):
* **Categorie:** da 1 a 5 nomi (`categories`), tutte sulla stessa scala.
* **Scala:** ogni categoria va da `0` a `scoreMax` (intero tra 1 e 100) a passi di `scoreStep` (`0.5` oppure `1`).
* **Bonus:** da 0 a 3 (`bonuses`), ognuno con `name` e `value` (da `0.5` a `scoreMax`, passi di `0.5`). Con 0 bonus il bonus è disattivato.
* **Blocco della struttura:** dopo il primo voto nel gruppo non si possono più cambiare numero di categorie, scala, passo, numero e valore dei bonus (`GroupRules.isStructureChanged`). I nomi restano sempre modificabili e valgono per tutti i soggetti del gruppo.

## 2. Formula del Punteggio
Ogni singola valutazione (`Rating`) contiene `scores` (allineati per indice alle categorie) e `awardedBonuses` (indici dei bonus assegnati):

```kotlin
// Voto: media delle categorie (i bonus NON fanno media)
val base = scores.map { it.coerceIn(0.0, scoreMax) }.average()
// Bonus: sommati dopo la media, indici duplicati o non validi ignorati
val bonus = awardedBonuses.toSet().filter { it in bonuses.indices }.sumOf { bonuses[it].value }
// Totale
val total = base + bonus            // massimo = scoreMax + somma di tutti i bonus
```

Esempio: scala 0–10, Recitazione 8 e Carisma 9, bonus "Iconico" +1 → **Voto 8,5**, **Totale 9,5 / 11**.
Gli slider arrotondano al passo con `ScoreEngine.snap` (arrotondamento "half up", mai troncamento).

## 3. Aggregazione nelle Classifiche di Gruppo
Per un soggetto con $N$ valutazioni (calcolo lato app, `ScoreEngine.subjectStats`):
* **Totale medio:** somma dei `total` / $N$ (1 decimale nella UI, es. `9,5 / 11`). È il valore usato per la classifica.
* **Voto medio:** somma dei `base` / $N$ (su `scoreMax`).
* **Media per categoria:** media dei punteggi di quella categoria (su `scoreMax`).
* **Frequenza bonus:** `(voti che assegnano il bonus / N) * 100` per ciascun bonus.
* **Ordinamento:** Totale medio decrescente, poi numero di voti, poi nome; i soggetti senza voti restano in fondo senza posizione.

## 4. Regole di Visibilità Autore (Anonimato)
* Un voto anonimo salva `device_id` (per l'upsert) ma **mai** `author_nickname`.
* Nelle statistiche personali (filtrate per `device_id` locale), l'utente vede sempre tutti i propri voti, inclusi quelli anonimi (badge *"Voto Anonimo"*).
* Nel **Social Notes Wall** del gruppo:
  * Se `isAnonymous == true`: mostra `"Utente Anonimo"` con avatar generico.
  * Se `isAnonymous == false`: mostra `authorNickname` (fallback `"Membro del gruppo"` se vuoto).
* Nella barra partecipanti i membri anonimi (`group_members.is_anonymous`) non mostrano né nickname né avatar.
