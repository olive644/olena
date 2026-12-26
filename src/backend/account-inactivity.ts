import type { AccountCard, AccountEventKind } from "./account-card.js";
import { accountLogName } from "./discord-account-log.js";

const DAY = 86_400_000;
const WEEK = 7 * DAY;
const RETENTION = 30 * DAY;
/** Conta mais velha que isto, vista pela primeira vez, não é anunciada como nova. */
const NEW_ACCOUNT = 2 * DAY;
/** Tempo para a pessoa escolher o @ e publicar o personagem antes do aviso de conta criada. */
const WELCOME_WAIT = 10 * 60_000;
const REFRESH = 30 * 60_000;

type Stats = NonNullable<AccountCard["stats"]>;
/** O que o servidor sabe da pessoa agora. [profile] ausente não apaga o que já estava guardado. */
export type SeenAccount = {
  name?: string;
  createdAt?: number;
  handle?: string;
  /** Só com perfil público; `null` quando a pessoa deixou o perfil fechado. */
  profile?: { avatar?: string; stats: Stats } | null;
};
type Entry = {
  name: string;
  method: string;
  lastSeen: number;
  dueAt: number;
  notified: boolean;
  createdAt?: number;
  /** Conta nova ainda sem aviso. */
  welcome?: boolean;
  handle?: string;
  avatar?: string;
  stats?: Stats;
};
export type AccountEvent = AccountCard & { reference: string; nonce: string; timestamp: string };
type Send = (event: AccountEvent) => Promise<void>;

const format = (at: number, options: Intl.DateTimeFormatOptions) =>
  new Intl.DateTimeFormat("pt-BR", { timeZone: "America/Sao_Paulo", ...options }).format(at);
const day = (at: number) => format(at, { day: "2-digit", month: "2-digit", year: "numeric" });
const hour = (at: number) => format(at, { hour: "2-digit", minute: "2-digit" });

export function createAccountInactivity(
  root: string,
  accessToken: () => Promise<string>,
  fetcher: typeof fetch = fetch,
  clock = Date.now,
) {
  async function request(path: string, init: RequestInit = {}) {
    const response = await fetcher(
      `${root}/privateAccountActivity${path.startsWith(".json") ? "" : "/"}${path}`,
      {
        ...init,
        headers: { Authorization: `Bearer ${await accessToken()}`, ...init.headers },
        signal: AbortSignal.timeout(4000),
      },
    );
    if (!response.ok && response.status !== 412) throw new Error("account-activity-store");
    return response;
  }
  async function read(reference: string) {
    const response = await request(`${reference}.json`, { headers: { "X-Firebase-ETag": "true" } });
    const version = response.headers.get("etag");
    if (!version) throw new Error("account-activity-version");
    return { entry: (await response.json()) as Entry | null, version };
  }
  async function write(reference: string, entry: Entry | null, version: string) {
    return (
      (
        await request(`${reference}.json`, {
          method: "PUT",
          headers: { "Content-Type": "application/json", "if-match": version },
          body: JSON.stringify(entry),
        })
      ).status !== 412
    );
  }
  function event(kind: AccountEventKind, entry: Entry, reference: string): AccountEvent {
    const now = clock();
    const detail =
      kind === "inactive"
        ? `Último acesso em ${day(entry.lastSeen)}`
        : entry.createdAt === undefined
          ? `${kind === "created" ? "Entrou" : "Saiu"} em ${day(now)}`
          : kind === "created"
            ? `Entrou em ${day(entry.createdAt)} às ${hour(entry.createdAt)}`
            : `Estava aqui desde ${day(entry.createdAt)}`;
    const mark = { created: "c", deleted: "d", inactive: "i" }[kind];
    const at = kind === "created" ? (entry.createdAt ?? now) : entry.lastSeen;
    return {
      kind,
      name: entry.name,
      handle: entry.handle ?? "",
      ...(entry.avatar ? { avatar: entry.avatar } : {}),
      // Quem acabou de criar a conta ainda não tem números para mostrar.
      ...(entry.stats && kind !== "created" ? { stats: entry.stats } : {}),
      method: entry.method,
      detail,
      reference,
      nonce: `${reference}${mark}${Math.floor(at / 1000).toString(36)}`.slice(0, 24),
      timestamp: new Date(now).toISOString(),
    };
  }
  return {
    /** Registra que a conta foi vista e avisa, uma vez, quando ela é nova. */
    async observe(account: SeenAccount, reference: string, method: string, send: Send) {
      for (let attempt = 0; attempt < 3; attempt++) {
        const { entry, version } = await read(reference);
        const now = clock();
        const createdAt = account.createdAt ?? entry?.createdAt;
        const pending = entry
          ? entry.welcome === true
          : createdAt !== undefined && now - createdAt < NEW_ACCOUNT;
        const handle = account.handle || entry?.handle;
        const avatar = account.profile === undefined ? entry?.avatar : account.profile?.avatar;
        const stats = account.profile === undefined ? entry?.stats : account.profile?.stats;
        const ready =
          pending && ((!!handle && !!avatar) || now - (createdAt ?? now) >= WELCOME_WAIT);
        const known: Entry = {
          name: account.name?.trim()
            ? accountLogName(account.name)
            : (entry?.name ?? accountLogName()),
          method,
          lastSeen: now,
          dueAt: pending && !ready ? (createdAt ?? now) + WELCOME_WAIT : now + WEEK,
          notified: false,
          ...(createdAt !== undefined ? { createdAt } : {}),
          ...(pending && !ready ? { welcome: true } : {}),
          ...(handle ? { handle } : {}),
          ...(avatar ? { avatar } : {}),
          ...(stats ? { stats } : {}),
        };
        const same =
          entry &&
          !entry.notified &&
          !ready &&
          now - entry.lastSeen < REFRESH &&
          entry.name === known.name &&
          entry.handle === known.handle &&
          entry.avatar === known.avatar;
        if (same) return;
        if (!(await write(reference, known, version))) continue;
        // A gravação condicional acima garante que só um pedido chega aqui com a mesma conta nova.
        if (ready) await send(event("created", known, reference));
        return;
      }
      throw new Error("account-activity-conflict");
    },
    /** Chamado depois de a exclusão ser comprovada. Sem registro guardado não há o que avisar. */
    async farewell(reference: string, send: Send) {
      for (let attempt = 0; attempt < 3; attempt++) {
        const { entry, version } = await read(reference);
        if (!entry) return;
        if (!(await write(reference, null, version))) continue;
        await send(event("deleted", entry, reference));
        return;
      }
      throw new Error("account-activity-conflict");
    },
    async sweep(send: Send) {
      const now = clock();
      const response = await request(
        `.json?orderBy=${encodeURIComponent('"dueAt"')}&startAt=0&endAt=${now}&limitToFirst=50`,
      );
      const candidates = (await response.json()) as Record<string, unknown> | null;
      let sent = 0;
      for (const reference of Object.keys(candidates ?? {}).slice(0, 50)) {
        if (!/^[a-f0-9]{16}$/.test(reference)) continue;
        const { entry, version } = await read(reference);
        if (
          !entry ||
          !Number.isFinite(entry.lastSeen) ||
          !Number.isFinite(entry.dueAt) ||
          entry.dueAt > now
        )
          continue;
        if (now - entry.lastSeen >= RETENTION) {
          await write(reference, null, version);
          continue;
        }
        if (entry.welcome) {
          // Criou a conta e fechou o app antes de escolher o @: o aviso sai com o que existe.
          const welcomed: Entry = { ...entry, dueAt: entry.lastSeen + WEEK };
          delete welcomed.welcome;
          if (!(await write(reference, welcomed, version))) continue;
          await send(event("created", welcomed, reference));
          sent++;
          continue;
        }
        if (now - entry.lastSeen < WEEK || entry.notified) continue;
        // Reserva por CAS. Não repetir entrega incerta automaticamente.
        if (
          !(await write(
            reference,
            { ...entry, notified: true, dueAt: entry.lastSeen + RETENTION },
            version,
          ))
        )
          continue;
        const confirmation = await read(reference);
        if (
          !confirmation.entry ||
          confirmation.entry.lastSeen !== entry.lastSeen ||
          !confirmation.entry.notified
        )
          continue;
        await send(event("inactive", entry, reference));
        sent++;
      }
      return { sent };
    },
  };
}
