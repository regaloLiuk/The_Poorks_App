/**
 * Mock data layer — attivo quando EXPO_PUBLIC_MOCK=true
 *
 * Simula latenza di rete (~400ms) per riprodurre comportamento reale.
 * I dati sono stateful in-memory: createRating / deleteRating modificano
 * gli array locali in modo che la UI si aggiorni correttamente.
 */
import type { Rating, SubjectInstance } from '../../types/schema';
import type { CreateRatingPayload, NoteItem } from './endpoints';

// ─── Dataset ───────────────────────────────────────────────────────────────────

const MOCK_SUBJECTS: SubjectInstance[] = [
  {
    _id: 'sub_001',
    name: 'Marco R.',
    cat1_label: 'Physique',
    cat2_label: 'Vibes',
    bonus_label: 'Carisma',
    groupID: 'MOCK-GROUP',
  },
  {
    _id: 'sub_002',
    name: 'Giulia T.',
    cat1_label: 'Physique',
    cat2_label: 'Vibes',
    bonus_label: 'Stile',
    groupID: 'MOCK-GROUP',
  },
  {
    _id: 'sub_003',
    name: 'Luca B.',
    cat1_label: 'Physique',
    cat2_label: 'Vibes',
    bonus_label: 'Intelligenza',
    groupID: 'MOCK-GROUP',
  },
  {
    _id: 'sub_004',
    name: 'Sofia M.',
    cat1_label: 'Physique',
    cat2_label: 'Vibes',
    bonus_label: 'Simpatia',
    groupID: 'MOCK-GROUP',
  },
];

let mockRatings: Rating[] = [
  {
    _id: 'rat_001',
    subjectID: 'sub_001',
    deviceID: 'MOCK_DEVICE_ME',
    isAnonymous: false,
    scores: { cat1: 4, cat2: 3.5, hasBonus: true },
    note: 'Grande presenza scenica!',
    createdAt: new Date(Date.now() - 3600_000).toISOString(),
  },
  {
    _id: 'rat_002',
    subjectID: 'sub_002',
    deviceID: 'device_other_1',
    isAnonymous: false,
    scores: { cat1: 3, cat2: 4, hasBonus: false },
    note: 'Molto elegante.',
    createdAt: new Date(Date.now() - 7200_000).toISOString(),
  },
  {
    _id: 'rat_003',
    subjectID: 'sub_001',
    deviceID: 'Anonymous',
    isAnonymous: true,
    scores: { cat1: 5, cat2: 5, hasBonus: true },
    note: 'Top assoluto.',
    createdAt: new Date(Date.now() - 1800_000).toISOString(),
  },
  {
    _id: 'rat_004',
    subjectID: 'sub_003',
    deviceID: 'MOCK_DEVICE_ME',
    isAnonymous: false,
    scores: { cat1: 2.5, cat2: 3, hasBonus: false },
    note: '',
    createdAt: new Date(Date.now() - 600_000).toISOString(),
  },
];

let mockNotes: NoteItem[] = [
  {
    _id: 'note_001',
    note: 'Grande presenza scenica!',
    subjectName: 'Marco R.',
    isAnonymous: false,
    deviceID: 'MOCK_DEVICE_ME',
    createdAt: new Date(Date.now() - 3600_000).toISOString(),
  },
  {
    _id: 'note_002',
    note: 'Molto elegante.',
    subjectName: 'Giulia T.',
    isAnonymous: false,
    deviceID: 'device_other_1',
    createdAt: new Date(Date.now() - 7200_000).toISOString(),
  },
  {
    _id: 'note_003',
    note: 'Top assoluto.',
    subjectName: 'Marco R.',
    isAnonymous: true,
    deviceID: 'Anonymous',
    createdAt: new Date(Date.now() - 1800_000).toISOString(),
  },
];

let ratingCounter = 5;
let noteCounter = 4;

// ─── Helper ────────────────────────────────────────────────────────────────────

const delay = (ms = 400) => new Promise<void>((r) => setTimeout(r, ms));

// ─── Mock API functions ────────────────────────────────────────────────────────

export async function mockGetSubjectsByGroup(groupID: string): Promise<SubjectInstance[]> {
  await delay();
  // Accetta qualsiasi codice e restituisce sempre il dataset di mock
  return MOCK_SUBJECTS;
}

export async function mockGetSubjectById(subjectID: string): Promise<SubjectInstance> {
  await delay(200);
  const subject = MOCK_SUBJECTS.find((s) => s._id === subjectID);
  if (!subject) throw new Error(`Mock: subject ${subjectID} non trovato`);
  return subject;
}

export async function mockGetRatingsByGroup(groupID: string): Promise<Rating[]> {
  await delay();
  return [...mockRatings];
}

export async function mockCreateRating(payload: CreateRatingPayload): Promise<Rating> {
  await delay(600);
  const subject = MOCK_SUBJECTS.find((s) => s._id === payload.subjectID);
  const newRating: Rating = {
    _id: `rat_${String(ratingCounter++).padStart(3, '0')}`,
    subjectID: payload.subjectID,
    deviceID: payload.isAnonymous ? 'Anonymous' : payload.deviceID,
    isAnonymous: payload.isAnonymous,
    scores: payload.scores,
    note: payload.note,
    createdAt: new Date().toISOString(),
  };
  mockRatings = [newRating, ...mockRatings];

  // Aggiunge al Note Wall solo se c'è un testo
  if (payload.note.trim()) {
    const newNote: NoteItem = {
      _id: `note_${String(noteCounter++).padStart(3, '0')}`,
      note: payload.note,
      subjectName: subject?.name ?? 'Sconosciuto',
      isAnonymous: payload.isAnonymous,
      deviceID: payload.isAnonymous ? 'Anonymous' : payload.deviceID,
      createdAt: new Date().toISOString(),
    };
    mockNotes = [newNote, ...mockNotes];
  }

  return newRating;
}

export async function mockDeleteRating(ratingID: string): Promise<void> {
  await delay(400);
  mockRatings = mockRatings.filter((r) => r._id !== ratingID);
}

export async function mockGetNoteWall(groupID: string): Promise<NoteItem[]> {
  await delay();
  return [...mockNotes];
}
