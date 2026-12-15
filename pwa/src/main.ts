import "./styles.css";
import {
  changeAccountPassword,
  createGroup,
  createSubject,
  currentAccount,
  joinGroup,
  loadGroupData,
  loadMemberGroups,
  loginAccount,
  logoutAccount,
  registerAccount,
  saveRating,
  updateAccountNickname,
  updateSubject,
} from "./api";
import {
  MAX_NICKNAME_LENGTH,
  MAX_PASSWORD_LENGTH,
  MIN_PASSWORD_LENGTH,
  NICKNAME_HINT,
  sanitizeNickname,
  validateNickname,
  validatePassword,
} from "./account";
import { currentSession, ensureSession, isConfigured, requireSupabase, signOut } from "./supabase";
import {
  addGroupCode,
  clearAccountProfile,
  loadGroupCodes,
  loadProfile,
  replaceGroupCodes,
  saveAccountProfile,
  saveProfile,
} from "./storage";
import { baseScore, bonusPoints, formatScore, totalScore } from "./score";
import type { AccountProfile, Group, Member, Profile, Rating, Subject } from "./types";

type View = "dashboard" | "pending" | "rating" | "group" | "profile" | "setup";
type AuthMode = "login" | "register";

interface AppState {
  /** Account con cui il browser ha effettuato l'accesso (null finché non accede). */
  profile: Profile | null;
  /** true dopo la verifica della sessione salvata (prima: attesa oppure errore con "Riprova"). */
  authChecked: boolean;
  authMode: AuthMode;
  /** Gruppi e voti della versione senza account in questo browser: la registrazione li conserva. */
  legacyProfile: boolean;
  /** Nickname digitato nel form di accesso, conservato tra un render e l'altro. */
  authNickname: string;
  groups: Group[];
  selectedGroupId: string | null;
  subjects: Subject[];
  ratings: Rating[];
  members: Member[];
  view: View;
  groupSetupMode: "create" | "join";
  selectedSubjectId: string | null;
  loading: boolean;
  /** Errore dei form, mostrato sotto al form stesso. */
  error: string;
  /** Errore di caricamento, mostrato a tutto schermo con "Riprova". */
  loadError: string;
  /** Messaggio informativo (es. sessione scaduta, nickname aggiornato). */
  notice: string;
}

const SESSION_EXPIRED_MESSAGE = "La sessione è scaduta: accedi di nuovo.";
const NETWORK_ERROR_HINTS = ["failed to fetch", "networkerror", "load failed", "network request failed"];

const app = document.querySelector<HTMLDivElement>("#app")!;
let realtimeChannel: ReturnType<ReturnType<typeof requireSupabase>["channel"]> | null = null;
const state: AppState = {
  profile: null,
  authChecked: false,
  authMode: "login",
  legacyProfile: false,
  authNickname: "",
  groups: [],
  selectedGroupId: null,
  subjects: [],
  ratings: [],
  members: [],
  view: "dashboard",
  groupSetupMode: "create",
  selectedSubjectId: null,
  loading: false,
  error: "",
  loadError: "",
  notice: "",
};

function selectedGroup(): Group | undefined {
  return state.groups.find((group) => group.id === state.selectedGroupId);
}

function selectedSubject(): Subject | undefined {
  return state.subjects.find((subject) => subject.id === state.selectedSubjectId);
}

function isAdmin(group: Group): boolean {
  return group.owner_user_id === state.profile?.userId;
}

function escapeHtml(value: string): string {
  const element = document.createElement("span");
  element.textContent = value;
  return element.innerHTML;
}

function readImageFile(file: File | null): Promise<string | null> {
  if (!file) return Promise.resolve(null);
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(typeof reader.result === "string" ? reader.result : null);
    reader.onerror = () => reject(reader.error ?? new Error("Impossibile leggere l'immagine."));
    reader.readAsDataURL(file);
  });
}

/** Messaggio leggibile per errori Supabase/PostgREST, di rete o di validazione. */
function errorMessage(error: unknown, fallback: string): string {
  const message = error && typeof error === "object" && "message" in error && typeof error.message === "string"
    ? error.message
    : "";
  if (!message) return fallback;
  const lower = message.toLowerCase();
  if (NETWORK_ERROR_HINTS.some((hint) => lower.includes(hint))) {
    return "Connessione non disponibile. Controlla la rete e riprova.";
  }
  if (lower.includes("anonymous sign-ins are disabled")) {
    return "Accesso non disponibile: abilita \"Anonymous Sign-ins\" nel progetto Supabase.";
  }
  if (lower.includes("could not find the function") || lower.includes("schema cache")) {
    return "Schema Supabase non aggiornato: esegui supabase/schema.sql.";
  }
  return message;
}

function ratingsFor(subjectId: string): Rating[] {
  return state.ratings.filter((rating) => rating.subject_instance_id === subjectId);
}

function ranking(group: Group): Array<{ subject: Subject; ratings: Rating[]; average: number }> {
  return state.subjects
    .map((subject) => {
      const ratings = ratingsFor(subject.id).filter(
        (rating) => group.count_anonymous_in_results || !rating.is_anonymous,
      );
      const average = ratings.length
        ? ratings.reduce((sum, rating) => sum + totalScore(rating, group), 0) / ratings.length
        : 0;
      return { subject, ratings, average };
    })
    .sort((left, right) => right.average - left.average);
}

function renderNotice(): string {
  return state.notice ? `<p class="notice">${escapeHtml(state.notice)}</p>` : "";
}

function renderShell(content: string): string {
  const group = selectedGroup();
  const pendingCount = group
    ? state.subjects.filter(
        (subject) => !state.ratings.some((rating) =>
          rating.subject_instance_id === subject.id && rating.user_id === state.profile?.userId),
      ).length
    : 0;

  return `
    <div class="app-shell">
      <header class="topbar">
        <div>
          <p class="eyebrow">THE POORKS APP</p>
          ${state.groups.length > 1 ? `
            <select class="group-select" aria-label="Gruppo attivo">
              ${state.groups.map((item) => `<option value="${item.id}" ${item.id === state.selectedGroupId ? "selected" : ""}>${escapeHtml(item.name)}</option>`).join("")}
            </select>` : `<h1>${escapeHtml(group?.name ?? "I tuoi gruppi")}</h1>`}
        </div>
        ${group ? `<span class="role">${isAdmin(group) ? "ADMIN" : "VALUTATORE"}</span>` : ""}
      </header>
      <main>${renderNotice()}${content}</main>
      ${group ? `
        <nav class="bottom-nav" aria-label="Navigazione principale">
          <button data-view="dashboard" class="${state.view === "dashboard" ? "active" : ""}">Classifica</button>
          <button data-view="pending" class="${state.view === "pending" ? "active" : ""}">Da votare${pendingCount ? `<span>${pendingCount}</span>` : ""}</button>
          <button data-view="rating" class="create ${state.view === "rating" ? "active" : ""}" aria-label="Nuovo soggetto">+</button>
          <button data-view="group" class="${state.view === "group" ? "active" : ""}">Gruppo</button>
          <button data-view="profile" class="${state.view === "profile" ? "active" : ""}">Profilo</button>
        </nav>` : ""}
    </div>`;
}

function renderSplash(): string {
  return `
    <section class="welcome">
      <div class="brand-mark">P</div>
      <p class="eyebrow">THE POORKS APP</p>
      <div class="loading"><span class="spinner"></span><p>Verifica dell'accesso...</p></div>
    </section>`;
}

function renderAuthError(): string {
  return `
    <section class="welcome">
      <div class="brand-mark">P</div>
      <p class="eyebrow">THE POORKS APP</p>
      <h1>Accesso non verificato</h1>
      <p>${escapeHtml(state.loadError)}</p>
      <button class="primary" data-action="retry">Riprova</button>
    </section>`;
}

/** Accesso con nickname e password oppure creazione dell'account (lo stesso dell'app Android). */
function renderAuth(): string {
  const register = state.authMode === "register";
  return `
    <section class="welcome">
      <div class="brand-mark">P</div>
      <p class="eyebrow">THE POORKS APP</p>
      <h1>${register ? "Crea il tuo<br />account." : "Bentornato!"}</h1>
      <p>${register
        ? "Scegli un nickname univoco e una password: li userai sia qui sia nell'app Android."
        : "Accedi con nickname e password per ritrovare gruppi, voti e ruoli su qualsiasi dispositivo."}</p>
      ${renderNotice()}
      ${state.legacyProfile ? `<p class="notice">In questo browser ci sono gruppi e voti della versione precedente: crea il tuo account per conservarli.</p>` : ""}
      <div class="auth-tabs" role="tablist">
        <button type="button" role="tab" data-auth-mode="login" class="${register ? "" : "active"}" aria-selected="${!register}">Accedi</button>
        <button type="button" role="tab" data-auth-mode="register" class="${register ? "active" : ""}" aria-selected="${register}">Crea account</button>
      </div>
      <form id="auth-form" class="card form-stack" novalidate>
        <label>Nickname
          <input name="nickname" data-nickname autocomplete="username" autocapitalize="none" autocorrect="off" spellcheck="false"
            maxlength="${MAX_NICKNAME_LENGTH}" placeholder="es. marco.rossi" value="${escapeHtml(state.authNickname)}" />
          ${register ? `<small>${NICKNAME_HINT}</small>` : ""}
        </label>
        <label>Password
          <input name="password" type="password" autocomplete="${register ? "new-password" : "current-password"}" maxlength="${MAX_PASSWORD_LENGTH}" />
          ${register ? `<small>Almeno ${MIN_PASSWORD_LENGTH} caratteri.</small>` : ""}
        </label>
        ${register ? `
          <label>Conferma password
            <input name="confirmation" type="password" autocomplete="new-password" maxlength="${MAX_PASSWORD_LENGTH}" />
          </label>` : ""
        }
        <button class="primary" type="submit" ${state.loading ? "disabled" : ""}>${state.loading ? "Attendere..." : register ? "Crea account" : "Accedi"}</button>
        ${!register && state.legacyProfile ? `<p class="muted">Accedendo a un account esistente, i gruppi e i voti di questo browser non verranno trasferiti.</p>` : ""}
        ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
      </form>
    </section>`;
}

/** Scelta dedicata: crea un gruppo oppure entra con codice invito. */
function renderGroupSetup(): string {
  const profile = state.profile;
  if (!profile) return renderAuth();
  const hasGroups = state.groups.length > 0;
  const create = state.groupSetupMode === "create";
  return renderShell(`
    <section class="section-heading"><div><p class="eyebrow">GRUPPI</p><h2>${create ? "Crea un gruppo" : "Unisciti a un gruppo"}</h2></div></section>
    <div class="auth-tabs">
      <button type="button" data-group-mode="create" class="${create ? "active" : ""}">Crea</button>
      <button type="button" data-group-mode="join" class="${create ? "" : "active"}">Unisciti</button>
    </div>
    ${create ? `
      <form id="create-group-form" class="card form-stack">
        <label>Nome del gruppo<input name="name" maxlength="80" required /></label>
        <fieldset>
          <legend>Tipologia dei soggetti</legend>
          <label class="check-row"><input type="radio" name="subjectType" value="FICTIONAL" checked /><span>Personaggi di fantasia</span></label>
          <label class="check-row"><input type="radio" name="subjectType" value="REAL" /><span>Persone reali</span></label>
        </fieldset>
        <label>Categorie <small>da 1 a 5, separate da virgola</small><input name="categories" required value="Recitazione, Carisma" /></label>
        <label>Scala massima<input name="scoreMax" type="number" min="1" max="100" step="1" value="10" required /></label>
        <label>Passo<select name="scoreStep"><option value="0.5">0,5</option><option value="1">1</option></select></label>
        <label>Bonus facoltativo <small>nome e valore separati da ":". Es. Iconico:1</small><input name="bonus" value="Iconico:1" /></label>
        <label class="check-row"><input type="checkbox" name="allowAnonymous" checked /><span>Accetta votazioni anonime</span></label>
        <label class="check-row"><input type="checkbox" name="countAnonymous" checked /><span>Includi i voti anonimi nel risultato</span></label>
        <label class="check-row"><input type="checkbox" name="comments" checked /><span>Abilita note e commenti</span></label>
        <button class="primary" type="submit">Crea gruppo</button>
      </form>` : `
      <form id="join-form" class="card form-stack">
        <p class="muted">Inserisci il codice invito condiviso dall'Amministratore: parteciperai come <strong>${escapeHtml(profile.nickname)}</strong>.</p>
        <label>Codice invito<input name="code" maxlength="12" required placeholder="POORK-XXXXXX" autocapitalize="characters" autocomplete="off" spellcheck="false" /></label>
        <button class="primary" type="submit">Entra nel gruppo</button>
      </form>`}
      ${hasGroups
        ? `<button class="ghost" type="button" data-view="dashboard">Annulla</button>`
        : `<button class="ghost danger" type="button" data-action="logout">Esci dall'account</button>`}
      ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
  `);
}

function renderDashboard(): string {
  const group = selectedGroup();
  if (!group) return renderGroupSetup();
  const entries = ranking(group);
  return renderShell(`
    <section class="section-heading">
      <div><p class="eyebrow">CLASSIFICHE CONDIVISE</p><h2>Valutazioni del gruppo</h2></div>
      <button class="ghost" data-action="refresh">Aggiorna</button>
    </section>
    ${state.members.length ? `
      <section class="members-strip" aria-label="Membri">
        ${state.members.map((member) => `
          <div class="member">
            <span>${escapeHtml(member.nickname?.slice(0, 1) ?? "?")}</span>
            <small>${escapeHtml(member.nickname ?? "Membro")}</small>
          </div>`).join("")}
      </section>` : ""}
    <section class="card-list">
      ${entries.length ? entries.map(({ subject, ratings, average }, index) => {
        const hasVotes = ratings.length > 0;
        const max = group.score_max * group.categories.length
          + group.bonuses.reduce((sum, bonus) => sum + Math.max(0, bonus.value), 0);
        return `
          <button class="subject-card" data-subject="${subject.id}">
            <span class="position ${index < 3 ? `podium-${index + 1}` : ""}">#${index + 1}</span>
            <span class="subject-copy">
              <strong>${escapeHtml(subject.name)}</strong>
              <small>${escapeHtml(subject.subtitle ?? "")} · ${subject.subject_type === "REAL" ? "REALE" : "FANTASIA"}</small>
              <em>${hasVotes ? `${ratings.length} vot${ratings.length === 1 ? "o" : "i"}` : "Ancora da votare"}</em>
            </span>
            <span class="score">${hasVotes ? formatScore(average) : "—"}<small>/ ${formatScore(max)}</small></span>
          </button>`;
      }).join("") : `<div class="empty card"><h3>Nessun soggetto</h3><p>Proponi il primo soggetto dal pulsante +.</p></div>`}
    </section>
  `);
}

function renderPending(): string {
  const group = selectedGroup();
  if (!group) return "";
  const pending = state.subjects.filter(
    (subject) => !state.ratings.some((rating) =>
      rating.subject_instance_id === subject.id && rating.user_id === state.profile?.userId),
  );
  return renderShell(`
    <section class="section-heading"><div><p class="eyebrow">DA VALUTARE</p><h2>${pending.length} soggett${pending.length === 1 ? "o" : "i"}</h2></div></section>
    <section class="card-list">
      ${pending.length ? pending.map((subject) => `
        <button class="subject-card" data-subject="${subject.id}">
          <span class="subject-copy"><strong>${escapeHtml(subject.name)}</strong><small>${escapeHtml(subject.subtitle ?? "")}</small></span>
          <span class="score action-score">Vota →</span>
        </button>`).join("") : `<div class="empty card"><h3>Hai votato tutto</h3><p>Puoi modificare un voto dalla Classifica.</p></div>`}
    </section>
  `);
}

function renderRating(): string {
  const group = selectedGroup();
  if (!group) return "";
  const subject = selectedSubject();
  const existing = subject ? state.ratings.find((rating) =>
    rating.subject_instance_id === subject.id && rating.user_id === state.profile?.userId) : undefined;

  if (!subject) {
    return renderShell(`
      <section class="section-heading"><div><p class="eyebrow">NUOVA PROPOSTA</p><h2>Nuovo soggetto</h2></div></section>
      <form id="subject-form" class="card form-stack">
        <label>Nome<input name="name" maxlength="120" required /></label>
        <label>Contesto<input name="subtitle" maxlength="80" /></label>
        <label>Tipologia<input value="${group.subject_type === "REAL" ? "Persone reali" : "Personaggi di fantasia"}" disabled /></label>
        <label>Avatar <small>facoltativo</small><input name="avatar" type="file" accept="image/*" /></label>
        <label>Fonte o profilo esterno <small>facoltativo</small><input name="sourceUrl" type="url" placeholder="https://..." /></label>
        <button class="primary" type="submit">Crea soggetto</button>
        ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
      </form>
    `);
  }

  if (!subject) {
    const pending = state.subjects.find((item) =>
      !state.ratings.some((rating) =>
        rating.subject_instance_id === item.id && rating.user_id === state.profile?.userId));
    if (pending) {
      state.selectedSubjectId = pending.id;
      return renderRating();
    }
    return renderShell(`<div class="empty card"><h3>Nessun soggetto da votare</h3><p>Chiedi all'Amministratore di proporne uno nuovo.</p></div>`);
  }

  const scores = existing?.scores ?? group.categories.map(() => 0);
  const awarded = existing?.awarded_bonuses ?? [];
  const draftTotal = baseScore(scores, group.categories.length, group.score_max)
    + bonusPoints(awarded, group.bonuses);
  const notes = group.comments_enabled ? ratingsFor(subject.id).filter((rating) => rating.note) : [];
  const canEdit = isAdmin(group) || subject.created_by_user_id === state.profile?.userId;

  return renderShell(`
    <section class="subject-header">
      <p class="eyebrow">${subject.subject_type === "REAL" ? "REALE" : "FANTASIA"}</p>
      <h2>${escapeHtml(subject.name)}</h2>
      ${subject.subtitle ? `<p>${escapeHtml(subject.subtitle)}</p>` : ""}
      <div class="live-total">${formatScore(draftTotal)} <small>punti</small></div>
    </section>
    <form id="rating-form" class="card form-stack">
      ${group.categories.map((category, index) => `
        <label class="range-label">
          <span><b>${escapeHtml(category)}</b><output data-output="${index}">${formatScore(scores[index] ?? 0)}</output></span>
          <input type="range" name="score-${index}" min="0" max="${group.score_max}" step="${group.score_step}" value="${scores[index] ?? 0}" />
        </label>`).join("")}
      ${group.bonuses.length ? `<fieldset><legend>Bonus</legend>${group.bonuses.map((bonus, index) => `
        <label class="check-row"><input type="checkbox" name="bonus-${index}" ${awarded.includes(index) ? "checked" : ""} /><span>${escapeHtml(bonus.name)} (+${formatScore(bonus.value)})</span></label>`).join("")}</fieldset>` : ""}
      ${group.comments_enabled ? `<label>Nota <small>max 280 caratteri</small><textarea name="note" maxlength="280">${escapeHtml(existing?.note ?? "")}</textarea></label>` : ""}
      <label class="check-row"><input type="checkbox" name="anonymous" ${group.allow_anonymous_ratings ? "" : "disabled"} /><span>Invia voto in forma anonima</span></label>
      <button class="primary" type="submit">${existing ? "Aggiorna voto" : "Invia voto"}</button>
      ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
    </form>
    ${canEdit ? `
      <form id="edit-subject-form" class="card form-stack">
        <h3>Modifica proposta</h3>
        <label>Nome<input name="name" maxlength="120" required value="${escapeHtml(subject.name)}" /></label>
        <label>Contesto<input name="subtitle" maxlength="80" value="${escapeHtml(subject.subtitle ?? "")}" /></label>
        <label>Avatar <small>facoltativo</small><input name="avatar" type="file" accept="image/*" /></label>
        <label>Fonte o profilo esterno<input name="sourceUrl" type="url" value="${escapeHtml(subject.source_url ?? "")}" /></label>
        <button class="ghost" type="submit">Salva modifiche</button>
      </form>` : ""}
    ${group.comments_enabled ? `
      <section class="notes"><h2>Note del gruppo</h2>
        ${notes.length ? notes.map((rating) => `
          <article class="card note"><strong>${rating.is_anonymous ? "Utente Anonimo" : escapeHtml(rating.author_nickname ?? "Utente")}</strong><p>${escapeHtml(rating.note ?? "")}</p></article>`).join("") : `<p class="muted">Nessuna nota ancora.</p>`}
      </section>` : ""}
  `);
}

function renderGroup(): string {
  const group = selectedGroup();
  if (!group) return "";
  return renderShell(`
    <section class="section-heading"><div><p class="eyebrow">GRUPPO VOTO</p><h2>${escapeHtml(group.name)}</h2></div></section>
    <section class="card group-card">
      <p class="eyebrow">CODICE INVITO</p>
      <strong class="invite-code">${escapeHtml(group.invite_code)}</strong>
      <button class="ghost" data-action="copy-code">Copia codice</button>
    </section>
    <section class="card">
      <h3>Regole di voto</h3>
      <p>Scala: 0–${formatScore(group.score_max)} · Passo ${formatScore(group.score_step)}</p>
      <p>Tipologia: ${group.subject_type === "REAL" ? "Persone reali" : "Personaggi di fantasia"}</p>
      <p>Voti anonimi: ${group.allow_anonymous_ratings ? "ammessi" : "non ammessi"} · ${group.count_anonymous_in_results ? "contribuiscono al risultato" : "non contribuiscono al risultato"}</p>
      <p>Categorie: ${group.categories.map(escapeHtml).join(", ")}</p>
      <p>Bonus: ${group.bonuses.length ? group.bonuses.map((bonus) => `${escapeHtml(bonus.name)} +${formatScore(bonus.value)}`).join(", ") : "nessuno"}</p>
    </section>
    <section class="card">
      <h3>Membri</h3>
      ${state.members.map((member) => `<p>${escapeHtml(member.nickname ?? "Membro")} ${member.user_id === group.owner_user_id ? "· ADMIN" : ""}</p>`).join("")}
    </section>
  `);
}

/** Profilo dell'account: nickname univoco, cambio password, altri gruppi e uscita. */
function renderProfile(): string {
  const profile = state.profile;
  if (!profile) return renderAuth();
  const ownRatings = state.ratings.filter((rating) => rating.user_id === profile.userId);
  return renderShell(`
    <section class="section-heading"><div><p class="eyebrow">ACCOUNT</p><h2>${escapeHtml(profile.nickname)}</h2></div></section>
    <section class="card form-stack">
      <p><small>ID account:</small><br /><code>${escapeHtml(profile.userId)}</code></p>
      <p><strong>${ownRatings.length}</strong> voti espressi</p>
    </section>
    <form id="nickname-form" class="card form-stack" novalidate>
      <h3>Nickname</h3>
      <label>Nickname univoco
        <input name="nickname" data-nickname maxlength="${MAX_NICKNAME_LENGTH}" value="${escapeHtml(profile.nickname)}"
          autocomplete="username" autocapitalize="none" autocorrect="off" spellcheck="false" />
        <small>Viene aggiornato in tutti i tuoi gruppi. ${NICKNAME_HINT}</small>
      </label>
      <button class="ghost" type="submit">Salva nickname</button>
    </form>
    <form id="password-form" class="card form-stack" novalidate>
      <h3>Cambia password</h3>
      <label>Password attuale <input name="current" type="password" autocomplete="current-password" maxlength="${MAX_PASSWORD_LENGTH}" /></label>
      <label>Nuova password
        <input name="next" type="password" autocomplete="new-password" maxlength="${MAX_PASSWORD_LENGTH}" />
        <small>Almeno ${MIN_PASSWORD_LENGTH} caratteri. Sugli altri dispositivi dovrai accedere di nuovo.</small>
      </label>
      <label>Conferma nuova password <input name="confirmation" type="password" autocomplete="new-password" maxlength="${MAX_PASSWORD_LENGTH}" /></label>
      <button class="ghost" type="submit">Aggiorna password</button>
    </form>
    <section class="card form-stack">
      <button class="ghost" type="button" data-view="setup">Crea o unisciti a un altro gruppo</button>
      <button class="ghost danger" type="button" data-action="logout">Esci dall'account</button>
      ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
    </section>
  `);
}

function render(): void {
  if (!state.authChecked) {
    app.innerHTML = state.loadError ? renderAuthError() : renderSplash();
  } else if (!state.profile) {
    app.innerHTML = renderAuth();
  } else if (state.loading) {
    app.innerHTML = renderShell(`<div class="loading card"><span class="spinner"></span><p>Caricamento...</p></div>`);
  } else if (state.loadError) {
    app.innerHTML = renderShell(`<div class="empty card"><h2>Si è verificato un errore</h2><p>${escapeHtml(state.loadError)}</p><button class="primary" data-action="retry">Riprova</button></div>`);
  } else if (state.view === "setup" || state.groups.length === 0) {
    app.innerHTML = renderGroupSetup();
  } else {
    const views: Record<Exclude<View, "setup">, () => string> = {
      dashboard: renderDashboard,
      pending: renderPending,
      rating: renderRating,
      group: renderGroup,
      profile: renderProfile,
    };
    app.innerHTML = views[state.view]();
  }
  bindEvents();
}

/** Svuota i dati dell'account in memoria (logout o sessione scaduta). */
function resetAccountState(): void {
  if (realtimeChannel) {
    void requireSupabase().removeChannel(realtimeChannel);
    realtimeChannel = null;
  }
  state.profile = null;
  state.groups = [];
  state.selectedGroupId = null;
  state.subjects = [];
  state.ratings = [];
  state.members = [];
  state.view = "dashboard";
  state.selectedSubjectId = null;
  state.error = "";
  state.loadError = "";
  state.legacyProfile = false;
  state.authMode = "login";
}

/** L'accesso è stato revocato (logout da un altro dispositivo o password cambiata). */
function expireSession(): void {
  clearAccountProfile();
  resetAccountState();
  state.notice = SESSION_EXPIRED_MESSAGE;
}

async function refreshData(): Promise<void> {
  const group = selectedGroup();
  if (!group) return;
  state.loading = true;
  state.error = "";
  state.loadError = "";
  render();
  try {
    // Senza account collegato le policy RLS restituirebbero liste vuote: si torna all'accesso.
    if (!(await currentAccount())) {
      expireSession();
      return;
    }
    const data = await loadGroupData(group.id);
    state.subjects = data.subjects;
    state.ratings = data.ratings;
    state.members = data.members;
  } catch (error) {
    state.loadError = errorMessage(error, "Impossibile caricare i dati.");
  } finally {
    state.loading = false;
    render();
  }
}

function subscribeToGroup(groupId: string): void {
  if (realtimeChannel) {
    void requireSupabase().removeChannel(realtimeChannel);
  }

  const channel = requireSupabase().channel(`group-${groupId}`);
  const reload = () => void refreshData();
  channel
    .on(
      "postgres_changes",
      { event: "*", schema: "public", table: "subject_instances", filter: `group_id=eq.${groupId}` },
      reload,
    )
    .on(
      "postgres_changes",
      { event: "*", schema: "public", table: "ratings" },
      reload,
    )
    .on(
      "postgres_changes",
      { event: "*", schema: "public", table: "group_members", filter: `group_id=eq.${groupId}` },
      reload,
    )
    .subscribe();
  realtimeChannel = channel;
}

/**
 * Gruppi dell'account: sono le partecipazioni registrate su Supabase (anche dall'app Android o da
 * altri browser), quindi un gruppo lasciato altrove scompare anche qui. I codici salvati nel
 * browser sono solo una copia aggiornata a ogni caricamento.
 */
async function loadAccountGroups(): Promise<void> {
  const profile = state.profile;
  if (!profile) return;
  state.loading = true;
  state.loadError = "";
  render();
  try {
    state.groups = await loadMemberGroups(profile.userId);
    replaceGroupCodes(state.groups.map((group) => group.invite_code));
    if (!state.groups.some((group) => group.id === state.selectedGroupId)) {
      state.selectedGroupId = state.groups[0]?.id ?? null;
    }
  } catch (error) {
    state.loadError = errorMessage(error, "Impossibile caricare i gruppi.");
  } finally {
    state.loading = false;
  }

  if (state.selectedGroupId && !state.loadError) {
    await refreshData();
    if (state.selectedGroupId) subscribeToGroup(state.selectedGroupId);
  } else {
    render();
  }
}

/** Completa registrazione o accesso: salva l'account e carica i suoi gruppi. */
async function completeSignIn(account: AccountProfile): Promise<void> {
  state.profile = saveAccountProfile(account);
  state.authChecked = true;
  state.legacyProfile = false;
  state.authNickname = "";
  state.view = "dashboard";
  state.selectedSubjectId = null;
  await loadAccountGroups();
}

/**
 * Avvio: se la sessione salvata è collegata a un account si entra direttamente, altrimenti si
 * mostra accesso/registrazione. Gli errori di rete mostrano "Riprova" senza creare nuove sessioni,
 * che farebbero perdere i gruppi della versione senza account.
 */
async function initialize(): Promise<void> {
  state.authChecked = false;
  state.loadError = "";
  state.error = "";
  render();
  if (!isConfigured) {
    state.loadError = "Configura VITE_SUPABASE_URL e VITE_SUPABASE_ANON_KEY.";
    render();
    return;
  }

  try {
    const session = await currentSession();
    const account = session ? await currentAccount() : null;
    if (account) {
      await completeSignIn(account);
      return;
    }

    const stored = loadProfile();
    if (stored?.account) {
      clearAccountProfile();
      resetAccountState();
      state.notice = SESSION_EXPIRED_MESSAGE;
    } else {
      resetAccountState();
      // Gruppi e voti della versione senza account si conservano solo dalla stessa sessione.
      state.legacyProfile = Boolean(session) && (stored !== null || loadGroupCodes().length > 0);
      state.authMode = state.legacyProfile ? "register" : "login";
      state.authNickname = state.legacyProfile && stored ? sanitizeNickname(stored.nickname) : "";
    }
    state.authChecked = true;
  } catch (error) {
    state.loadError = errorMessage(error, "Impossibile verificare l'accesso.");
  }
  render();
}

async function logout(): Promise<void> {
  state.loading = true;
  state.error = "";
  state.notice = "";
  render();
  try {
    // La sessione va scollegata sul server: altrimenti al prossimo avvio l'accesso tornerebbe attivo.
    await logoutAccount();
    await signOut();
    clearAccountProfile();
    resetAccountState();
    state.notice = "Sei uscito dall'account.";
  } catch (error) {
    state.error = errorMessage(error, "Uscita non riuscita: controlla la connessione e riprova.");
  } finally {
    state.loading = false;
    render();
  }
}

function bindEvents(): void {
  document.querySelectorAll<HTMLInputElement>("input[data-nickname]").forEach((input) => {
    input.addEventListener("input", () => {
      const clean = sanitizeNickname(input.value);
      if (clean !== input.value) input.value = clean;
    });
  });

  document.querySelectorAll<HTMLButtonElement>("[data-auth-mode]").forEach((button) => {
    button.addEventListener("click", () => {
      const nickname = document.querySelector<HTMLInputElement>("#auth-form input[name='nickname']");
      if (nickname) state.authNickname = nickname.value;
      state.authMode = button.dataset.authMode === "register" ? "register" : "login";
      state.error = "";
      render();
    });
  });

  document.querySelectorAll<HTMLButtonElement>("[data-group-mode]").forEach((button) => {
    button.addEventListener("click", () => {
      state.groupSetupMode = button.dataset.groupMode === "join" ? "join" : "create";
      state.error = "";
      render();
    });
  });

  document.querySelector("#auth-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    if (state.loading) return;
    const data = new FormData(event.currentTarget as HTMLFormElement);
    const register = state.authMode === "register";
    const nickname = String(data.get("nickname") ?? "").trim();
    const password = String(data.get("password") ?? "");
    state.authNickname = nickname;
    const validation = register
      ? validateNickname(nickname) ?? validatePassword(password, String(data.get("confirmation") ?? ""))
      : !nickname || !password ? "Inserisci nickname e password." : null;
    if (validation) {
      state.error = validation;
      render();
      return;
    }

    state.loading = true;
    state.error = "";
    state.notice = "";
    render();
    try {
      await ensureSession();
      const account = register
        ? await registerAccount(nickname, password)
        : await loginAccount(nickname, password);
      if (!account) throw new Error("Nickname o password non corretti.");
      state.loading = false;
      await completeSignIn(account);
    } catch (error) {
      state.error = errorMessage(error, register ? "Registrazione non riuscita." : "Accesso non riuscito.");
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelector("#create-group-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget as HTMLFormElement);
    const categories = String(data.get("categories") ?? "")
      .split(",")
      .map((item) => item.trim())
      .filter(Boolean);
    const bonusText = String(data.get("bonus") ?? "").trim();
    const bonusParts = bonusText.split(":");
    const bonusValue = Number(bonusParts[1]);
    const bonuses = bonusText && bonusParts[0]?.trim() && Number.isFinite(bonusValue)
      ? [{ name: bonusParts[0].trim(), value: bonusValue }]
      : [];
    const allowAnonymous = data.get("allowAnonymous") === "on";
    const countAnonymous = data.get("countAnonymous") === "on";
    if (categories.length < 1 || categories.length > 5 || (!allowAnonymous && countAnonymous)) {
      state.error = "Controlla categorie e impostazioni anonimato.";
      render();
      return;
    }
    state.loading = true;
    state.error = "";
    render();
    try {
      const group = await createGroup({
        name: String(data.get("name") ?? "").trim(),
        subjectType: String(data.get("subjectType")) as "REAL" | "FICTIONAL",
        allowAnonymousRatings: allowAnonymous,
        countAnonymousInResults: countAnonymous,
        categories,
        bonuses,
        scoreMax: Number(data.get("scoreMax")),
        scoreStep: Number(data.get("scoreStep")),
        commentsEnabled: data.get("comments") === "on",
      });
      addGroupCode(group.invite_code);
      state.groups = [...state.groups, group];
      state.selectedGroupId = group.id;
      state.view = "dashboard";
      await refreshData();
      subscribeToGroup(group.id);
    } catch (error) {
      state.error = errorMessage(error, "Creazione gruppo non riuscita.");
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelector("#join-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const profile = state.profile;
    if (!profile) return;
    const formData = new FormData(event.currentTarget as HTMLFormElement);
    const code = String(formData.get("code") ?? "").trim();
    if (!code) return;

    state.loading = true;
    state.error = "";
    state.notice = "";
    render();
    try {
      const group = await joinGroup(code);
      addGroupCode(group.invite_code);
      if (!state.groups.some((item) => item.id === group.id)) state.groups = [...state.groups, group];
      state.selectedGroupId = group.id;
      state.selectedSubjectId = null;
      state.view = "dashboard";
      await refreshData();
      if (state.profile) subscribeToGroup(group.id);
    } catch (error) {
      state.error = errorMessage(error, "Ingresso al gruppo non riuscito.");
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelector("#nickname-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const profile = state.profile;
    if (!profile) return;
    const nickname = String(new FormData(event.currentTarget as HTMLFormElement).get("nickname") ?? "").trim();
    const validation = validateNickname(nickname);
    if (validation) {
      state.error = validation;
      render();
      return;
    }
    if (nickname === profile.nickname) return;

    state.loading = true;
    state.error = "";
    state.notice = "";
    render();
    try {
      const account = await updateAccountNickname(nickname);
      state.profile = { ...profile, nickname: account.nickname };
      saveProfile(state.profile);
      state.notice = "Nickname aggiornato in tutti i tuoi gruppi.";
      await refreshData();
    } catch (error) {
      state.error = errorMessage(error, "Aggiornamento del nickname non riuscito.");
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelector("#password-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget as HTMLFormElement);
    const currentPassword = String(data.get("current") ?? "");
    const newPassword = String(data.get("next") ?? "");
    const validation = currentPassword
      ? validatePassword(newPassword, String(data.get("confirmation") ?? ""))
      : "Inserisci la password attuale.";
    if (validation) {
      state.error = validation;
      render();
      return;
    }

    state.loading = true;
    state.error = "";
    state.notice = "";
    render();
    try {
      if (!(await changeAccountPassword(currentPassword, newPassword))) {
        throw new Error("La password attuale non è corretta.");
      }
      state.notice = "Password aggiornata: sugli altri dispositivi dovrai accedere di nuovo.";
    } catch (error) {
      state.error = errorMessage(error, "Cambio password non riuscito.");
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelectorAll<HTMLButtonElement>("[data-action='logout']").forEach((button) => {
    button.addEventListener("click", () => {
      if (window.confirm("Uscire dall'account? Per rientrare ti serviranno nickname e password.")) {
        void logout();
      }
    });
  });

  document.querySelector("[data-action='retry']")?.addEventListener("click", () => void initialize());

  document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach((button) => {
    button.addEventListener("click", () => {
      state.view = button.dataset.view as View;
      state.selectedSubjectId = null;
      state.error = "";
      state.notice = "";
      render();
    });
  });

  document.querySelector<HTMLSelectElement>(".group-select")?.addEventListener("change", async (event) => {
    state.selectedGroupId = (event.currentTarget as HTMLSelectElement).value;
    state.selectedSubjectId = null;
    state.view = "dashboard";
    await refreshData();
    if (state.selectedGroupId) subscribeToGroup(state.selectedGroupId);
  });

  document.querySelectorAll<HTMLButtonElement>("[data-subject]").forEach((button) => {
    button.addEventListener("click", () => {
      state.selectedSubjectId = button.dataset.subject ?? null;
      state.view = "rating";
      render();
    });
  });

  document.querySelector("[data-action='refresh']")?.addEventListener("click", () => void refreshData());

  document.querySelector("[data-action='copy-code']")?.addEventListener("click", async () => {
    const group = selectedGroup();
    if (group) await navigator.clipboard.writeText(group.invite_code);
  });

  document.querySelectorAll<HTMLInputElement>("input[type='range']").forEach((input) => {
    input.addEventListener("input", () => {
      const output = document.querySelector<HTMLOutputElement>(`[data-output="${input.name.split("-")[1]}"]`);
      if (output) output.value = formatScore(Number(input.value));
    });
  });

  document.querySelector("#subject-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const group = selectedGroup();
    const profile = state.profile;
    if (!group || !profile) return;
    const form = event.currentTarget as HTMLFormElement;
    const data = new FormData(form);
    state.loading = true;
    state.error = "";
    render();
    try {
      const subject = await createSubject(
        group,
        profile,
        String(data.get("name") ?? ""),
        String(data.get("subtitle") ?? ""),
        group.subject_type,
        await readImageFile(data.get("avatar") instanceof File ? data.get("avatar") as File : null),
        String(data.get("sourceUrl") ?? "").trim() || null,
      );
      state.subjects.push(subject);
      state.selectedSubjectId = subject.id;
      state.view = "rating";
    } catch (error) {
      state.error = errorMessage(error, "Creazione soggetto non riuscita.");
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelector("#edit-subject-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const subject = selectedSubject();
    if (!subject) return;
    const data = new FormData(event.currentTarget as HTMLFormElement);
    const sourceUrl = String(data.get("sourceUrl") ?? "").trim();
    if (sourceUrl && !/^https?:\/\/\S+$/.test(sourceUrl)) {
      state.error = "Il collegamento deve iniziare con http:// oppure https://.";
      render();
      return;
    }
    state.loading = true;
    state.error = "";
    render();
    try {
      const updated = await updateSubject(
        subject.id,
        String(data.get("name") ?? ""),
        String(data.get("subtitle") ?? ""),
        await readImageFile(data.get("avatar") instanceof File ? data.get("avatar") as File : null),
        sourceUrl || null,
      );
      state.subjects = state.subjects.map((item) => item.id === updated.id ? updated : item);
      state.notice = "Soggetto aggiornato.";
    } catch (error) {
      state.error = errorMessage(error, "Aggiornamento soggetto non riuscito.");
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelector("#rating-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const group = selectedGroup();
    const subject = selectedSubject();
    const profile = state.profile;
    if (!group || !subject || !profile) return;
    const form = event.currentTarget as HTMLFormElement;
    const data = new FormData(form);
    const scores = group.categories.map((_, index) => Number(data.get(`score-${index}`)));
    const awardedBonuses = group.bonuses
      .map((_, index) => data.get(`bonus-${index}`) === "on" ? index : -1)
      .filter((index) => index >= 0);
    const anonymous = data.get("anonymous") === "on";

    state.loading = true;
    state.error = "";
    render();
    try {
      await saveRating(subject, profile, scores, awardedBonuses, String(data.get("note") ?? ""), anonymous);
      await refreshData();
      state.view = "dashboard";
      state.selectedSubjectId = null;
    } catch (error) {
      state.error = errorMessage(error, "Invio voto non riuscito.");
    } finally {
      state.loading = false;
      render();
    }
  });
}

initialize();

if ("serviceWorker" in navigator) {
  window.addEventListener("load", () => {
    void navigator.serviceWorker.register("/The_Poorks_App/sw.js");
  });
}
