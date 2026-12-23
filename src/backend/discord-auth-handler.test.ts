import { describe, expect, it, vi } from "vitest";
import { createDiscordAuthHandler } from "./discord-auth-handler";
import { createMemoryRoomStore } from "./room-transaction";
import { createHash } from "node:crypto";

const origin = "https://olena.test";
function setup() {
  let now = Date.now();
  const store = createMemoryRoomStore(() => now);
  const resolve = vi.fn(async () => "firebase-owner");
  const mint = vi.fn(async () => "signed-custom-token");
  const fetcher = vi.fn<typeof fetch>(async (input) =>
    String(input).endsWith("/token")
      ? Response.json({ access_token: "discord-secret", token_type: "Bearer" })
      : Response.json({ id: "123456789012345678", username: "learner" }),
  );
  const identify = vi.fn<
    (request: Request) => Promise<{ uid: string; authTime?: number } | undefined>
  >(async () => ({
    uid: "existing-owner",
    authTime: Math.floor(now / 1000) - 30,
  }));
  const handler = createDiscordAuthHandler({
    clientId: "client",
    clientSecret: "secret",
    origin,
    allowedOrigins: [origin],
    store,
    fetchImpl: fetcher,
    resolve,
    mint,
    identify,
  });
  const request = (step: string, headers: Record<string, string> = {}) =>
    handler(
      new Request(`${origin}/api/olena?action=account-auth&step=${step}`, {
        method: "POST",
        headers: { origin, ...headers },
      }),
    );
  async function start(headers: Record<string, string> = {}) {
    const response = await request("start", headers);
    const { url } = (await response.json()) as { url: string };
    return {
      authorize: new URL(url),
      setCookie: response.headers.get("set-cookie")!,
      state: new URL(url).searchParams.get("state")!,
      cookie: response.headers.get("set-cookie")!.split(";")[0]!,
    };
  }
  const callback = (state: string, cookie: string, issuer = "https://discord.com") =>
    handler(
      new Request(
        `${origin}/api/olena?action=account-auth&step=callback&code=authorization-code&state=${state}&iss=${encodeURIComponent(issuer)}`,
        { headers: { cookie } },
      ),
    );
  return {
    start,
    request,
    callback,
    fetcher,
    resolve,
    mint,
    identify,
    expire: () => {
      now += 601000;
    },
  };
}

describe("Discord OAuth", () => {
  it("binds state and single-use exchange to the same browser, without URL tokens", async () => {
    const s = setup();
    const flow = await s.start();
    const response = await s.callback(flow.state, flow.cookie);
    expect(response.status).toBe(303);
    expect(flow.authorize.searchParams.get("scope")).toBe("identify email");
    expect(flow.authorize.searchParams.has("client_secret")).toBe(false);
    expect(flow.authorize.searchParams.get("code_challenge_method")).toBe("S256");
    const exchangeBody = new URLSearchParams(String(s.fetcher.mock.calls[0]?.[1]?.body));
    const verifier = exchangeBody.get("code_verifier")!;
    expect(createHash("sha256").update(verifier).digest("base64url")).toBe(
      flow.authorize.searchParams.get("code_challenge"),
    );
    expect(flow.authorize.searchParams.has("code_verifier")).toBe(false);
    expect(flow.setCookie).toMatch(/^__Host-/);
    expect(flow.setCookie).toContain("Path=/; HttpOnly; Secure; SameSite=Lax");
    expect(flow.setCookie).not.toContain("Domain=");
    const location = response.headers.get("location")!;
    expect(location).not.toContain("signed-custom-token");
    expect(location).not.toContain("discord-secret");
    const code = new URL(location).searchParams.get("discord")!;
    expect(s.mint).not.toHaveBeenCalled();
    const wrong = await s.request(`exchange&code=${code}`, {
      cookie: "__Host-olena_discord_oauth=xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx",
    });
    expect(wrong.status).toBe(403);
    const exchanged = await s.request(`exchange&code=${code}`, { cookie: flow.cookie });
    expect(exchanged.status).toBe(200);
    expect(await exchanged.json()).toEqual({ token: "signed-custom-token", linked: false });
    expect((await s.request(`exchange&code=${code}`, { cookie: flow.cookie })).status).toBe(403);
    expect((await s.callback(flow.state, flow.cookie)).status).toBe(403);
    expect(s.mint).toHaveBeenCalledTimes(1);
  });
  it("rejects cross-origin starts, missing cookies and expired state before provider calls", async () => {
    const s = setup();
    expect((await s.request("start", { origin: "https://evil.test" })).status).toBe(403);
    const flow = await s.start();
    expect((await s.callback(flow.state, "")).status).toBe(403);
    s.expire();
    expect((await s.callback(flow.state, flow.cookie)).status).toBe(403);
    expect(s.fetcher).not.toHaveBeenCalled();
  });
  it("rejects an unexpected OAuth issuer", async () => {
    const s = setup();
    const flow = await s.start();
    const response = await s.callback(flow.state, flow.cookie, "https://evil.test");
    expect(response.headers.get("location")).toContain("authError=discord");
    expect(s.fetcher).not.toHaveBeenCalled();
  });
  it("links only to the server-verified owner and never matches by email", async () => {
    const s = setup();
    const flow = await s.start({ authorization: "Bearer valid-token" });
    await s.callback(flow.state, flow.cookie);
    expect(s.resolve).toHaveBeenCalledWith(
      { id: "123456789012345678", name: "learner" },
      "existing-owner",
    );
    expect(s.identify).toHaveBeenCalledOnce();
  });
  it("consumes concurrent callbacks once", async () => {
    const s = setup();
    const flow = await s.start();
    const results = await Promise.all([
      s.callback(flow.state, flow.cookie),
      s.callback(flow.state, flow.cookie),
    ]);
    expect(results.map((r) => r.status).sort()).toEqual([303, 403]);
    expect(s.resolve).toHaveBeenCalledOnce();
  });
  it("does not issue a token after a provider failure", async () => {
    const s = setup();
    const flow = await s.start();
    s.fetcher.mockResolvedValueOnce(new Response("unavailable", { status: 503 }));
    expect((await s.callback(flow.state, flow.cookie)).headers.get("location")).toContain(
      "authError=discord",
    );
    expect(s.mint).not.toHaveBeenCalled();
  });
  it("limits starts per address across serverless instances through the shared store", async () => {
    const s = setup();
    const caller = { "x-vercel-forwarded-for": "203.0.113.7" };
    for (let index = 0; index < 60; index++)
      expect((await s.request("start", caller)).status).toBe(200);
    expect((await s.request("start", caller)).status).toBe(429);
    expect((await s.request("start", { "x-vercel-forwarded-for": "203.0.113.8" })).status).toBe(
      200,
    );
  });
  it("does not spend the per-address limit on callbacks and exchanges, so a classroom can log in", async () => {
    const s = setup();
    const caller = { "x-vercel-forwarded-for": "203.0.113.7" };
    for (let index = 0; index < 59; index++) await s.request("start", caller);
    for (let index = 0; index < 120; index++) {
      const response = await s.request("exchange", caller);
      expect(response.status).not.toBe(429);
    }
  });
  it("keeps the daily login budget for real starts: junk requests cannot lock everyone out", async () => {
    const s = setup();
    for (let index = 0; index < 2100; index++) {
      const junk = { "x-vercel-forwarded-for": `198.51.${index % 200}.${index % 250}` };
      await s.request(index % 2 ? "exchange" : "start&app=invalid", junk);
    }
    const victim = { "x-vercel-forwarded-for": "203.0.113.9" };
    expect((await s.request("start", victim)).status).toBe(200);
  });
  it("limits returns and exchanges from one address", async () => {
    const s = setup();
    const caller = { "x-vercel-forwarded-for": "203.0.113.7" };
    let last = 0;
    for (let index = 0; index < 601; index++) last = (await s.request("exchange", caller)).status;
    expect(last).toBe(429);
  });
  it("refuses to link a method with a stale login and stores no state", async () => {
    const s = setup();
    s.identify.mockResolvedValueOnce({
      uid: "existing-owner",
      authTime: Math.floor(Date.now() / 1000) - 600,
    });
    const response = await s.request("start", { authorization: "Bearer old-session" });
    expect(response.status).toBe(401);
    expect(await response.json()).toEqual({ error: "recent-login" });
    expect(response.headers.get("set-cookie")).toBeNull();
  });
  it("refuses a token without auth_time or from the future when linking", async () => {
    const s = setup();
    s.identify.mockResolvedValueOnce({ uid: "existing-owner" });
    expect((await s.request("start", { authorization: "Bearer a" })).status).toBe(401);
    s.identify.mockResolvedValueOnce({
      uid: "existing-owner",
      authTime: Math.floor(Date.now() / 1000) + 600,
    });
    expect((await s.request("start", { authorization: "Bearer b" })).status).toBe(401);
  });
  it("still lets a fresh login start without linking", async () => {
    const s = setup();
    expect((await s.request("start")).status).toBe(200);
  });
});

describe("Discord no aplicativo, sem cookie", () => {
  const secret = "s".repeat(43);
  const challenge = createHash("sha256").update(secret).digest("base64url");
  async function authorize(headers: Record<string, string> = {}) {
    const s = setup();
    const started = await s.request(`start&app=${challenge}`, headers);
    expect(started.headers.get("set-cookie")).toBeNull();
    const { url } = (await started.json()) as { url: string };
    const response = await s.callback(new URL(url).searchParams.get("state")!, "");
    const location = new URL(response.headers.get("location")!);
    expect(location.protocol).toBe("olenastudy:");
    return { s, code: location.searchParams.get("code")! };
  }

  it("só entrega a sessão a quem prova o segredo, uma única vez", async () => {
    const { s, code } = await authorize();
    expect(s.resolve).not.toHaveBeenCalled();
    const stranger = await s.request(`exchange&code=${code}`, {
      "x-olena-app-secret": "x".repeat(43),
    });
    expect(stranger.status).toBe(403);
    expect(s.resolve).not.toHaveBeenCalled();
    const owner = await s.request(`exchange&code=${code}`, { "x-olena-app-secret": secret });
    expect(await owner.json()).toEqual({ token: "signed-custom-token", linked: false });
    const again = await s.request(`exchange&code=${code}`, { "x-olena-app-secret": secret });
    expect(again.status).toBe(403);
  });

  it("só associa quando a troca vem da conta que pediu", async () => {
    const { s, code } = await authorize({ authorization: "Bearer owner" });
    expect(s.resolve).not.toHaveBeenCalled();
    s.identify.mockResolvedValueOnce({ uid: "someone-else" });
    const other = await s.request(`exchange&code=${code}`, { "x-olena-app-secret": secret });
    expect(other.status).toBe(401);
    expect(s.resolve).not.toHaveBeenCalled();
  });

  it("recusa desafio malformado", async () => {
    const s = setup();
    expect((await s.request("start&app=abc")).status).toBe(400);
  });
});
