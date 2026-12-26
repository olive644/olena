import { expect, it, vi } from "vitest";
import { createAccountInactivity } from "./account-inactivity";
const ref = "abcdef0123456789";
const WEEK = 7 * 86400000;
const ignore = async () => {};
function fixture() {
  let now = 2000000000000;
  let version = 0;
  let value: unknown = null;
  const fetcher = vi.fn(async (_input: RequestInfo | URL, init?: RequestInit) => {
    const url = String(_input);
    if (url.includes("orderBy=")) return Response.json(value ? { [ref]: value } : {});
    if (init?.method === "PUT") {
      const headers = new Headers(init.headers);
      if (headers.get("if-match") !== String(version)) return new Response(null, { status: 412 });
      value = JSON.parse(String(init.body));
      version++;
    }
    return Response.json(value, { headers: { etag: String(version) } });
  });
  return {
    tracker: createAccountInactivity(
      "https://db.test",
      async () => "server-token",
      fetcher,
      () => now,
    ),
    advance: (ms: number) => {
      now += ms;
    },
    value: () => value,
    account: {
      name: "Pessoa",
    },
    fetcher,
  };
}
it("avisa uma vez após 7 dias, roxo com nome, e volta a permitir após atividade", async () => {
  const s = fixture(),
    send = vi.fn(async () => {});
  await s.tracker.observe(s.account, ref, "Google", ignore);
  await s.tracker.sweep(send);
  expect(send).not.toHaveBeenCalled();
  s.advance(WEEK);
  await s.tracker.sweep(send);
  await s.tracker.sweep(send);
  expect(send).toHaveBeenCalledTimes(1);
  expect(send).toHaveBeenCalledWith(
    expect.objectContaining({
      name: "Pessoa",
      kind: "inactive",
      method: "Google",
    }),
  );
  await s.tracker.observe(s.account, ref, "Google", ignore);
  s.advance(WEEK);
  await s.tracker.sweep(send);
  expect(send).toHaveBeenCalledTimes(2);
  expect(JSON.stringify(s.value())).not.toContain("private-uid");
});
it("exclusão remove acompanhamento e retenção expirada não envia", async () => {
  const s = fixture(),
    send = vi.fn(async () => {});
  await s.tracker.observe(s.account, ref, "Google", ignore);
  await s.tracker.farewell(ref, ignore);
  expect(s.value()).toBeNull();
  await s.tracker.observe(s.account, ref, "Google", ignore);
  s.advance(30 * 86400000);
  await s.tracker.sweep(send);
  expect(send).not.toHaveBeenCalled();
  expect(s.value()).toBeNull();
});
it("concorrência e entrega incerta não duplicam aviso", async () => {
  const s = fixture(),
    send = vi.fn(async () => {});
  await s.tracker.observe(s.account, ref, "Google", ignore);
  s.advance(WEEK);
  await Promise.all([s.tracker.sweep(send), s.tracker.sweep(send)]);
  expect(send).toHaveBeenCalledTimes(1);
  await s.tracker.observe(s.account, ref, "Google", ignore);
  s.advance(WEEK);
  send.mockRejectedValueOnce(new Error("network"));
  await expect(s.tracker.sweep(send)).rejects.toThrow();
  await s.tracker.sweep(send);
  expect(send).toHaveBeenCalledTimes(2);
});
it("consulta do cron é limitada a 50 registros e gravação não recebe UID", async () => {
  const s = fixture();
  await s.tracker.observe(s.account, ref, "Google", ignore);
  await s.tracker.sweep(async () => {});
  expect(s.fetcher.mock.calls.some(([url]) => String(url).includes("limitToFirst=50"))).toBe(true);
  expect(JSON.stringify(s.fetcher.mock.calls)).not.toContain("private-uid");
});
const created = (s: ReturnType<typeof fixture>) => ({ ...s.account, createdAt: 2000000000000 });
const profile = { avatar: "av1.r0.p0.c0.o0.s0.n0.b0.a0", stats: { streak: 3, elo: 740, xp: 900 } };
it("conta nova espera o @ e o personagem e avisa uma vez só", async () => {
  const s = fixture(),
    send = vi.fn(async () => {});
  await s.tracker.observe(created(s), ref, "Google", send);
  expect(send).not.toHaveBeenCalled();
  s.advance(60_000);
  const seen = { ...created(s), handle: "caio", profile };
  await Promise.all([
    s.tracker.observe(seen, ref, "Google", send),
    s.tracker.observe(seen, ref, "Google", send),
  ]);
  s.advance(3_600_000);
  await s.tracker.observe(seen, ref, "Google", send);
  expect(send).toHaveBeenCalledTimes(1);
  expect(send).toHaveBeenCalledWith(
    expect.objectContaining({ kind: "created", handle: "caio", avatar: profile.avatar }),
  );
  // Quem acabou de chegar não tem números; eles só aparecem nos outros avisos.
  expect(JSON.stringify(send.mock.calls)).not.toContain("stats");
});
it("quem fecha o app antes de escolher o @ é avisado pela rotina diária", async () => {
  const s = fixture(),
    send = vi.fn(async () => {});
  await s.tracker.observe(created(s), ref, "Google", send);
  await s.tracker.sweep(send);
  expect(send).not.toHaveBeenCalled();
  s.advance(11 * 60_000);
  await s.tracker.sweep(send);
  await s.tracker.sweep(send);
  expect(send).toHaveBeenCalledTimes(1);
  expect(send).toHaveBeenCalledWith(expect.objectContaining({ kind: "created", handle: "" }));
  s.advance(WEEK);
  await s.tracker.sweep(send);
  expect(send).toHaveBeenLastCalledWith(expect.objectContaining({ kind: "inactive" }));
});
it("conta antiga vista pela primeira vez não é anunciada como nova", async () => {
  const s = fixture(),
    send = vi.fn(async () => {});
  const old = { ...s.account, createdAt: 2000000000000 - 3 * 86400000, handle: "ana", profile };
  await s.tracker.observe(old, ref, "Google", send);
  s.advance(3_600_000);
  await s.tracker.observe(old, ref, "Google", send);
  expect(send).not.toHaveBeenCalled();
});
it("exclusão avisa uma vez com o que estava guardado e apaga o registro", async () => {
  const s = fixture(),
    send = vi.fn(async () => {});
  await s.tracker.observe({ ...s.account, handle: "ana", profile }, ref, "Google", send);
  // A última consulta chega sem o perfil: não pode apagar o @ e o personagem guardados.
  s.advance(3_600_000);
  await s.tracker.observe(s.account, ref, "Google", send);
  await s.tracker.farewell(ref, send);
  await s.tracker.farewell(ref, send);
  expect(send).toHaveBeenCalledTimes(1);
  expect(send).toHaveBeenCalledWith(
    expect.objectContaining({ kind: "deleted", handle: "ana", stats: profile.stats }),
  );
  expect(s.value()).toBeNull();
});
it("fechar o perfil tira personagem e números dos avisos", async () => {
  const s = fixture();
  await s.tracker.observe({ ...s.account, handle: "ana", profile }, ref, "Google", ignore);
  await s.tracker.observe({ ...s.account, handle: "ana", profile: null }, ref, "Google", ignore);
  expect(s.value()).toMatchObject({ handle: "ana" });
  expect(JSON.stringify(s.value())).not.toMatch(/avatar|stats/);
});
