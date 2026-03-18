/**
 * Atlas HTTPS Endpoints — typed CRUD layer
 *
 * Centralizza tutte le chiamate verso MongoDB Atlas App Services.
 * Ogni funzione è atomic: gestisce i suoi parametri e il tipo di risposta.
 * Il `atlasApi` axios instance porta già l'`api-key` nell'header.
 *
 * Quando EXPO_PUBLIC_MOCK=true, tutte le funzioni delegano al layer mock locale
 * simulando latenza di rete senza richiedere connessione al DB.
 */
import { Rating, SubjectInstance } from '../../types/schema';
import { atlasApi } from '../api';
import {
  mockCreateRating,
  mockDeleteRating,
  mockGetNoteWall,
  mockGetRatingsByGroup,
  mockGetSubjectById,
  mockGetSubjectsByGroup,
} from './mock';

const IS_MOCK = process.env.EXPO_PUBLIC_MOCK === 'true';

// ─── NoteWall item (vedi hook useNoteWall) ────────────────────────────────────
export interface NoteItem {
  _id: string;
  note: string;
  subjectName: string;
  isAnonymous: boolean;
  deviceID: string;
  createdAt: string;
}

// ─────────────────────────────────────────────────────────────────────────────
// SUBJECTS
// ─────────────────────────────────────────────────────────────────────────────

/** Lista tutti i SubjectInstance di un gruppo. */
export async function getSubjectsByGroup(groupID: string): Promise<SubjectInstance[]> {
  if (IS_MOCK) return mockGetSubjectsByGroup(groupID);
  const { data } = await atlasApi.get<SubjectInstance[]>(`/subjects`, {
    params: { groupID },
  });
  return data;
}

/** Recupera un singolo SubjectInstance per ID. */
export async function getSubjectById(subjectID: string): Promise<SubjectInstance> {
  if (IS_MOCK) return mockGetSubjectById(subjectID);
  const { data } = await atlasApi.get<SubjectInstance>(`/subjects/${subjectID}`);
  return data;
}

// ─────────────────────────────────────────────────────────────────────────────
// RATINGS
// ─────────────────────────────────────────────────────────────────────────────

/** Lista tutti i Rating di un gruppo. */
export async function getRatingsByGroup(groupID: string): Promise<Rating[]> {
  if (IS_MOCK) return mockGetRatingsByGroup(groupID);
  const { data } = await atlasApi.get<Rating[]>(`/ratings`, {
    params: { groupID },
  });
  return data;
}

/** Payload per creare un nuovo voto — senza _id e createdAt (generati da Atlas). */
export type CreateRatingPayload = {
  subjectID: string;
  /** Invia "Anonymous" se isAnonymous è true */
  deviceID: string;
  isAnonymous: boolean;
  scores: {
    cat1: number;
    cat2: number;
    hasBonus: boolean;
  };
  note: string;
};

/** Invia un nuovo voto a MongoDB Atlas. */
export async function createRating(payload: CreateRatingPayload): Promise<Rating> {
  if (IS_MOCK) return mockCreateRating(payload);
  const { data } = await atlasApi.post<Rating>(`/ratings`, payload);
  return data;
}

/** Elimina un voto per ID (solo il device autore può farlo). */
export async function deleteRating(ratingID: string): Promise<void> {
  if (IS_MOCK) return mockDeleteRating(ratingID);
  await atlasApi.delete(`/ratings/${ratingID}`);
}

// ─────────────────────────────────────────────────────────────────────────────
// NOTE WALL
// ─────────────────────────────────────────────────────────────────────────────

/** Feed globale anonimizzato per il Note Wall, filtrato per gruppo. */
export async function getNoteWall(groupID: string): Promise<NoteItem[]> {
  if (IS_MOCK) return mockGetNoteWall(groupID);
  const { data } = await atlasApi.get<NoteItem[]>(`/notes`, {
    params: { groupID },
  });
  return data;
}
