import { requireSupabase } from "./supabase";
import type { Group, Member, Profile, Rating, Subject } from "./types";

export async function joinGroup(code: string, profile: Profile): Promise<Group> {
  const { data, error } = await requireSupabase().rpc("join_group_by_invite_code", {
    p_invite_code: code.trim().toUpperCase(),
    p_nickname: profile.anonymous ? null : profile.nickname,
    p_avatar_data: null,
    p_anonymous: profile.anonymous,
    p_device_id: profile.deviceId,
  });

  if (error) throw error;
  const group = Array.isArray(data) ? data[0] : data;
  if (!group) throw new Error("Gruppo non trovato.");
  return group as Group;
}

export async function loadGroups(codes: string[]): Promise<Group[]> {
  if (codes.length === 0) return [];
  const { data, error } = await requireSupabase()
    .from("groups")
    .select("*")
    .in("invite_code", codes);
  if (error) throw error;
  return (data ?? []) as Group[];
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
      .from("group_members")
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
): Promise<void> {
  const { error } = await requireSupabase()
    .from("ratings")
    .upsert(
      {
        subject_instance_id: subject.id,
        device_id: profile.deviceId,
        author_nickname: profile.anonymous ? null : profile.nickname,
        is_anonymous: profile.anonymous,
        scores,
        awarded_bonuses: awardedBonuses,
        note: note.trim() || null,
        updated_at: new Date().toISOString(),
      },
      { onConflict: "subject_instance_id,device_id" },
    );
  if (error) throw error;
}

export async function createSubject(
  group: Group,
  profile: Profile,
  name: string,
  subtitle: string,
  subjectType: "REAL" | "FICTIONAL",
): Promise<Subject> {
  const { data, error } = await requireSupabase()
    .from("subject_instances")
    .insert({
      group_id: group.id,
      name: name.trim(),
      subtitle: subtitle.trim() || null,
      subject_type: subjectType,
      created_by_device_id: profile.deviceId,
    })
    .select()
    .single();
  if (error) throw error;
  return data as Subject;
}
