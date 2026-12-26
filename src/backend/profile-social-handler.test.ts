import { createHash } from "node:crypto";
import { expect, it, vi } from "vitest";
import { createProfileSocialHandler, type SocialState } from "./profile-social-handler";
import { profileLevel } from "../domain/profile-study";
import type { HandleRegistry } from "./profile-handle-handler";
import type { SocialFeed } from "../domain/profile-social";
import { studyActivitySummary } from "./study-activity-summary";
import { groupedActivities, groupedNotices, meaningfulActivity } from "../domain/activity-feed";
import { ALL_ACHIEVEMENTS } from "../domain/math-achievements";
import { encodeAchievements, compactAchievementAction } from "../domain/achievement-wire";
const key = (uid: string) => createHash("sha256").update(uid).digest("hex");
it("conquistas de Inglês chegam ao sino e feed uma vez, respeitando leitura, privacidade e bloqueio", async () => {
  const start = Date.parse("2026-10-17T12:00:00Z");
  const app = setup();
  await app.request("b", { action: "follow", username: "alice" });
  await app.request("a", { action: "activity-privacy", enabled: true });
  app.advance(5000);
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievements: ["english-part-0"],
    achievementDates: { "english-part-0": new Date(start + 2000).toISOString() },
  });
  await app.request("a", { action: "publish-activities" });
  const first = await app.feed("b", "rewards=1");
  expect(first.activities?.filter((item) => item.ref === "english-part-0")).toHaveLength(1);
  expect(
    first.notifications.filter((item) => item.activity?.ref === "english-part-0"),
  ).toHaveLength(1);
  await app.request("b", { action: "read" });
  await app.request("a", { action: "publish-activities" });
  const repeated = await app.feed("b", "rewards=1");
  expect(
    repeated.notifications.filter((item) => item.activity?.ref === "english-part-0"),
  ).toHaveLength(1);
  expect(repeated.notifications.find((item) => item.activity?.ref === "english-part-0")?.read).toBe(
    true,
  );
  await app.request("a", { action: "activity-privacy", enabled: false });
  const hidden = await app.feed("b", "rewards=1");
  expect(hidden.activities?.some((item) => item.ref === "english-part-0")).toBe(false);
  expect(hidden.notifications.some((item) => item.activity?.ref === "english-part-0")).toBe(false);
  await app.request("b", { action: "block", username: "alice" });
  expect(
    (await app.feed("b", "rewards=1")).notifications.some(
      (item) => item.activity?.ref === "english-part-0",
    ),
  ).toBe(false);
});
it("o nível público acompanha o XP publicado, mesmo parado no último acesso ao site", async () => {
  const app = setup();
  const share = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
  };
  await app.request("a", {
    ...share,
    details: { level: 2, streaks: { pomodoro: 0, timer: 0, islands: 0 }, socialLinks: [] },
  });
  await app.request("a", { ...share, xp: { practice: 1000, chess: 0 } });
  const seen = (await app.feed("b", "username=alice")).profile;
  expect(seen?.details?.level).toBe(profileLevel(1000).level);
  expect(seen!.details!.level).toBeGreaterThan(2);
});
it("sem detalhes do site, o nível sai do XP e nunca diminui o que já foi publicado", async () => {
  const app = setup();
  const share = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
  };
  await app.request("a", { ...share, xp: { practice: 100, chess: 0 } });
  expect((await app.feed("b", "username=alice")).profile?.details?.level).toBe(2);
  await app.request("a", {
    ...share,
    details: { level: 9, streaks: { pomodoro: 0, timer: 0, islands: 0 }, socialLinks: [] },
  });
  expect((await app.feed("b", "username=alice")).profile?.details?.level).toBe(9);
});
it("quem nunca publicou lê o próprio perfil como público, e as outras pessoas não", async () => {
  const app = setup();
  expect((await app.feed("a", "")).self.shared).toBe(true);
  expect((await app.feed("b", "username=alice")).profile?.shared).toBe(false);
});
it("preserva IDs, datas e três destaques de Inglês no pedido compacto e oculta após bloqueio", async () => {
  const app = setup();
  const ids = ALL_ACHIEVEMENTS.map(({ id }) => id);
  const dates = Object.fromEntries(ids.map((id) => [id, "2026-11-01T12:00:00.123Z"]));
  const legacy = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievements: ids,
    achievementDates: dates,
  };
  expect((await app.request("a", legacy)).status).toBe(413);
  const action = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievementWire: encodeAchievements(ids, dates),
    achievementFavorites: ["english-part-0", "english-correct-1", "general-pomodoro-bronze"],
  };
  expect((await app.request("a", action)).status).toBe(200);
  const profile = (await app.feed("b", "username=alice")).profile!;
  expect(profile.achievements).toEqual(ids);
  expect(profile.achievementDates).toEqual(dates);
  expect(profile.achievementFavorites).toEqual(action.achievementFavorites);
  expect((await app.request("a", { ...action, achievements: [] })).status).toBe(400);
  expect(
    (
      await app.request("a", {
        ...action,
        achievementWire: { v: 1, at: 0, items: [["unknown", null]] },
      })
    ).status,
  ).toBe(400);
  await app.request("b", { action: "block", username: "alice" });
  expect((await app.feed("b", "username=alice")).profile?.achievements).toBeUndefined();
});
it("publica até três destaques conquistados, permite limpar e oculta após bloqueio", async () => {
  const app = setup();
  const share = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievements: ["correct-1", "general-pomodoro-bronze"],
    achievementFavorites: ["general-pomodoro-bronze", "correct-1", "correct-10"],
  };
  expect((await app.request("a", share)).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile?.achievementFavorites).toEqual([
    "general-pomodoro-bronze",
    "correct-1",
  ]);
  expect(
    (await app.request("a", { ...share, achievementFavorites: ["correct-1", "correct-1"] })).status,
  ).toBe(400);
  expect(
    (
      await app.request("a", {
        ...share,
        achievementFavorites: ["correct-1", "correct-10", "correct-50", "correct-100"],
      })
    ).status,
  ).toBe(400);
  expect((await app.request("a", { ...share, achievementFavorites: [] })).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile?.achievementFavorites).toEqual([]);
  await app.request("b", { action: "block", username: "alice" });
  expect((await app.feed("b", "username=alice")).profile?.achievementFavorites).toBeUndefined();
});
it("bloqueio é bilateral, remove conexões e impede novas interações", async () => {
  const app = setup();
  await app.request("a", { action: "follow", username: "bob" });
  await app.request("b", { action: "follow", username: "alice" });
  expect((await app.request("a", { action: "block", username: "bob" })).status).toBe(200);
  expect((await app.feed("a", "username=bob")).profile).toMatchObject({
    blocked: true,
    followed: false,
    followsYou: false,
  });
  expect((await app.feed("a", "list=followers")).connections?.people).toEqual([]);
  expect((await app.request("b", { action: "follow", username: "alice" })).status).toBe(404);
  expect((await app.request("a", { action: "follow", username: "bob" })).status).toBe(403);
  expect((await app.feed("b", "search=alice")).results).toEqual([]);
  expect((await app.request("a", { action: "unblock", username: "bob" })).status).toBe(200);
  expect((await app.feed("a", "username=bob")).profile?.followed).toBe(false);
  expect((await app.request("b", { action: "follow", username: "alice" })).status).toBe(200);
});
it("não permite bloquear a si mesmo nem agir como visitante", async () => {
  const app = setup();
  expect((await app.request("a", { action: "block", username: "alice" })).status).toBe(400);
  expect((await app.request("guest", { action: "block", username: "alice" })).status).toBe(401);
});
it("publica conquistas visuais conhecidas e preserva-as no formato do Firebase", async () => {
  const app = setup();
  const share = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievements: ["correct-1"],
    achievementDates: { "correct-1": "2026-10-22T12:00:00Z", "correct-10": "2026-10-22T13:00:00Z" },
  };
  expect((await app.request("a", share)).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile?.achievements).toEqual(["correct-1"]);
  expect((await app.feed("b", "username=alice")).profile?.achievementDates).toEqual({
    "correct-1": "2026-10-22T12:00:00Z",
  });
  expect(
    (await app.request("a", { ...share, achievementDates: { "correct-1": "invalid" } })).status,
  ).toBe(400);
  expect((await app.request("a", { ...share, achievements: ["not-real"] })).status).toBe(400);
  await app.request("b", { action: "block", username: "alice" });
  expect((await app.feed("b", "username=alice")).profile?.achievements).toBeUndefined();
  expect((await app.feed("b", "username=alice")).profile?.achievementDates).toBeUndefined();
});
it("compartilha somente metadados públicos validados da própria conta", async () => {
  const app = setup();
  const action = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    details: {
      level: 7,
      streaks: { islands: 4, timer: 0, pomodoro: 1, english: 3 },
      socialLinks: ["github.com/alice"],
    },
  };
  expect((await app.request("a", action)).status).toBe(200);
  const visited = await app.feed("b", "username=alice");
  expect(visited.profile?.details).toMatchObject({
    level: 7,
    streaks: action.details.streaks,
    socialLinks: [],
  });
  expect((await app.feed("b")).self.details).toBeUndefined();
  for (const details of [
    { ...action.details, level: -1 },
    { ...action.details, streaks: { ...action.details.streaks, english: -1 } },
    { ...action.details, streaks: { ...action.details.streaks, english: 1.5 } },
    { ...action.details, streaks: { ...action.details.streaks, english: 100001 } },
    { ...action.details, socialLinks: ["javascript:alert(1)"] },
    { ...action.details, streaks: { islands: -1, timer: 0, pomodoro: 0 } },
  ]) {
    expect((await app.request("a", { ...action, details })).status).toBe(400);
  }
});
it("avatar aposentado gravado em conta antiga volta como avatar padrão", async () => {
  const app = setup();
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
  });
  app.state().accounts[key("a")]!.display!.photoUrl = "/profile-avatars/leticia-coelho.svg";
  expect((await app.feed("b", "username=alice")).profile?.photoUrl).toBe(
    "/profile-avatars/helena.webp",
  );
});
it("detalhes inválidos gravados em conta antiga não invalidam o perfil", async () => {
  const app = setup();
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    details: { level: 3, streaks: { islands: 1, timer: 0, pomodoro: 0 }, socialLinks: [] },
  });
  app.state().accounts[key("a")]!.details!.socialLinks = ["@alice"];
  const profile = (await app.feed("b", "username=alice")).profile;
  expect(profile?.username).toBe("alice");
  expect(profile?.details).toBeUndefined();
});
it("lista vazia omitida pelo Firebase preserva nível e streaks públicos", async () => {
  const app = setup();
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    details: { level: 3, streaks: { islands: 2, timer: 0, pomodoro: 0 }, socialLinks: [] },
  });
  const details = app.state().accounts[key("a")]!.details!;
  Reflect.deleteProperty(details, "socialLinks");
  expect((await app.feed("b", "username=alice")).profile?.details).toMatchObject({
    level: 3,
    streaks: { islands: 2 },
    socialLinks: [],
  });
});
it("capa aposentada gravada em conta antiga volta como a capa padrão", async () => {
  const app = setup();
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
  });
  app.state().accounts[key("a")]!.display!.cover = "capa-antiga";
  expect((await app.feed("b", "username=alice")).profile?.cover).toBe("helena");
});
it.each(["foundations", "english"])(
  "resumo acumulado de %s preserva curtidas e não refaz aviso nem leitura",
  async (course) => {
    const activity = {
      id: "f".repeat(32),
      kind: "practice" as const,
      course,
      value: 10,
      at: Date.parse("2026-10-17T12:00:01Z"),
    };
    const app = setup(async () => [activity]);
    await app.request("a", { action: "activity-privacy", enabled: true });
    await app.request("b", { action: "follow", username: "alice" });
    app.advance(2000);
    await app.request("a", { action: "publish-activities" });
    await app.request("b", {
      action: "like-activity",
      username: "alice",
      activityId: activity.id,
      liked: true,
    });
    await app.request("b", { action: "read" });
    const before = (await app.feed("b")).notifications.find((item) => item.kind === "activity")!;
    activity.value = 20;
    activity.at += 1000;
    app.advance(2000);
    await app.request("a", { action: "publish-activities" });
    const feed = await app.feed("b");
    expect(feed.activities).toHaveLength(1);
    expect(feed.activities?.[0]).toMatchObject({ value: 20, course, liked: true });
    expect(feed.activities?.[0]?.likes).toHaveLength(1);
    expect(feed.notifications.filter((item) => item.kind === "activity")).toEqual([
      expect.objectContaining({
        at: before.at,
        read: true,
        activity: expect.objectContaining({ value: 20 }),
      }),
    ]);
  },
);
it("padrão ativo publica novas conquistas sem republicar histórico nem reativar opt-out", async () => {
  const activities = [
    {
      id: "c".repeat(32),
      kind: "focus" as const,
      value: 10,
      at: Date.parse("2026-10-17T11:59:00Z"),
    },
  ];
  const app = setup(async () => activities);
  await app.request("b", { action: "follow", username: "alice" });
  await app.request("a", { action: "publish-activities" });
  expect((await app.feed("b")).activities).toEqual([]);
  app.advance(2000);
  activities.push({
    ...activities[0]!,
    id: "d".repeat(32),
    at: Date.parse("2026-10-17T12:00:01Z"),
  });
  await app.request("a", { action: "publish-activities" });
  expect((await app.feed("b")).activities).toHaveLength(1);
  await app.request("a", { action: "activity-privacy", enabled: false });
  await app.request("a", { action: "publish-activities" });
  expect((await app.feed("a")).activitySharing).toBe(false);
  expect((await app.feed("b")).activities).toEqual([]);
});
it("atividades respeitam a desativação e registros salvos; curtidas são idempotentes e revogáveis", async () => {
  const activity = {
    id: "a".repeat(32),
    kind: "focus" as const,
    value: 25,
    at: Date.parse("2026-10-17T12:00:01Z"),
  };
  const app = setup(async () => [activity]);
  expect((await app.feed("a")).activitySharing).toBe(true);
  await app.request("a", { action: "activity-privacy", enabled: false });
  await app.request("b", { action: "follow", username: "alice" });
  await app.request("a", { action: "publish-activities" });
  expect((await app.feed("b")).activities).toEqual([]);
  await app.request("a", { action: "activity-privacy", enabled: true });
  app.advance(2000);
  await app.request("a", { action: "publish-activities" });
  expect((await app.feed("b")).activities).toHaveLength(1);
  expect((await app.feed("c")).activities).toEqual([]);
  expect((await app.feed("c", "username=alice")).activities).toHaveLength(1);
  const like = { action: "like-activity", username: "alice", activityId: activity.id, liked: true };
  await app.request("b", like);
  await app.request("b", like);
  expect(
    (await app.feed("a")).notifications.filter((notice) => notice.kind === "like"),
  ).toHaveLength(1);
  expect((await app.feed("b")).activities?.[0]?.likes).toEqual([{ username: "bob", name: "bob" }]);
  await app.request("b", { ...like, liked: false });
  expect(
    (await app.feed("a")).notifications.filter((notice) => notice.kind === "like"),
  ).toHaveLength(0);
  expect(
    (await app.request("a", { action: "publish-activities", title: "inventado" })).status,
  ).toBe(400);
  await app.request("a", { action: "activity-privacy", enabled: false });
  expect((await app.feed("a")).activitySharing).toBe(false);
  expect((await app.feed("b")).activities).toEqual([]);
  expect((await app.feed("b")).notifications.filter((notice) => notice.kind)).toEqual([]);
  expect((await app.request("b", like)).status).toBe(404);
});
it("listas usam perspectiva do visitante e remover seguidor preserva o vínculo inverso", async () => {
  const app = setup();
  await app.request("b", { action: "follow", username: "alice" });
  await app.request("a", { action: "follow", username: "bob" });
  const list = await app.feed("a", "list=followers");
  expect(
    list.connections?.people.map((person) => [person.username, person.followed, person.followsYou]),
  ).toEqual([["bob", true, true]]);
  expect(
    (await app.feed("c", "username=alice&list=followers")).connections?.people[0]?.followed,
  ).toBe(false);
  await app.request("a", { action: "remove-follower", username: "bob" });
  expect((await app.feed("a", "list=followers")).connections?.people).toEqual([]);
  expect((await app.feed("a", "list=following")).connections?.people[0]?.username).toBe("bob");
  expect((await app.feed("b")).self.following).toBe(0);
  expect((await app.feed("a")).notifications).toEqual([]);
  expect((await app.request("a", undefined, "list=unknown")).status).toBe(400);
  expect((await app.request("a", undefined, "list=followers&offset=-1")).status).toBe(400);
});
it("apresentação automática aceita capa oficial e impede publicação na conta trocada", async () => {
  const app = setup();
  const presentation = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/oliver.webp",
    cover: "ocean",
    expectedUsername: "alice",
  };
  expect((await app.request("a", presentation)).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile).toMatchObject({
    name: "Alice",
    cover: "ocean",
  });
  expect((await app.request("b", presentation)).status).toBe(409);
  expect(
    (await app.request("a", { ...presentation, cover: "https://outside.test/cover" })).status,
  ).toBe(400);
});
function setup(
  completedActivities?: () => Promise<import("./study-activity-summary").StudyActivity[]>,
  seen?: Parameters<typeof createProfileSocialHandler>[0]["seen"],
  earned?: Parameters<typeof createProfileSocialHandler>[0]["earned"],
) {
  let state: SocialState = { accounts: {} };
  let version = 0;
  let now = Date.parse("2026-10-17T12:00:00Z");
  let allowed = true;
  let conflict = false;
  const handles: HandleRegistry = {
    [key("a")]: { username: "alice" },
    [key("b")]: { username: "bob" },
    [key("c")]: { username: "carol" },
  };
  const handler = createProfileSocialHandler({
    ...(completedActivities ? { completedActivities } : {}),
    ...(seen ? { seen } : {}),
    ...(earned ? { earned } : {}),
    allowedOrigins: ["https://app.test"],
    identify: async (request) => {
      const uid = request.headers.get("x-test-uid");
      return uid
        ? {
            uid,
            anonymous: uid === "guest",
            emailVerified: true,
            ...(uid === "c" ? { createdAt: Date.parse("2026-10-07T12:00:00Z") } : {}),
          }
        : undefined;
    },
    handles: async () => handles,
    consume: async () => allowed,
    now: () => now,
    store: {
      read: async () => ({ value: structuredClone(state), version: String(version) }),
      write: async (value, expected) => {
        if (conflict) {
          conflict = false;
          version++;
          return false;
        }
        if (expected !== String(version)) return false;
        state = structuredClone(value);
        version++;
        return true;
      },
    },
  });
  function request(
    uid = "a",
    action?: Record<string, unknown>,
    query = "",
    method = action ? "POST" : "GET",
    origin = "https://app.test",
  ) {
    return handler(
      new Request(`https://app.test/api/profile-social${query ? `?${query}` : ""}`, {
        method,
        headers: { Origin: origin, "x-test-uid": uid, "Content-Type": "application/json" },
        ...(action ? { body: JSON.stringify(action) } : {}),
      }),
    );
  }
  const feed = async (uid: string, query = "") =>
    (await (await request(uid, undefined, query)).json()) as SocialFeed;
  return {
    request,
    feed,
    handles,
    state: () => state,
    advance: (ms: number) => (now += ms),
    deny: () => (allowed = false),
    conflict: () => (conflict = true),
  };
}

it("seguir é atômico, idempotente e gera aviso real com seguir de volta", async () => {
  const app = setup();
  expect((await app.request("a", { action: "follow", username: "bob" })).status).toBe(200);
  await app.request("a", { action: "follow", username: "bob" });
  let bob = await app.feed("b");
  expect(bob.self.followers).toBe(1);
  expect(bob.notifications).toHaveLength(1);
  expect(bob.notifications[0]?.person).toMatchObject({
    username: "alice",
    followed: false,
    followsYou: true,
  });
  await app.request("b", { action: "follow", username: "alice" });
  bob = await app.feed("b");
  expect(bob.notifications[0]?.person.followed).toBe(true);
  expect((await app.feed("a")).self.followers).toBe(1);
  expect(JSON.stringify(bob)).not.toContain(key("a"));
});
it("seguir novamente renova o aviso sem duplicar requisições de um vínculo já existente", async () => {
  const app = setup();
  await app.request("a", { action: "follow", username: "bob" });
  await app.request("b", { action: "read" });
  app.advance(1000);
  await app.request("a", { action: "unfollow", username: "bob" });
  expect((await app.feed("b")).self.followers).toBe(0);
  await app.request("a", { action: "follow", username: "bob" });
  expect((await app.feed("b")).notifications).toHaveLength(1);
  const renewed = (await app.feed("b")).notifications[0]!;
  expect(renewed.read).toBe(false);
  app.advance(1000);
  await app.request("a", { action: "follow", username: "bob" });
  expect((await app.feed("b")).notifications[0]?.at).toBe(renewed.at);
});
it("avisos expiram em 48 horas, mas as conexões não expiram", async () => {
  const app = setup();
  await app.request("a", { action: "follow", username: "bob" });
  app.advance(48 * 3600000);
  const bob = await app.feed("b");
  expect(bob.notifications).toEqual([]);
  expect(bob.self.followers).toBe(1);
});
it("somente nome e avatar autorizados podem ser compartilhados, sem email ou estudos", async () => {
  const app = setup();
  expect((await app.feed("b", "username=alice")).profile?.name).toBe("alice");
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice Silva",
    photoUrl: "/profile-avatars/alice.svg",
  });
  const other = await app.feed("b", "username=alice");
  expect(other.profile).toMatchObject({
    name: "Alice Silva",
    photoUrl: "/profile-avatars/alice.svg",
    shared: true,
  });
  expect((await app.feed("b", "search=alice%20silva")).results).toHaveLength(1);
  await app.request("a", { action: "share", enabled: false });
  expect((await app.feed("b", "username=alice")).profile?.name).toBe("alice");
  expect(
    (
      await app.request("a", {
        action: "share",
        enabled: true,
        name: "Alice",
        photoUrl: "https://external.test/photo.png",
      })
    ).status,
  ).toBe(400);
  expect(
    (
      await app.request("a", {
        action: "share",
        enabled: true,
        name: "Alice",
        photoUrl: "/profile-avatars/alice.svg",
        email: "private@test",
      })
    ).status,
  ).toBe(400);
});
it("sugere somente conexões de segundo grau reais", async () => {
  const app = setup();
  expect((await app.feed("a")).suggestions).toEqual([]);
  await app.request("a", { action: "follow", username: "bob" });
  await app.request("b", { action: "follow", username: "carol" });
  expect((await app.feed("a")).suggestions).toEqual([
    expect.objectContaining({ username: "carol", mutualCount: 1 }),
  ]);
});
it("excluir remove o perfil, suas relações e referências nas notificações", async () => {
  const app = setup();
  await app.request("a", { action: "follow", username: "bob" });
  await app.request("b", { action: "follow", username: "alice" });
  expect((await app.request("a", undefined, "", "DELETE")).status).toBe(200);
  expect(app.state().accounts[key("a")]).toBeUndefined();
  expect((await app.feed("b")).self.following).toBe(0);
  expect((await app.feed("b")).notifications).toEqual([]);
});
it("resolve renomeação por identidade e não entrega perfil de conta removida", async () => {
  const app = setup();
  await app.request("a", { action: "follow", username: "bob" });
  app.handles[key("a")]!.username = "alice_nova";
  expect((await app.feed("b")).notifications[0]?.person.username).toBe("alice_nova");
  delete app.handles[key("a")];
  expect((await app.feed("b")).notifications).toEqual([]);
  expect((await app.feed("b")).self.followers).toBe(0);
});
it("recusa origem externa, guests, perfis inexistentes, auto-seguir e troca de UID", async () => {
  const app = setup();
  expect((await app.request("a", undefined, "", "GET", "https://evil.test")).status).toBe(403);
  expect((await app.request("")).status).toBe(401);
  expect((await app.request("guest")).status).toBe(401);
  expect((await app.request("a", { action: "follow", username: "alice" })).status).toBe(400);
  expect((await app.request("a", { action: "follow", username: "nobody" })).status).toBe(404);
  expect((await app.request("a", { action: "follow", username: "bob", uid: "b" })).status).toBe(
    400,
  );
  expect((await app.request("unregistered")).status).toBe(409);
  app.deny();
  expect((await app.request()).status).toBe(429);
});
it("repete CAS em conflito e não perde uma conexão", async () => {
  const app = setup();
  app.conflict();
  expect((await app.request("a", { action: "follow", username: "bob" })).status).toBe(200);
  expect((await app.feed("b")).self.followers).toBe(1);
});

it("aceita objetos vazios omitidos pelo transporte do Firebase", async () => {
  const app = setup();
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
  });
  const account = app.state().accounts[key("a")] as Partial<SocialState["accounts"][string]>;
  delete account.following;
  delete account.notices;
  expect((await app.feed("a")).self.followers).toBe(0);
  expect((await app.request("a", { action: "follow", username: "bob" })).status).toBe(200);
});

const iso = (ms: number) => new Date(ms).toISOString();
it("publica até três cartas favoritas obtidas, preserva ordem e [] removido, e oculta no bloqueio", async () => {
  const app = setup();
  const share = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    cards: ["major-17", "cups-01", "wands-05"],
    cardDates: { "major-17": "2026-10-10T10:00:00.000Z", "cups-01": "2026-10-11T10:00:00Z" },
    cardFavorites: ["wands-05", "major-17", "major-18"],
  };
  expect((await app.request("a", share)).status).toBe(200);
  const profile = (await app.feed("b", "username=alice")).profile;
  // major-18 não foi obtida, então não vira destaque público.
  expect(profile?.cardFavorites).toEqual(["wands-05", "major-17"]);
  for (const bad of [
    { cards: ["inexistente"] },
    { cards: ["major-00", "major-01", "major-02", "major-03"] },
    {
      cards: Array.from(
        { length: 78 },
        (_, i) =>
          ["major", "wands", "cups", "swords", "pentacles"][Math.floor(i / 20)] +
          "-" +
          String(i % 14).padStart(2, "0"),
      ),
    },
    {
      cardDates: {
        "major-17": "2026-10-10T10:00:00Z",
        "cups-01": "2026-10-10T10:00:00Z",
        "wands-05": "2026-10-10T10:00:00Z",
        "major-00": "2026-10-10T10:00:00Z",
      },
    },
    { cards: ["major-17", "major-17"] },
    { cardFavorites: ["major-17", "cups-01", "wands-05", "major-00"] },
    { cardFavorites: ["major-17", "major-17"] },
    { cardDates: { "major-17": "ontem" } },
    { cardDates: { inexistente: "2026-10-10T10:00:00Z" } },
    { uid: "a" },
  ])
    expect((await app.request("a", { ...share, ...bad })).status).toBe(400);
  expect((await app.request("a", { ...share, cardFavorites: [] })).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile?.cardFavorites).toEqual([]);
  await app.request("b", { action: "block", username: "alice" });
  const blockedView = (await app.feed("b", "username=alice")).profile;
  expect([blockedView?.cards, blockedView?.cardDates, blockedView?.cardFavorites]).toEqual([
    undefined,
    undefined,
    undefined,
  ]);
  await app.request("b", { action: "unblock", username: "alice" });
  await app.request("a", { action: "block", username: "bob" });
  expect((await app.feed("b", "username=alice")).profile).toBeUndefined();
});

it("cartas e conquistas viram eventos com ID estável, só para a versão nova", async () => {
  const start = Date.parse("2026-10-17T12:00:00Z");
  const card = {
    id: "e".repeat(32),
    kind: "card" as const,
    ref: "major-17",
    value: 1,
    at: start + 3000,
  };
  const app = setup(async () => [card]);
  await app.request("b", { action: "follow", username: "alice" });
  await app.request("a", { action: "publish-activities" });
  app.advance(5000);
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievements: ["correct-1"],
    achievementDates: { "correct-1": iso(start + 2000) },
  });
  await app.request("a", { action: "publish-activities" });
  const modern = await app.feed("b", "rewards=1");
  expect(modern.activities?.map((a) => [a.kind, a.ref])).toEqual(
    expect.arrayContaining([
      ["card", "major-17"],
      ["achievement", "correct-1"],
    ]),
  );
  expect(modern.activities).toHaveLength(2);
  expect(modern.activities?.find((a) => a.kind === "card")?.at).toBe(card.at);
  expect(JSON.stringify(modern.activities)).not.toContain(key("a"));
  // Cliente antigo não recebe kind novo nem avisos dele, e o feed segue utilizável.
  const legacy = await app.feed("b");
  expect(legacy.activities).toEqual([]);
  expect(legacy.notifications.every((n) => n.kind === undefined)).toBe(true);
  expect(legacy.self.username).toBe("bob");
  expect(modern.notifications.filter((n) => n.kind === "activity")).toHaveLength(2);
  // Republicar não duplica evento nem reabre o aviso lido.
  await app.request("b", { action: "read" });
  await app.request("a", { action: "publish-activities" });
  const again = await app.feed("b", "rewards=1");
  expect(again.activities).toHaveLength(2);
  expect(again.notifications.every((n) => n.read)).toBe(true);
  // Curtir é idempotente, e o aviso de curtida também é filtrado para o cliente antigo.
  const like = { action: "like-activity", username: "alice", activityId: card.id, liked: true };
  await app.request("b", like, "rewards=1");
  await app.request("b", like, "rewards=1");
  const liked = await app.feed("a", "rewards=1");
  expect(liked.notifications.filter((n) => n.kind === "like")).toHaveLength(1);
  expect(liked.notifications.find((n) => n.kind === "like")?.activity?.ref).toBe("major-17");
  expect((await app.feed("a")).notifications.some((n) => n.kind === "like")).toBe(false);
});

it("eventos de prêmio respeitam janela, consentimento e bloqueio", async () => {
  const start = Date.parse("2026-10-17T12:00:00Z");
  const old = {
    id: "1".repeat(32),
    kind: "card" as const,
    ref: "cups-01",
    value: 1,
    at: start - 1000,
  };
  const fresh = {
    id: "2".repeat(32),
    kind: "card" as const,
    ref: "cups-02",
    value: 1,
    at: start + 1000,
  };
  const app = setup(async () => [old, fresh]);
  await app.request("b", { action: "follow", username: "alice" });
  await app.request("a", { action: "publish-activities" });
  app.advance(2000);
  await app.request("a", { action: "publish-activities" });
  // Obtido antes de ativar o compartilhamento não é publicado retroativamente.
  expect((await app.feed("b", "rewards=1")).activities?.map((a) => a.ref)).toEqual(["cups-02"]);
  await app.request("b", { action: "block", username: "alice" });
  expect((await app.feed("b", "rewards=1")).activities).toEqual([]);
  await app.request("b", { action: "unblock", username: "alice" });
  await app.request("a", { action: "activity-privacy", enabled: false });
  expect((await app.feed("b", "rewards=1")).activities).toEqual([]);
});

it("isola os destaques de cada conta e limpa com [] sem tocar nas outras", async () => {
  const app = setup();
  const base = { action: "share", enabled: true, photoUrl: "/profile-avatars/alice.svg" };
  await app.request("a", {
    ...base,
    name: "Alice",
    cards: ["major-17"],
    cardFavorites: ["major-17"],
  });
  await app.request("b", { ...base, name: "Bob", cards: ["cups-01"], cardFavorites: ["cups-01"] });
  expect((await app.feed("c", "username=alice")).profile?.cardFavorites).toEqual(["major-17"]);
  expect((await app.feed("c", "username=bob")).profile?.cardFavorites).toEqual(["cups-01"]);
  await app.request("a", { ...base, name: "Alice", cards: [], cardFavorites: [] });
  const cleared = (await app.feed("c", "username=alice")).profile;
  expect([cleared?.cards, cleared?.cardFavorites]).toEqual([[], []]);
  expect((await app.feed("c", "username=bob")).profile?.cardFavorites).toEqual(["cups-01"]);
});

it("publica somente IDs de decoração conhecidos e preserva o perfil visitado", async () => {
  const app = setup();
  const share = {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    cover: "pride",
    details: {
      level: 1,
      streaks: { pomodoro: 0, timer: 0, islands: 0 },
      socialLinks: [],
      frame: "bi",
      background: "geometry",
    },
  };
  expect((await app.request("a", share)).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile).toMatchObject({
    cover: "pride",
    details: { frame: "bi", background: "geometry" },
  });
  expect(
    (
      await app.request("a", {
        ...share,
        details: { ...share.details, frame: "https://evil.example" },
      })
    ).status,
  ).toBe(400);
});

it("publica a coleção ampliada com datas distintas em v3 dentro do limite da API", async () => {
  const app = setup();
  const ids = ALL_ACHIEVEMENTS.map(({ id }) => id);
  const dates = Object.fromEntries(
    ids.map((id, index) => [id, new Date(1793520000123 + index * 86400123).toISOString()]),
  );
  const action = compactAchievementAction({
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievements: ids,
    achievementDates: dates,
    achievementFavorites: ["english-part-0"],
  });
  expect("achievementWire" in action && action.achievementWire?.v).toBe(3);
  expect((await app.request("a", action)).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile).toMatchObject({
    achievements: ids,
    achievementDates: dates,
  });
});

it("publica progressão e conquista inglesas no sino com consentimento, leitura e bloqueio compartilhados", async () => {
  const start = Date.parse("2026-10-17T12:00:00Z");
  const records = Array.from({ length: 100 }, (_, index) => ({
    id: `english:arcade:r:${index}`,
    islandId: "english",
    completedAt: new Date(start + 1000 + index).toISOString(),
    answers: 1,
    correct: 1,
    englishAttempt: {
      curriculum: 4,
      area: "english",
      part: 0,
      mode: "practice",
      questions: [index],
      correctQuestions: [index],
    },
  }));
  const final = {
    id: "english:arcade:final",
    islandId: "english",
    completedAt: new Date(start + 1100).toISOString(),
    answers: 5,
    correct: 5,
    englishAttempt: {
      curriculum: 4,
      area: "english",
      part: 0,
      mode: "final",
      questions: [0, 1, 2, 3, 4],
      correctQuestions: [0, 1, 2, 3, 4],
    },
  };
  const raw = JSON.stringify({ practiceActivities: [...records, final] });
  const app = setup(async () => studyActivitySummary(raw, start + 2000));
  await app.request("a", { action: "activity-privacy", enabled: true });
  await app.request("b", { action: "follow", username: "alice" });
  app.advance(2000);
  await app.request("a", {
    action: "share",
    enabled: true,
    name: "Alice",
    photoUrl: "/profile-avatars/alice.svg",
    achievements: ["english-part-0"],
    achievementDates: { "english-part-0": final.completedAt },
  });
  await app.request("a", { action: "publish-activities" });
  const first = await app.feed("b", "rewards=1");
  expect(first.activities).toEqual(
    expect.arrayContaining([
      expect.objectContaining({ kind: "practice", course: "english", value: 105 }),
      expect.objectContaining({ kind: "module", course: "english", level: 0 }),
      expect.objectContaining({ kind: "achievement", ref: "english-part-0" }),
    ]),
  );
  expect(first.activities).toHaveLength(3);
  await app.request("b", { action: "read" });
  await app.request("a", { action: "publish-activities" });
  const repeated = await app.feed("b", "rewards=1");
  expect(repeated.activities).toHaveLength(3);
  expect(repeated.notifications.filter((item) => item.kind === "activity")).toHaveLength(3);
  expect(repeated.notifications.every((item) => item.read)).toBe(true);
  await app.request("b", { action: "block", username: "alice" });
  expect((await app.feed("b", "rewards=1")).activities).toEqual([]);
  await app.request("b", { action: "unblock", username: "alice" });
  await app.request("a", { action: "activity-privacy", enabled: false });
  expect((await app.feed("b", "rewards=1")).activities).toEqual([]);
});

// Duas contas que se seguem, cada uma estuda depois de consentir e publica. Usa o servidor real, o
// leitor real do espaço de estudos (studyActivitySummary) e o agrupamento real que desenha a aba
// Atividades do sino. Não usa dados de produção nem rede.
const english = (
  id: string,
  at: number,
  part: number,
  mode: "practice" | "final",
  q: number[],
) => ({
  id,
  islandId: "english",
  completedAt: new Date(at).toISOString(),
  answers: q.length,
  correct: q.length,
  englishAttempt: { curriculum: 4, area: "english", part, mode, questions: q, correctQuestions: q },
});
const math = (id: string, at: number) => ({
  id,
  islandId: "mathematics:foundations",
  completedAt: new Date(at).toISOString(),
  answers: 12,
  correct: 10,
});
const bellOf = (feed: SocialFeed) => ({
  atividades: groupedActivities(feed.activities ?? []),
  grupos: groupedNotices(feed.notifications),
});
function twoAccounts() {
  const start = Date.parse("2026-10-17T12:00:00Z");
  const cloud: Record<string, unknown[]> = { a: [], b: [] };
  let clock = start;
  const owner = { current: "a" };
  const app = setup(async () =>
    studyActivitySummary(JSON.stringify({ practiceActivities: cloud[owner.current] }), clock),
  );
  const publish = async (uid: string) => {
    owner.current = uid;
    clock = Date.parse("2026-10-17T12:00:00Z") + (app.state() ? 0 : 0) + elapsed.ms;
    return app.request(uid, { action: "publish-activities" });
  };
  const elapsed = { ms: 0 };
  const advance = (ms: number) => {
    elapsed.ms += ms;
    app.advance(ms);
  };
  return { app, cloud, publish, advance, start, at: (ms: number) => start + ms };
}

it("duas contas que se seguem veem as atividades uma da outra, em Inglês e Matemática, no sino", async () => {
  const { app, cloud, publish, advance, at } = twoAccounts();
  await app.request("a", { action: "activity-privacy", enabled: true });
  await app.request("b", { action: "activity-privacy", enabled: true });
  await app.request("a", { action: "follow", username: "bob" });
  await app.request("b", { action: "follow", username: "alice" });
  advance(60_000);
  // Alice estuda Inglês (110 respostas e a prova da parte 0) e Matemática; Bob só Matemática.
  const practice = Array.from({ length: 100 }, (_, i) =>
    english(`en:a:${i}`, at(61_000 + i), 0, "practice", [i]),
  );
  cloud["a"] = [
    ...practice,
    english("en:a:final", at(62_000), 0, "final", [0, 1, 2, 3, 4]),
    math("m:a", at(63_000)),
  ];
  cloud["b"] = [math("m:b", at(64_000))];
  advance(120_000);
  expect((await publish("a")).status).toBe(200);
  expect((await publish("b")).status).toBe(200);

  const alice = await app.feed("a");
  const bob = await app.feed("b");
  const kinds = (feed: SocialFeed) =>
    (feed.activities ?? []).map(
      (item) => `${item.person.username}:${item.kind}:${item.course ?? ""}`,
    );
  // Cada um vê as próprias atividades e as do amigo.
  expect(kinds(alice)).toEqual(
    expect.arrayContaining([
      "alice:practice:english",
      "alice:module:english",
      "alice:practice:foundations",
      "bob:practice:foundations",
    ]),
  );
  expect(kinds(bob)).toEqual(expect.arrayContaining(kinds(alice)));
  // O que a aba desenha não fica vazio para nenhum dos dois.
  expect(bellOf(alice).atividades.length).toBeGreaterThanOrEqual(4);
  expect(bellOf(bob).atividades.length).toBeGreaterThanOrEqual(4);
  // Cada um recebe avisos só do OUTRO (nunca de si mesmo).
  const noticeOwners = (feed: SocialFeed) =>
    feed.notifications.filter((n) => n.kind === "activity").map((n) => n.person.username);
  expect(new Set(noticeOwners(bob))).toEqual(new Set(["alice"]));
  expect(new Set(noticeOwners(alice))).toEqual(new Set(["bob"]));
  // Os avisos de atividade alimentam o contador de não lidos do sino (não viram grupos na lista).
  const unread = (feed: SocialFeed) =>
    feed.notifications.filter(
      (n) => n.kind === "activity" && !n.read && n.activity && meaningfulActivity(n.activity),
    ).length;
  expect(unread(bob)).toBeGreaterThanOrEqual(3);
  expect(unread(alice)).toBeGreaterThanOrEqual(1);
});

it("sem atividades no espaço da nuvem a aba fica vazia para as duas contas, mesmo seguindo-se", async () => {
  const { app, publish, advance } = twoAccounts();
  await app.request("a", { action: "activity-privacy", enabled: true });
  await app.request("b", { action: "activity-privacy", enabled: true });
  await app.request("a", { action: "follow", username: "bob" });
  await app.request("b", { action: "follow", username: "alice" });
  advance(120_000);
  expect((await publish("a")).status).toBe(200);
  expect((await publish("b")).status).toBe(200);
  for (const uid of ["a", "b"]) {
    const feed = await app.feed(uid);
    expect(feed.activities).toEqual([]);
    expect(bellOf(feed).atividades).toEqual([]);
    expect(feed.notifications.filter((notice) => notice.kind === "activity")).toEqual([]);
    // O aviso de "começou a seguir" continua existindo: seguir não depende de atividades.
    expect(bellOf(feed).grupos.length).toBeGreaterThan(0);
  }
});

it("atividade feita ANTES de consentir não aparece; só a feita depois", async () => {
  const { app, cloud, publish, advance, at } = twoAccounts();
  cloud["a"] = [math("antes", at(-3_600_000))];
  await app.request("a", { action: "activity-privacy", enabled: true });
  await app.request("b", { action: "follow", username: "alice" });
  advance(60_000);
  cloud["a"] = [math("antes", at(-3_600_000)), math("depois", at(30_000))];
  advance(60_000);
  expect((await publish("a")).status).toBe(200);
  const feed = await app.feed("b");
  expect(feed.activities).toHaveLength(1);
  expect(feed.activities?.[0]?.kind).toBe("practice");
});

it("sequência em dupla exige seguir dos dois lados, convite e aceite", async () => {
  const app = setup();
  const today = "2026-10-17";
  const streak = (uid: string, action: string, username: string) =>
    app.request(uid, { action, username, today }, "streaks=1");
  await app.request("a", { action: "follow", username: "bob" });
  expect((await streak("a", "streak-invite", "bob")).status).toBe(403);
  await app.request("b", { action: "follow", username: "alice" });
  expect((await streak("a", "streak-invite", "bob")).status).toBe(200);
  expect((await streak("b", "streak-accept", "alice")).status).toBe(200);
  for (const uid of ["a", "b"])
    await app.request(uid, { action: "streak-sync", days: [today], frozen: [], today });
  const feed = await app.feed("a", `streaks=1&today=${today}`);
  expect(feed.friendStreaks?.pairs[0]).toMatchObject({ status: "active", count: 1 });
  expect((await app.feed("a")).friendStreaks).toBeUndefined();
  await app.request("b", { action: "unfollow", username: "alice" });
  expect((await app.feed("a", `streaks=1&today=${today}`)).friendStreaks?.pairs).toEqual([]);
});
it("ranking global: só perfis públicos entram, ordenado por XP, com teto de salto e bloqueio nos dois sentidos", async () => {
  const app = setup();
  const share = (name: string, xp: { practice: number; chess: number }) => ({
    action: "share",
    enabled: true,
    name,
    photoUrl: "/profile-avatars/alice.svg",
    xp,
  });
  expect((await app.request("a", share("Alice", { practice: 900, chess: 300 }))).status).toBe(200);
  expect((await app.request("b", share("Bob", { practice: 500, chess: 450 }))).status).toBe(200);
  const practice = (await app.feed("b", "leaderboard=practice")) as unknown as {
    leaderboard: {
      entries: { rank: number; username: string; xp: number }[];
      mine: { rank: number; xp: number } | null;
    };
  };
  expect(practice.leaderboard.entries.map((e) => [e.rank, e.username, e.xp])).toEqual([
    [1, "alice", 900],
    [2, "bob", 500],
  ]);
  expect(practice.leaderboard.mine).toEqual({ rank: 2, xp: 500 });
  const chess = (await app.feed("a", "leaderboard=chess")) as unknown as {
    leaderboard: { entries: { username: string }[]; mine: { rank: number } | null };
  };
  expect(chess.leaderboard.entries.map((e) => e.username)).toEqual(["bob", "alice"]);
  expect(chess.leaderboard.mine?.rank).toBe(2);
  // Entradas inválidas e o salto limitado.
  expect((await app.request("a", share("Alice", { practice: 10, chess: 20 }))).status).toBe(400);
  expect((await app.request("a", share("Alice", { practice: -1, chess: 0 }))).status).toBe(400);
  await app.request("a", share("Alice", { practice: 9_000_000, chess: 8_000_000 }));
  const capped = (await app.feed("b", "leaderboard=practice")) as unknown as {
    leaderboard: { entries: { xp: number }[] };
  };
  expect(capped.leaderboard.entries[0]!.xp).toBe(8_000);
  // Repetir o envio na mesma hora não soma de novo.
  for (let i = 0; i < 10; i++)
    await app.request("a", share("Alice", { practice: 9_000_000, chess: 8_000_000 }));
  const repeated = (await app.feed("b", "leaderboard=practice")) as unknown as {
    leaderboard: { entries: { xp: number }[] };
  };
  expect(repeated.leaderboard.entries[0]!.xp).toBeLessThan(8_100);
  // Conta de dez dias, primeira publicação: o limite vem da idade informada pelo Firebase.
  await app.request("c", share("Carol", { practice: 9_000_000, chess: 0 }));
  expect(app.state().accounts[key("c")]?.xp?.practice).toBe(8_000 + 240 * 300);
  expect(
    ((await app.feed("b", "leaderboard=outro")) as unknown as { error?: string }).error,
  ).toBeDefined();
  // Quem bloqueou ou foi bloqueado some do ranking.
  await app.request("b", { action: "block", username: "alice" });
  const hidden = (await app.feed("b", "leaderboard=practice")) as unknown as {
    leaderboard: { entries: { username: string }[] };
  };
  expect(hidden.leaderboard.entries.map((e) => e.username)).toEqual(["carol", "bob"]);
});
it("liga da Olena: cada um só vê a própria sala, a semana fecha sozinha e o bloqueio não muda os lugares", async () => {
  type Reply = {
    league: {
      tier: number;
      endsAt: number;
      promoteTo: number;
      demoteFrom: number;
      entries: { rank: number; username: string; xp: number }[];
      mine: { rank: number; xp: number } | null;
      last: { rank: number; move: string } | null;
    } | null;
  };
  const app = setup();
  const send = (uid: string, name: string, practice: number, enabled = true) =>
    app.request(uid, {
      action: "share",
      enabled,
      name,
      photoUrl: "/profile-avatars/alice.svg",
      xp: { practice, chess: 0 },
    });
  const league = async (uid: string) =>
    ((await app.feed(uid, "league=1")) as unknown as Reply).league;
  expect(await league("a")).toBeNull();
  await send("a", "Alice", 400);
  await send("b", "Bob", 450);
  await send("c", "Carol", 5000);
  await send("a", "Alice", 480);
  await send("b", "Bob", 470);
  const mine = (await league("b"))!;
  expect(mine).toMatchObject({
    tier: 2,
    promoteTo: 3,
    demoteFrom: 8,
    mine: { rank: 2, xp: 20 },
    last: null,
  });
  expect(mine.entries.map((e) => [e.rank, e.username, e.xp])).toEqual([
    [1, "alice", 80],
    [2, "bob", 20],
  ]);
  expect((await league("c"))!.entries.map((e) => e.username)).toEqual(["carol"]);
  await app.request("b", { action: "block", username: "alice" });
  expect((await league("b"))!.entries.map((e) => [e.rank, e.username])).toEqual([[2, "bob"]]);
  await app.request("b", { action: "unblock", username: "alice" });
  app.advance(7 * 24 * 60 * 60 * 1000);
  const closed = (await league("a"))!;
  expect(closed).toMatchObject({ tier: 3, entries: [], mine: null, last: { rank: 1, move: "up" } });
  await send("a", "Alice", 500);
  expect((await league("a"))!).toMatchObject({
    tier: 3,
    mine: { rank: 1, xp: 20 },
    last: { move: "up" },
  });
  expect((await league("c"))!).toMatchObject({ tier: 5, last: { move: "stay" } });
  await send("a", "Alice", 500, false);
  expect(await league("a")).toBeNull();
});

const LOOK = "av1.r0.p3.c4.o0.s0.n0.b0.a1";
it("personagem montado: quem visita e os rankings recebem o que a pessoa publicou, e o app antigo não o apaga", async () => {
  const app = setup();
  const share = (extra: Record<string, unknown>) =>
    app.request("a", {
      action: "share",
      enabled: true,
      name: "Alice",
      photoUrl: "/profile-avatars/alice.svg",
      ...extra,
    });
  expect((await share({ avatar: LOOK, xp: { practice: 50, chess: 0 } })).status).toBe(200);
  expect((await app.feed("b", "username=alice")).profile?.avatar).toBe(LOOK);
  const board = (await app.feed("b", "leaderboard=practice")) as unknown as {
    leaderboard: { entries: { avatar?: string }[] };
  };
  expect(board.leaderboard.entries[0]?.avatar).toBe(LOOK);
  const room = (await app.feed("a", "league=1")) as unknown as {
    league: { entries: { avatar?: string }[] };
  };
  expect(room.league.entries[0]?.avatar).toBe(LOOK);
  await share({});
  expect((await app.feed("b", "username=alice")).profile?.avatar).toBe(LOOK);
  for (const avatar of ["av1.r999.p0.c0.o0.s0.n0.b0.a1", "<svg>", 3, "x".repeat(500)])
    expect((await share({ avatar })).status).toBe(400);
  await share({ enabled: false });
  expect((await app.feed("b", "username=alice")).profile?.avatar).toBeUndefined();
});
it("resumo do perfil: mostra fogo, elo e XP, apaga o fogo de quem parou e some no bloqueio", async () => {
  const app = setup();
  const share = (showcase: unknown) =>
    app.request("a", {
      action: "share",
      enabled: true,
      name: "Alice",
      photoUrl: "/profile-avatars/alice.svg",
      xp: { practice: 70, chess: 10 },
      showcase,
    });
  expect((await share({ streak: 6, day: "2026-10-17", elo: 820 })).status).toBe(200);
  const seen = async () => (await app.feed("b", "username=alice")).profile?.showcase;
  expect(await seen()).toEqual({ streak: 6, elo: 820, xp: 70 });
  app.advance(60 * 60 * 60 * 1000);
  expect(await seen()).toEqual({ streak: 0, elo: 820, xp: 70 });
  for (const bad of [
    { streak: -1, day: "2026-10-17", elo: 1 },
    { streak: 1, day: "2027-10-17", elo: 1 },
    { streak: 1, day: "ontem", elo: 1 },
    { streak: 1, day: "2026-10-17", elo: 1, extra: 1 },
    [],
  ])
    expect((await share(bad)).status).toBe(400);
  await app.request("b", { action: "block", username: "alice" });
  expect(await seen()).toBeUndefined();
});
it("XP do livro inteiro entra uma vez, sem virar vantagem na semana do ranking", async () => {
  const app = setup();
  const share = (practice: number, extra = {}) =>
    app.request("c", {
      action: "share",
      enabled: true,
      name: "Carol",
      photoUrl: "/profile-avatars/alice.svg",
      xp: { practice, chess: 0 },
      ...extra,
    });
  const showcase = { streak: 1, day: "2026-10-17", elo: 0 };
  const weekly = () => app.state().accounts[key("c")]?.league?.xp;
  await share(100);
  await share(150);
  expect(weekly()).toBe(50);
  await share(30_000, { showcase });
  expect(app.state().accounts[key("c")]?.xp?.practice).toBe(30_000);
  expect(weekly()).toBe(50);
  await share(30_040, { showcase });
  expect(weekly()).toBe(90);
  // Só a primeira vez: depois o ritmo volta a valer.
  await share(79_000, { showcase });
  expect(app.state().accounts[key("c")]?.xp?.practice).toBeLessThanOrEqual(38_040);
});
it("publicar e abrir o perfil informam o que a equipe pode ver; perfil fechado não leva personagem nem números", async () => {
  const seen = vi.fn();
  const app = setup(undefined, seen);
  const avatar = "av1.r0.p0.c0.o0.s0.n0.b0.a0";
  const share = { action: "share", name: "Alice", photoUrl: "/profile-avatars/alice.svg", avatar };
  await app.request("a", { ...share, enabled: true });
  const open = {
    handle: "alice",
    name: "Alice",
    profile: { avatar, stats: { streak: 0, elo: 0, xp: 0 } },
  };
  expect(seen).toHaveBeenLastCalledWith(expect.objectContaining({ uid: "a" }), open);
  await app.feed("a");
  expect(seen).toHaveBeenCalledTimes(2);
  expect(seen).toHaveBeenLastCalledWith(expect.objectContaining({ uid: "a" }), open);
  await app.request("a", { ...share, enabled: false });
  expect(seen).toHaveBeenLastCalledWith(expect.objectContaining({ uid: "a" }), {
    handle: "alice",
    profile: null,
  });
  await app.request("a", { action: "read" });
  expect(seen).toHaveBeenCalledTimes(3);
});
it("conquista nova de perfil público é avisada uma vez; antiga, repetida ou privada não", async () => {
  const earned = vi.fn();
  const app = setup(undefined, undefined, earned);
  const day = 86_400_000;
  const start = Date.parse("2026-10-17T12:00:00Z");
  const share = (ids: Record<string, number>, enabled = true) =>
    app.request("a", {
      action: "share",
      enabled,
      name: "Alice",
      photoUrl: "/profile-avatars/alice.svg",
      achievements: Object.keys(ids),
      achievementDates: Object.fromEntries(
        Object.entries(ids).map(([id, at]) => [id, new Date(at).toISOString()]),
      ),
    });
  const old = { "rounds-1": start - 30 * day };
  await share(old);
  expect(earned).not.toHaveBeenCalled();
  const next = { ...old, "rounds-5": start - 1000 };
  await share(next);
  expect(earned).toHaveBeenCalledTimes(1);
  expect(earned).toHaveBeenCalledWith("a", {
    person: { name: "Alice", handle: "alice" },
    ids: ["rounds-5"],
    total: 2,
  });
  // Um segundo aparelho atrasado tira a conquista e o primeiro a devolve: sem aviso repetido.
  await share(old);
  await share(next);
  expect(earned).toHaveBeenCalledTimes(1);
  // Ganha com o perfil fechado: não sai agora.
  await share({ ...next, "days-1": start - 500 }, false);
  expect(earned).toHaveBeenCalledTimes(1);
  await app.request("a", { action: "activity-privacy", enabled: false });
  await share({ ...next, "days-1": start - 500, "correct-1": start - 100 });
  expect(earned).toHaveBeenCalledTimes(1);
});
