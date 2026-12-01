---
name: rating-engine
description: Regole matematiche, modelli di dominio e stati della UI per il motore di valutazione 0-11 e le note sociali.
---

# Skill: Motore di Valutazione e Logica di Dominio

Usa questa specifica ogni volta che implementi calcoli di punteggio, form di inserimento o riepiloghi di valutazione.

## 1. Formula del Punteggio
Ogni singola valutazione (`Rating`) produce un punteggio totale su base **0–11**:

```kotlin
fun calculateSingleScore(
    cat1Score: Double, // Range: 0.0 .. 5.0 (step 0.5)
    cat2Score: Double, // Range: 0.0 .. 5.0 (step 0.5)
    hasBonus: Boolean  // +1.0 se true, 0.0 se false
): Double {
    val validatedCat1 = cat1Score.coerceIn(0.0, 5.0)
    val validatedCat2 = cat2Score.coerceIn(0.0, 5.0)
    val bonusValue = if (hasBonus) 1.0 else 0.0
    return validatedCat1 + validatedCat2 + bonusValue
}
```

## 2. Aggregazione nelle Classifiche di Gruppo
Per un `SubjectInstance` all'interno di un gruppo con $N$ valutazioni:
* **Punteggio Medio Totale:** somma di `totalScore` / $N$ (arrotondato a 1 decimale nella UI, es. `8.7 / 11`).
* **Media Categoria 1:** somma di `cat1Score` / $N$ (su base `5.0`).
* **Media Categoria 2:** somma di `cat2Score` / $N$ (su base `5.0`).
* **Percentuale Bonus:** `(conteggio hasBonus == true / N) * 100`.

## 3. Regole di Visibilità Autore (Anonimato)
* Nella **Classifica Personale** (filtrata per `device_id` locale), l'utente vede sempre tutti i propri voti, inclusi quelli inviati come anonimi (contrassegnati da un badge *"Voto Anonimo"*).
* Nel **Notes Wall** del gruppo:
  * Se `isAnonymous == true`: mostra `"Anonimo"` come autore e nascondi il `localNickname`.
  * Se `isAnonymous == false`: mostra `authorNickname` (fallback `"Membro del gruppo"` se vuoto).
