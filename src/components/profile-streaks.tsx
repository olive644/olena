import { useEffect, useRef, useState } from "react";
import { uiText, uiWeekdays, useLanguage } from "../i18n/runtime";
import { dailyStreakStatus, dayFormatter, type DailyStreak } from "../domain/daily-streak";
import { shiftDate } from "../domain/agenda";
import { agendaTimeZone } from "../data/agenda-time-zone";
import { currentDailyStreakRecord, saveDailyStreak } from "../data/daily-streak";
import type { WorkspaceState } from "../domain/workspace";
import { useWallClock } from "../hooks/use-wall-clock";
import { PaperCloseIcon } from "./paper-close-icon";
import "./daily-streak.css";

const SEEN_KEY = "helena.daily-streak.seen.v1";

function useDailyStreak(workspace: WorkspaceState) {
  const now = useWallClock();
  const record = currentDailyStreakRecord(workspace, new Date(now));
  const serialized = JSON.stringify(record);
  useEffect(() => {
    saveDailyStreak(JSON.parse(serialized) as DailyStreak);
  }, [serialized]);
  const today = dayFormatter(agendaTimeZone())(now);
  return { record, today, ...dailyStreakStatus(record, today) };
}

function daysLabel(count: number) {
  return `${count} ${count === 1 ? uiText(1922) : uiText(1923)}`;
}

function freezesLabel(freezes: number) {
  return freezes === 1
    ? uiText("1 congelamento guardado")
    : uiText("{0} congelamentos guardados", [freezes]);
}

function StreakWeek({ record, today }: { record: DailyStreak; today: string }) {
  const weekday = (new Date(`${today}T00:00:00Z`).getUTCDay() + 6) % 7;
  const names = uiWeekdays(true);
  return (
    <ol className="daily-streak-week">
      {names.map((name, index) => {
        const day = shiftDate(today, index - weekday);
        const state = record.days.includes(day)
          ? "done"
          : record.frozen.includes(day)
            ? "frozen"
            : day === today
              ? "today"
              : "empty";
        const label = {
          done: uiText("Dia cumprido"),
          frozen: uiText("Dia congelado"),
          today: uiText("Hoje, ainda sem atividade"),
          empty: uiText("Sem atividade"),
        }[state];
        return (
          <li key={day} data-state={state} aria-label={`${day}: ${label}`}>
            <span aria-hidden="true">{name}</span>
            <i aria-hidden="true">{state === "done" || state === "frozen" ? "✓" : ""}</i>
          </li>
        );
      })}
    </ol>
  );
}

function StreakDialog({
  title,
  className,
  onClose,
  children,
}: {
  title: string;
  className?: string;
  onClose(): void;
  children: React.ReactNode;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  useEffect(() => {
    dialog.current?.showModal?.();
  }, []);
  return (
    <dialog
      ref={dialog}
      className={`daily-streak-dialog${className ? ` ${className}` : ""}`}
      aria-label={title}
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
    >
      <button type="button" className="icon-button" aria-label={uiText(930)} onClick={onClose}>
        <PaperCloseIcon />
      </button>
      {children}
    </dialog>
  );
}

function StreakSummary({
  record,
  today,
  count,
  activeToday,
  freezes,
}: ReturnType<typeof useDailyStreak>) {
  return (
    <>
      <img src="/math-islands/flame.svg" alt="" width="72" height="90" />
      <strong className="daily-streak-count">{count}</strong>
      <h2>{uiText("Sequência de dias")}</h2>
      <StreakWeek record={record} today={today} />
      <p>
        {activeToday
          ? uiText("Dia garantido. O próximo conta amanhã.")
          : uiText("Faça uma atividade hoje para aumentar a sua sequência.")}
      </p>
      <p>{freezesLabel(freezes)}</p>
    </>
  );
}

/** Aparece uma vez depois que o gelo salvou a sequência: toca no cubo e vê o resultado. */
export function DailyStreakThaw({ workspace }: { workspace: WorkspaceState }) {
  useLanguage();
  const streak = useDailyStreak(workspace);
  const spent = streak.record.frozen.at(-1) ?? "";
  const [seen, setSeen] = useState(() => localStorage.getItem(SEEN_KEY) ?? "");
  const [thawed, setThawed] = useState(false);
  if (!streak.count || spent <= seen || spent < shiftDate(streak.today, -3)) return null;
  const close = () => {
    try {
      localStorage.setItem(SEEN_KEY, spent);
    } catch {
      /* Sem espaço, o aviso só volta a aparecer. */
    }
    setSeen(spent);
  };
  return (
    <StreakDialog
      title={uiText("Sequência salva pelo gelo")}
      className={thawed ? "" : "is-frozen"}
      onClose={close}
    >
      {thawed ? (
        <>
          <StreakSummary {...streak} />
          <button type="button" className="primary-button" onClick={close}>
            {uiText("Vamos lá")}
          </button>
        </>
      ) : (
        <button type="button" className="daily-streak-ice" onClick={() => setThawed(true)}>
          <img src="/navigation-icons/paper/streak-ice.svg" alt="" width="160" height="160" />
          <span>{uiText("Toque para descongelar")}</span>
        </button>
      )}
    </StreakDialog>
  );
}

function StreakBadge({ count, onClick }: { count: number; onClick?(): void }) {
  return (
    <button
      type="button"
      className="profile-streak"
      onClick={onClick}
      aria-label={`${uiText("Sequência de dias")}: ${daysLabel(count)}`}
    >
      <img src="/math-islands/flame.svg" alt="" width="28" height="28" />
      <strong>{count}</strong>
    </button>
  );
}

export function ProfileStreaks({ workspace }: { workspace: WorkspaceState }) {
  useLanguage();
  const streak = useDailyStreak(workspace);
  const [open, setOpen] = useState(false);
  return (
    <>
      <StreakBadge count={streak.count} onClick={() => setOpen(true)} />
      {open && (
        <StreakDialog title={uiText("Sequência de dias")} onClose={() => setOpen(false)}>
          <StreakSummary {...streak} />
        </StreakDialog>
      )}
    </>
  );
}

/** Sequência publicada de outra pessoa: só o número. */
export function ProfileStreakValues({ streaks }: { streaks: { daily?: number } }) {
  useLanguage();
  return streaks.daily ? <StreakBadge count={streaks.daily} /> : null;
}
