import type { ReactNode } from "react";
import { PaperEditorIcon } from "./paper-editor-icon";
import { uiText } from "../i18n/runtime";

export function PomodoroControls({
  label,
  icon,
  finishDisabled,
  onToggle,
  onReset,
  onFinish,
}: {
  label: string;
  icon: ReactNode;
  finishDisabled: boolean;
  onToggle(): void;
  onReset(): void;
  onFinish(): void;
}) {
  return (
    <div className="pomodoro-controls">
      <div className="timer-controls pomodoro-controls__row">
        <button className="primary-button timer-primary" type="button" onClick={onToggle}>
          {icon}
          {label}
        </button>
        <button className="icon-button" type="button" onClick={onReset} aria-label={uiText(1173)}>
          <PaperEditorIcon name="reset" />
        </button>
        <button
          className="secondary-button"
          type="button"
          onClick={onFinish}
          disabled={finishDisabled}
        >
          {uiText(1174)}
        </button>
      </div>
    </div>
  );
}
