import "./styles.css";
import { joinGroup, loadGroupData, loadGroups, saveRating, createSubject } from "./api";
import { ensureAuthenticatedDeviceId, isConfigured, requireSupabase } from "./supabase";
import { addGroupCode, ensureProfile, loadGroupCodes, loadProfile, saveProfile } from "./storage";
import { baseScore, bonusPoints, formatScore, totalScore } from "./score";
import type { Group, Member, Profile, Rating, Subject } from "./types";

type View = "dashboard" | "pending" | "rating" | "group" | "profile";

interface AppState {
  profile: Profile | null;
  groups: Group[];
  selectedGroupId: string | null;
  subjects: Subject[];
  ratings: Rating[];
  members: Member[];
  view: View;
  selectedSubjectId: string | null;
  loading: boolean;
  error: string;
}

const app = document.querySelector<HTMLDivElement>("#app")!;
let realtimeChannel: ReturnType<ReturnType<typeof requireSupabase>["channel"]> | null = null;
const state: AppState = {
  profile: loadProfile(),
  groups: [],
  selectedGroupId: null,
  subjects: [],
  ratings: [],
  members: [],
  view: "dashboard",
  selectedSubjectId: null,
  loading: false,
  error: "",
};

function selectedGroup(): Group | undefined {
  return state.groups.find((group) => group.id === state.selectedGroupId);
}

function selectedSubject(): Subject | undefined {
  return state.subjects.find((subject) => subject.id === state.selectedSubjectId);
}

function isAdmin(group: Group): boolean {
  return group.created_by_device_id === state.profile?.deviceId;
}

function escapeHtml(value: string): string {
  const element = document.createElement("span");
  element.textContent = value;
  return element.innerHTML;
}

function ratingsFor(subjectId: string): Rating[] {
  return state.ratings.filter((rating) => rating.subject_instance_id === subjectId);
}

function ranking(group: Group): Array<{ subject: Subject; ratings: Rating[]; average: number }> {
  return state.subjects
    .map((subject) => {
      const ratings = ratingsFor(subject.id);
      const average = ratings.length
        ? ratings.reduce((sum, rating) => sum + totalScore(rating, group), 0) / ratings.length
        : 0;
      return { subject, ratings, average };
    })
    .sort((left, right) => right.average - left.average);
}

function renderShell(content: string): string {
  const group = selectedGroup();
  const pendingCount = group
    ? state.subjects.filter(
        (subject) => !state.ratings.some((rating) =>
          rating.subject_instance_id === subject.id && rating.device_id === state.profile?.deviceId),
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
      <main>${content}</main>
      ${group ? `
        <nav class="bottom-nav" aria-label="Navigazione principale">
          <button data-view="dashboard" class="${state.view === "dashboard" ? "active" : ""}">Classifica</button>
          <button data-view="pending" class="${state.view === "pending" ? "active" : ""}">Da votare${pendingCount ? `<span>${pendingCount}</span>` : ""}</button>
          <button data-view="rating" class="create ${state.view === "rating" ? "active" : ""}" aria-label="${isAdmin(group) ? "Nuovo soggetto" : "Vota"}">+</button>
          <button data-view="group" class="${state.view === "group" ? "active" : ""}">Gruppo</button>
          <button data-view="profile" class="${state.view === "profile" ? "active" : ""}">Profilo</button>
        </nav>` : ""}
    </div>`;
}

function renderOnboarding(): string {
  return `
    <section class="welcome">
      <div class="brand-mark">P</div>
      <p class="eyebrow">THE POORKS APP</p>
      <h1>Valuta insieme<br />al tuo gruppo.</h1>
      <p>Inserisci il tuo nickname e il codice invito condiviso dall'Amministratore.</p>
      <form id="onboarding-form" class="card form-stack">
        <label>Nickname
          <input name="nickname" maxlength="50" required placeholder="Il tuo nome" />
        </label>
        <label class="check-row">
          <input type="checkbox" name="anonymous" />
          <span>Partecipa in forma anonima</span>
        </label>
        <label>Codice invito
          <input name="code" maxlength="12" required placeholder="POORK-XXXXXX" />
        </label>
        <button class="primary" type="submit">Entra nel gruppo</button>
        ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
      </form>
    </section>`;
}

function renderDashboard(): string {
  const group = selectedGroup();
  if (!group) return renderOnboarding();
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
            <span>${member.is_anonymous ? "A" : escapeHtml(member.nickname?.slice(0, 1) ?? "?")}</span>
            <small>${member.is_anonymous ? "Utente Anonimo" : escapeHtml(member.nickname ?? "Membro")}</small>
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
      }).join("") : `<div class="empty card"><h3>Nessun soggetto</h3><p>${isAdmin(group) ? "Proponi il primo soggetto dal pulsante +." : "Attendi che l'Amministratore aggiunga un soggetto."}</p></div>`}
    </section>
  `);
}

function renderPending(): string {
  const group = selectedGroup();
  if (!group) return "";
  const pending = state.subjects.filter(
    (subject) => !state.ratings.some((rating) =>
      rating.subject_instance_id === subject.id && rating.device_id === state.profile?.deviceId),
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
    rating.subject_instance_id === subject.id && rating.device_id === state.profile?.deviceId) : undefined;

  if (isAdmin(group) && !subject) {
    return renderShell(`
      <section class="section-heading"><div><p class="eyebrow">AMMINISTRATORE</p><h2>Nuovo soggetto</h2></div></section>
      <form id="subject-form" class="card form-stack">
        <label>Nome<input name="name" maxlength="120" required /></label>
        <label>Contesto<input name="subtitle" maxlength="80" /></label>
        <label>Tipologia<select name="subjectType"><option value="FICTIONAL">Fantasia</option><option value="REAL">Reale</option></select></label>
        <button class="primary" type="submit">Crea soggetto</button>
        ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
      </form>
    `);
  }

  if (!subject) {
    const pending = state.subjects.find((item) =>
      !state.ratings.some((rating) =>
        rating.subject_instance_id === item.id && rating.device_id === state.profile?.deviceId));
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
      <label class="check-row"><input type="checkbox" name="anonymous" ${state.profile?.anonymous ? "checked" : ""} /><span>Invia voto in forma anonima</span></label>
      <button class="primary" type="submit">${existing ? "Aggiorna voto" : "Invia voto"}</button>
      ${state.error ? `<p class="error">${escapeHtml(state.error)}</p>` : ""}
    </form>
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
      <p>Categorie: ${group.categories.map(escapeHtml).join(", ")}</p>
      <p>Bonus: ${group.bonuses.length ? group.bonuses.map((bonus) => `${escapeHtml(bonus.name)} +${formatScore(bonus.value)}`).join(", ") : "nessuno"}</p>
    </section>
    <section class="card">
      <h3>Membri</h3>
      ${state.members.map((member) => `<p>${member.is_anonymous ? "Utente Anonimo" : escapeHtml(member.nickname ?? "Membro")} ${member.device_id === group.created_by_device_id ? "· ADMIN" : ""}</p>`).join("")}
    </section>
  `);
}

function renderProfile(): string {
  const profile = state.profile;
  if (!profile) return renderOnboarding();
  const ownRatings = state.ratings.filter((rating) => rating.device_id === profile.deviceId);
  return renderShell(`
    <section class="section-heading"><div><p class="eyebrow">PROFILO LOCALE</p><h2>${escapeHtml(profile.nickname)}</h2></div></section>
    <section class="card form-stack">
      <p>${profile.anonymous ? "Partecipazione anonima attiva" : "Profilo visibile agli altri membri"}</p>
      <p><small>ID dispositivo:</small><br /><code>${escapeHtml(profile.deviceId)}</code></p>
      <p><strong>${ownRatings.length}</strong> voti espressi</p>
      <button class="ghost" data-action="edit-profile">Modifica profilo</button>
    </section>
  `);
}

function render(): void {
  if (!state.profile) {
    app.innerHTML = renderOnboarding();
  } else if (state.loading) {
    app.innerHTML = renderShell(`<div class="loading card"><span class="spinner"></span><p>Caricamento...</p></div>`);
  } else if (state.error) {
    app.innerHTML = renderShell(`<div class="empty card"><h2>Si è verificato un errore</h2><p>${escapeHtml(state.error)}</p><button class="primary" data-action="refresh">Riprova</button></div>`);
  } else {
    const views: Record<View, () => string> = {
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

async function refreshData(): Promise<void> {
  const group = selectedGroup();
  if (!group) return;
  state.loading = true;
  state.error = "";
  render();
  try {
    const data = await loadGroupData(group.id);
    state.subjects = data.subjects;
    state.ratings = data.ratings;
    state.members = data.members;
  } catch (error) {
    state.error = error instanceof Error ? error.message : "Impossibile caricare i dati.";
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

async function initialize(): Promise<void> {
  if (!isConfigured) {
    state.error = "Configura VITE_SUPABASE_URL e VITE_SUPABASE_ANON_KEY.";
    render();
    return;
  }
  if (!state.profile) {
    render();
    return;
  }

  state.loading = true;
  render();
  try {
    const deviceId = await ensureAuthenticatedDeviceId();
    if (state.profile && state.profile.deviceId !== deviceId) {
      state.profile = { ...state.profile, deviceId };
      saveProfile(state.profile);
    }
    state.groups = await loadGroups(loadGroupCodes());
    state.selectedGroupId = state.groups[0]?.id ?? null;
    if (state.selectedGroupId) {
      await refreshData();
      subscribeToGroup(state.selectedGroupId);
    }
  } catch (error) {
    state.error = error instanceof Error ? error.message : "Impossibile caricare i gruppi.";
  } finally {
    state.loading = false;
    render();
  }
}

function bindEvents(): void {
  document.querySelector("#onboarding-form")?.addEventListener("submit", async (event) => {
    event.preventDefault();
    const form = event.currentTarget as HTMLFormElement;
    const formData = new FormData(form);
    const nickname = String(formData.get("nickname") ?? "").trim();
    const code = String(formData.get("code") ?? "").trim();
    const anonymous = formData.get("anonymous") === "on";
    if (!nickname || !code) return;

    state.loading = true;
    state.error = "";
    render();
    try {
      const deviceId = await ensureAuthenticatedDeviceId();
      const profile = ensureProfile(nickname, anonymous, deviceId);
      const group = await joinGroup(code, profile);
      addGroupCode(group.invite_code);
      state.profile = profile;
      state.groups = [group];
      state.selectedGroupId = group.id;
      await refreshData();
    } catch (error) {
      state.error = error instanceof Error ? error.message : "Ingresso al gruppo non riuscito.";
    } finally {
      state.loading = false;
      render();
    }
  });

  document.querySelectorAll<HTMLButtonElement>("[data-view]").forEach((button) => {
    button.addEventListener("click", () => {
      state.view = button.dataset.view as View;
      state.selectedSubjectId = null;
      render();
    });

    document.querySelector<HTMLSelectElement>(".group-select")?.addEventListener("change", async (event) => {
      state.selectedGroupId = (event.currentTarget as HTMLSelectElement).value;
      state.selectedSubjectId = null;
      state.view = "dashboard";
      await refreshData();
      subscribeToGroup(state.selectedGroupId);
    });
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

  document.querySelector("[data-action='edit-profile']")?.addEventListener("click", () => {
    const profile = state.profile;
    if (!profile) return;
    const nickname = window.prompt("Nickname", profile.nickname)?.trim();
    if (!nickname) return;
    state.profile = { ...profile, nickname };
    saveProfile(state.profile);
    render();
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
        String(data.get("subjectType")) as "REAL" | "FICTIONAL",
      );
      state.subjects.push(subject);
      state.selectedSubjectId = subject.id;
      state.view = "rating";
    } catch (error) {
      state.error = error instanceof Error ? error.message : "Creazione soggetto non riuscita.";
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
      await saveRating(subject, { ...profile, anonymous }, scores, awardedBonuses, String(data.get("note") ?? ""));
      state.profile = { ...profile, anonymous };
      saveProfile(state.profile);
      await refreshData();
      state.view = "dashboard";
      state.selectedSubjectId = null;
    } catch (error) {
      state.error = error instanceof Error ? error.message : "Invio voto non riuscito.";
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
