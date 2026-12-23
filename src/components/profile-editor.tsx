import { uiText, useLanguage } from "../i18n/runtime";
import { PROFILE_PRONOUN_PRESETS, profilePronounsLabel } from "../i18n/profile-pronouns";
import { useEffect, useRef, useState } from "react";
import { readStoredProfile, type StoredProfile } from "../hooks/use-stored-profile";
import { writeSyncedStorage } from "../data/synced-storage";
import { validateProfileDraft, type ProfileDraft } from "../domain/profile-identity";
import { PaperChoice } from "./agenda-paper-fields";
import { PaperCloseIcon } from "./paper-close-icon";
import { PROFILE_HANDLE_CHANGED, requestProfileHandle } from "../data/profile-handle";

export function ProfilePaperIcon({ name }: { name: "followers" | "following" }) {
  useLanguage();

  return (
    <img
      className="profile-paper-icon"
      src={`/navigation-icons/paper/profile-${name}.svg`}
      alt=""
      aria-hidden="true"
      width="28"
      height="28"
    />
  );
}

const PRONOUNS: readonly string[] = ["", ...PROFILE_PRONOUN_PRESETS];

export function ProfileEditor({
  profile,
  guest,
  onClose,
}: {
  profile: StoredProfile;
  guest: boolean;
  onClose: () => void;
}) {
  useLanguage();

  const dialog = useRef<HTMLDialogElement>(null);
  const [draft, setDraft] = useState<ProfileDraft>(() => ({
    name: guest ? uiText(1890) : profile.name || "",
    username: guest ? "" : profile.username || "",
    bio: profile.bio || "",
    pronouns: profile.pronouns || "",
  }));
  const [pronounChoice, setPronounChoice] = useState(
    PRONOUNS.includes(draft.pronouns) ? draft.pronouns : "custom",
  );
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  useEffect(() => {
    dialog.current?.showModal();
  }, []);
  function close() {
    if (saving) return;
    dialog.current?.close();
    onClose();
  }
  function change(field: "name" | "username" | "bio" | "pronouns", value: string) {
    if (guest && field === "username") return;
    setDraft((current) => ({ ...current, [field]: value }));
  }
  return (
    <dialog
      ref={dialog}
      className="profile-editor"
      aria-labelledby="profile-editor-title"
      onCancel={(event) => {
        event.preventDefault();
        close();
      }}
    >
      <header>
        <h2 id="profile-editor-title">{uiText(836)}</h2>
        <button type="button" className="icon-button" aria-label={uiText(837)} onClick={close}>
          <PaperCloseIcon />
        </button>
      </header>
      <form
        onSubmit={async (event) => {
          event.preventDefault();
          if (saving) return;
          const invalid = validateProfileDraft(draft);
          if (invalid) {
            setError(invalid);
            return;
          }
          try {
            setSaving(true);
            const handle = guest
              ? { username: "" }
              : await requestProfileHandle("POST", draft.username.trim());
            writeSyncedStorage(
              "helena.profile.v1",
              JSON.stringify({
                ...readStoredProfile(),
                name: draft.name.trim(),
                username: handle.username,
                bio: draft.bio.trim(),
                pronouns: draft.pronouns.trim(),
              }),
            );
            window.dispatchEvent(new Event(PROFILE_HANDLE_CHANGED));
            dialog.current?.close();
            onClose();
          } catch (cause) {
            setError(
              cause instanceof Error && cause.message ? uiText(1891, [cause.message]) : uiText(838),
            );
          } finally {
            setSaving(false);
          }
        }}
      >
        <div className="profile-editor__fields">
          <label className="field">
            <span>{uiText(713)}</span>
            <input
              required
              maxLength={60}
              value={draft.name}
              readOnly={guest}
              onChange={(event) => change("name", event.target.value)}
              autoComplete="name"
            />
          </label>
          <label className="field">
            <span id="profile-username-label">{uiText(839)}</span>
            <input
              maxLength={30}
              disabled={guest}
              value={draft.username}
              onChange={(event) => change("username", event.target.value.toLowerCase())}
              autoCapitalize="none"
              autoCorrect="off"
              spellCheck={false}
              aria-describedby="profile-username-help"
              aria-labelledby="profile-username-label"
            />
            <small id="profile-username-help">{guest ? uiText(840) : uiText(841)}</small>
          </label>
          <div className="profile-editor__wide">
            <PaperChoice
              label={uiText(843)}
              value={pronounChoice}
              options={[
                { value: "", label: uiText(844) },
                ...PRONOUNS.slice(1).map((value) => ({
                  value,
                  label: profilePronounsLabel(value),
                })),
                { value: "custom", label: uiText(2550) },
              ]}
              onChange={(value) => {
                setPronounChoice(value);
                change("pronouns", value === "custom" ? "" : value);
              }}
            />
            {pronounChoice === "custom" && (
              <label className="field">
                <span>{uiText(845)}</span>
                <input
                  maxLength={40}
                  value={draft.pronouns}
                  onChange={(event) => change("pronouns", event.target.value)}
                  placeholder={uiText(846)}
                />
              </label>
            )}
          </div>
        </div>
        {guest && <p className="profile-editor__hint">{uiText(852)}</p>}
        {error && <p role="alert">{uiText(error)}</p>}
        <footer>
          <button type="button" className="secondary-button" onClick={close} disabled={saving}>
            {uiText(155)}
          </button>
          <button className="primary-button" type="submit" disabled={saving}>
            {saving ? uiText(1893) : uiText(853)}
          </button>
        </footer>
      </form>
    </dialog>
  );
}
