import { uiText, useLanguage, uiLocale } from "../i18n/runtime";
import { useEffect, useRef, useState } from "react";
import { requestSupport } from "../data/support";
import { getFirebaseAccountServices } from "../data/firebase-account";
import type { SupportFeed } from "../domain/support";
import { HelenaLoading } from "./helena-loading";

export function SupportChat({
  request = requestSupport,
}: { request?: typeof requestSupport } = {}) {
  useLanguage();

  const [feed, setFeed] = useState<SupportFeed>();
  const [ticket, setTicket] = useState<string>();
  const [inbox, setInbox] = useState(false);
  const [text, setText] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [accountRevision, setAccountRevision] = useState(0);
  const requestId = useRef("");
  const generation = useRef(0);
  const sending = useRef(false);
  const responseRevision = useRef(0);
  const log = useRef<HTMLDivElement>(null);
  const messageCount = feed?.ticket?.messages.length ?? 0;
  useEffect(() => {
    if (log.current) log.current.scrollTop = log.current.scrollHeight;
  }, [messageCount]);
  const openConversation = (nextTicket?: string, nextInbox = false) => {
    generation.current++;
    setFeed(undefined);
    setError("");
    setLoading(true);
    setText("");
    setTicket(nextTicket);
    setInbox(nextInbox);
    requestId.current = "";
  };
  useEffect(() => {
    let disposed = false;
    let unsubscribe: (() => void) | undefined;
    void getFirebaseAccountServices()
      .then(({ auth, authApi }) => {
        if (disposed) return;
        let previousUid = auth.currentUser?.uid;
        unsubscribe = authApi.onAuthStateChanged(auth, (user) => {
          if (user?.uid === previousUid) return;
          previousUid = user?.uid;
          generation.current++;
          setFeed(undefined);
          setText("");
          setTicket(undefined);
          setInbox(false);
          requestId.current = "";
          setAccountRevision((value) => value + 1);
        });
      })
      .catch(() => {
        /* The request reports setup/authentication errors. */
      });
    return () => {
      disposed = true;
      unsubscribe?.();
    };
  }, []);
  useEffect(() => {
    const current = ++generation.current;
    const abort = new AbortController();
    let pending = false;
    const refresh = async () => {
      if (pending || sending.current || document.visibilityState === "hidden") return;
      pending = true;
      const revision = ++responseRevision.current;
      try {
        const next = await request({ ...(ticket ? { ticket } : {}), inbox }, abort.signal);
        if (
          current === generation.current &&
          revision === responseRevision.current &&
          !abort.signal.aborted
        ) {
          setFeed(next);
          setError("");
        }
      } catch (cause) {
        if (
          current === generation.current &&
          revision === responseRevision.current &&
          !abort.signal.aborted
        ) {
          setFeed(undefined);
          setError(cause instanceof Error ? cause.message : uiText(1009));
        }
      } finally {
        pending = false;
        if (current === generation.current && !abort.signal.aborted) setLoading(false);
      }
    };
    void refresh();
    const timer = window.setInterval(() => void refresh(), 20000);
    const visible = () => void refresh();
    document.addEventListener("visibilitychange", visible);
    return () => {
      abort.abort();
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", visible);
    };
  }, [ticket, inbox, accountRevision, request]);
  return (
    <section className="support-chat" aria-label={uiText(1011)}>
      {feed?.staff && (
        <div className="support-team-tools">
          <button
            className="secondary-button"
            type="button"
            onClick={() => openConversation(undefined, !inbox)}
          >
            {inbox ? uiText(1949) : uiText(1950)}
          </button>
          {ticket && (
            <button
              className="secondary-button"
              type="button"
              onClick={() => openConversation(undefined, true)}
            >
              {uiText(1013)}
            </button>
          )}
        </div>
      )}
      {loading && <HelenaLoading compact label={uiText(1014)} />}
      {error && <p role="alert">{uiText(error)}</p>}
      {inbox && feed?.inbox && (
        <ul className="support-inbox">
          {feed.inbox.map((item) => (
            <li key={item.id}>
              <button
                className="secondary-button"
                type="button"
                onClick={() => openConversation(item.id)}
              >
                {uiText(1015)}
                {item.id.slice(0, 8)} · {new Date(item.updatedAt).toLocaleString(uiLocale())}
              </button>
            </li>
          ))}
          {!feed.inbox.length && <li>{uiText(1016)}</li>}
        </ul>
      )}
      {!inbox && feed && (
        <>
          {!feed.ticket && <p className="support-note">{uiText(1012)}</p>}
          <div
            ref={log}
            className="support-messages"
            role="log"
            aria-label={uiText(1017)}
            aria-relevant="additions"
            aria-live="polite"
          >
            {feed.ticket?.messages.map((message) => (
              <article
                key={message.id}
                className={`support-message support-message--${message.event ? "event" : message.from}`}
              >
                {!message.event && (
                  <strong>
                    {message.from === "team"
                      ? uiText("Time OlenaStudy")
                      : ticket
                        ? uiText(1018)
                        : uiText("Você")}
                  </strong>
                )}
                <p>{message.text}</p>
                <time dateTime={new Date(message.at).toISOString()}>
                  {new Date(message.at).toLocaleString(uiLocale())}
                </time>
              </article>
            ))}
            {feed.ticket && !feed.ticket.messages.length && <p>{uiText(1019)}</p>}
          </div>
          {feed.deliveryPending && <p role="status">{uiText(4099)}</p>}
          {feed.ticket?.closedAt !== undefined && <p role="status">{uiText(4102)}</p>}
          {!feed.ticket && feed.discordAvailable && <p>{uiText(4104)}</p>}
          {feed.ticket && feed.ticket.closedAt === undefined && (
            <form
              onSubmit={async (event) => {
                event.preventDefault();
                if (sending.current || !text.trim() || feed.ticket?.closedAt !== undefined) return;
                const current = generation.current;
                sending.current = true;
                responseRevision.current++;
                if (!requestId.current) requestId.current = crypto.randomUUID();
                setBusy(true);
                setError("");
                try {
                  const next = await request({
                    ...(ticket ? { ticket } : {}),
                    text,
                    requestId: requestId.current,
                    discordConsent: true,
                  });
                  if (current === generation.current) {
                    setFeed(next);
                    setText("");
                    requestId.current = "";
                  }
                } catch (cause) {
                  if (current === generation.current)
                    setError(cause instanceof Error ? cause.message : uiText(1020));
                } finally {
                  sending.current = false;
                  setBusy(false);
                }
              }}
            >
              <label className="visually-hidden" htmlFor="support-message">
                {uiText(1021)}
              </label>
              <textarea
                id="support-message"
                rows={2}
                placeholder={uiText(1021)}
                maxLength={2000}
                value={text}
                disabled={busy}
                onChange={(event) => {
                  setText(event.target.value);
                  requestId.current = "";
                }}
              />
              <button type="submit" disabled={busy || !text.trim()} className="primary-button">
                {busy ? uiText(584) : uiText(393)}
              </button>
            </form>
          )}
          {(ticket ? feed.ticket?.closedAt === undefined && feed.ticket : true) && (
            <div className="support-actions">
              <button
                type="button"
                className={
                  feed.ticket && feed.ticket.closedAt === undefined
                    ? "secondary-button"
                    : "primary-button"
                }
                disabled={busy}
                onClick={async () => {
                  if (sending.current) return;
                  const current = generation.current;
                  sending.current = true;
                  responseRevision.current++;
                  setBusy(true);
                  setError("");
                  try {
                    const next = await request({
                      ...(ticket ? { ticket } : {}),
                      operation:
                        feed.ticket && feed.ticket.closedAt === undefined ? "close" : "open",
                    });
                    if (current === generation.current) setFeed(next);
                  } catch (cause) {
                    if (current === generation.current)
                      setError(cause instanceof Error ? cause.message : uiText(1020));
                  } finally {
                    sending.current = false;
                    setBusy(false);
                  }
                }}
              >
                {!feed.ticket
                  ? uiText(4103)
                  : feed.ticket.closedAt !== undefined
                    ? uiText(4101)
                    : uiText(4100)}
              </button>
            </div>
          )}
        </>
      )}
    </section>
  );
}
