// ─── MongoDB Atlas Schema Types ───────────────────────────────────────────────

/**
 * Definisce un soggetto valutabile all'interno di un gruppo.
 * Le label personalizzano l'interfaccia di voto per ogni soggetto.
 */
export interface SubjectInstance {
  _id: string;
  name: string;
  /** Etichetta della prima categoria di valutazione (es: "Physique") */
  cat1_label: string;
  /** Etichetta della seconda categoria di valutazione (es: "Vibes") */
  cat2_label: string;
  /** Etichetta del bonus specifico del soggetto (es: "Carisma", "Stile") */
  bonus_label: string;
  groupID: string;
}

/**
 * Registra un singolo voto espresso da un device verso un SubjectInstance.
 */
export interface Rating {
  _id: string;
  subjectID: string;
  /**
   * ID del device autore del voto.
   * Se isAnonymous è true, viene inviato "Anonymous" al DB.
   */
  deviceID: string;
  isAnonymous: boolean;
  scores: {
    /** Punteggio cat1: float 0.0 – 5.0 */
    cat1: number;
    /** Punteggio cat2: float 0.0 – 5.0 */
    cat2: number;
    /** Bonus binario: 0 o 1 */
    hasBonus: boolean;
  };
  /** Commento testuale opzionale mostrato nel Note Wall */
  note: string;
  createdAt: string; // ISO 8601
}

/**
 * Calcola il punteggio totale secondo la formula di business:
 * Score = cat1 (0–5) + cat2 (0–5) + bonus (0/1) → range 0–11
 */
export function computeScore(scores: Rating['scores']): number {
  return scores.cat1 + scores.cat2 + (scores.hasBonus ? 1 : 0);
}
