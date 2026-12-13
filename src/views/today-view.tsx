import { uiText, useLanguage } from "../i18n/runtime";
import { minutesFocusedOn, type WorkspaceState } from "../domain/workspace";
import type { AppView } from "../components/app-navigation";
import { PageHeader } from "../components/app-navigation";
import { StudentMetricIcon } from "../components/student-metric-icon";
import { MathPracticeHero } from "../components/math-practice-hero";
import { PaperDigits } from "../components/paper-digits";
import { StudentDestinations } from "../components/student-destinations";
import { agendaTimeZone } from "../data/agenda-time-zone";
import { zonedDateTime } from "../domain/agenda-calendar";
import { useWallClock } from "../hooks/use-wall-clock";
import "./today-view.css";
import "../components/student-space-details.css";

type TodayViewProps = {
  workspace: WorkspaceState;
  onNavigate: (view: AppView) => void;
};

export function TodayView({ workspace, onNavigate }: TodayViewProps) {
  useLanguage();

  const now = useWallClock();
  const timeZone = agendaTimeZone();
  const today = zonedDateTime(now, timeZone).date;
  const focusMinutes = minutesFocusedOn(workspace, today);

  return (
    <main className="main-content student-space" id="main-content">
      <PageHeader showUpdates />
      <h1 className="visually-hidden">{uiText("Espaço do aluno")}</h1>
      <MathPracticeHero
        workspace={workspace}
        onEnglishPractice={() => {
          try {
            sessionStorage.setItem("olena:enter-english", "1");
          } catch {
            /* O hub continua acessível sem armazenamento. */
          }
          onNavigate("learn");
        }}
        onPractice={() => {
          try {
            sessionStorage.setItem("olena:enter-mathematics", "1");
          } catch {
            /* O hub continua acessível sem armazenamento. */
          }
          onNavigate("learn");
        }}
      />

      <StudentDestinations workspace={workspace} onNavigate={onNavigate} />

      <section className="metric-row" aria-label={uiText(1546)}>
        <article>
          <StudentMetricIcon name="focus" />
          <span>{uiText(99)}</span>
          <strong>
            <PaperDigits value={String(focusMinutes)} />
          </strong>
          <small
            className={
              workspace.studyPreferences.dailyGoalMinutes ? "student-daily-goal" : undefined
            }
          >
            {workspace.studyPreferences.dailyGoalMinutes
              ? uiText("{0} de {1} minutos da meta diária", [
                  focusMinutes,
                  workspace.studyPreferences.dailyGoalMinutes,
                ])
              : uiText(1549)}
          </small>
        </article>
      </section>
    </main>
  );
}
