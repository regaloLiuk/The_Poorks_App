import { requireSupabase } from "./supabase";
import type { AccountProfile, Group, Member, Profile, Rating, Subject } from "./types";

/** Account collegato alla sessione corrente, oppure null se il browser non ha effettuato l'accesso. */
export async function currentAccount(): Promise<AccountProfile | null> {
  const { data, error } = await requireSupabase().rpc("current_account");
  if (error) throw error;
  return (data as AccountProfile | null) ?? null;
}

/** Crea l'account e lo collega alla sessione corrente. */
export async function registerAccount(
  nickname: string,
  password: string,
): Promise<AccountProfile> {
  const { data, error } = await requireSupabase().rpc("register_account", {
    p_nickname: nickname.trim(),
    p_password: password,
    p_avatar_data: null,
  });
  if (error) throw error;
  if (!data) throw new Error("Registrazione non riuscita: riprova.");
  return data as AccountProfile;
}

/** Collega la sessione all'account; null se nickname o password non sono corretti. */
export async function loginAccount(nickname: string, password: string): Promise<AccountProfile | null> {
  const { data, error } = await requireSupabase().rpc("login_account", {
    p_nickname: nickname.trim(),
    p_password: password,
  });
  if (error) throw error;
  return (data as AccountProfile | null) ?? null;
}

/** Nickname univoco: il database lo aggiorna anche nei gruppi e nelle note non anonime. */
export async function updateAccountNickname(nickname: string): Promise<AccountProfile> {
  const { data, error } = await requireSupabase().rpc("update_account_nickname", {
    p_nickname: nickname.trim(),
  });
  if (error) throw error;
  if (!data) throw new Error("La sessione è scaduta: accedi di nuovo.");
  return data as AccountProfile;
}

/** false se la password attuale non è corretta; in caso di successo gli altri dispositivi vengono scollegati. */
export async function changeAccountPassword(currentPassword: string, newPassword: string): Promise<boolean> {
  const { data, error } = await requireSupabase().rpc("change_account_password", {
    p_current_password: currentPassword,
    p_new_password: newPassword,
  });
  if (error) throw error;
  return data === true;
}

/** Scollega la sessione del browser dall'account (le altre sessioni restano attive). */
export async function logoutAccount(): Promise<void> {
  const { error } = await requireSupabase().rpc("logout_account");
  if (error) throw error;
}

/** Gruppi in cui l'account è membro, compresi quelli aggiunti dall'app Android o da altri browser. */
export async function loadMemberGroups(userId: string): Promise<Group[]> {
  const memberships = await requireSupabase()
    .from("group_members")
    .select("group_id")
    .eq("user_id", userId);
  if (memberships.error) throw memberships.error;

  const rows = (memberships.data ?? []) as Array<{ group_id: string }>;
  const groupIds = [...new Set(rows.map((row) => row.group_id))];
  if (groupIds.length === 0) return [];

  const groups = await requireSupabase().from("groups").select("*").in("id", groupIds);
  if (groups.error) throw groups.error;
  return (groups.data ?? []) as Group[];
}

export async function joinGroup(code: string): Promise<Group> {
  const { data, error } = await requireSupabase().rpc("join_group_by_invite_code", {
    p_invite_code: code.trim().toUpperCase(),
  });

  if (error) throw error;
  const group = Array.isArray(data) ? data[0] : data;
  if (!group) throw new Error("Gruppo non trovato.");
  return group as Group;
}

export async function createGroup(input: {
  name: string;
  subjectType: "REAL" | "FICTIONAL";
  allowAnonymousRatings: boolean;
  countAnonymousInResults: boolean;
  categories: string[];
  bonuses: Array<{ name: string; value: number }>;
  scoreMax: number;
  scoreStep: number;
  commentsEnabled: boolean;
}): Promise<Group> {
  const { data, error } = await requireSupabase().rpc("create_group", {
    p_name: input.name,
    p_subject_type: input.subjectType,
    p_allow_anonymous_ratings: input.allowAnonymousRatings,
    p_count_anonymous_in_results: input.countAnonymousInResults,
    p_categories: input.categories,
    p_bonuses: input.bonuses,
    p_score_max: input.scoreMax,
    p_score_step: input.scoreStep,
    p_logo_uri: null,
    p_comments_enabled: input.commentsEnabled,
  });
  if (error) throw error;
  if (!data) throw new Error("Creazione gruppo non riuscita.");
  return data as Group;
}

export async function loadGroupData(groupId: string): Promise<{
  subjects: Subject[];
  ratings: Rating[];
  members: Member[];
}> {
  const [subjectsResponse, membersResponse] = await Promise.all([
    requireSupabase()
      .from("subject_instances")
      .select("*")
      .eq("group_id", groupId)
      .order("created_at", { ascending: true }),
    requireSupabase()
      .from("group_member_profiles")
      .select("*")
      .eq("group_id", groupId)
      .order("joined_at", { ascending: true }),
  ]);

  if (subjectsResponse.error) throw subjectsResponse.error;
  if (membersResponse.error) throw membersResponse.error;

  const subjects = (subjectsResponse.data ?? []) as Subject[];
  const subjectIds = subjects.map((subject) => subject.id);
  let ratings: Rating[] = [];

  if (subjectIds.length > 0) {
    const ratingsResponse = await requireSupabase()
      .from("ratings")
      .select("*")
      .in("subject_instance_id", subjectIds)
      .order("updated_at", { ascending: false });
    if (ratingsResponse.error) throw ratingsResponse.error;
    ratings = (ratingsResponse.data ?? []) as Rating[];
  }

  return {
    subjects,
    ratings,
    members: (membersResponse.data ?? []) as Member[],
  };
}

export async function saveRating(
  subject: Subject,
  profile: Profile,
  scores: number[],
  awardedBonuses: number[],
  note: string,
  anonymous: boolean,
): Promise<void> {
  const { error } = await requireSupabase()
    .from("ratings")
    .upsert(
      {
        subject_instance_id: subject.id,
        user_id: profile.userId,
        author_nickname: anonymous ? null : profile.nickname,
        is_anonymous: anonymous,
        scores,
        awarded_bonuses: awardedBonuses,
        note: note.trim() || null,
        updated_at: new Date().toISOString(),
      },
      { onConflict: "subject_instance_id,user_id" },
    );
  if (error) throw error;
}

export async function createSubject(
  group: Group,
  profile: Profile,
  name: string,
  subtitle: string,
  subjectType: "REAL" | "FICTIONAL",
  avatarData: string | null,
  sourceUrl: string | null,
): Promise<Subject> {
  const { data, error } = await requireSupabase()
    .from("subject_instances")
    .insert({
      group_id: group.id,
      name: name.trim(),
      subtitle: subtitle.trim() || null,
      subject_type: subjectType,
      avatar_data: avatarData,
      source_url: sourceUrl,
      created_by_user_id: profile.userId,
    })
    .select()
    .single();
  if (error) throw error;
  return data as Subject;
}

export async function updateSubject(
  subjectId: string,
  name: string,
  subtitle: string,
  avatarData: string | null,
  sourceUrl: string | null,
): Promise<Subject> {
  const { data, error } = await requireSupabase()
    .from("subject_instances")
    .update({
      name: name.trim(),
      subtitle: subtitle.trim() || null,
      avatar_data: avatarData,
      source_url: sourceUrl,
    })
    .eq("id", subjectId)
    .select()
    .single();
  if (error) throw error;
  return data as Subject;
}
