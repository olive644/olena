import { useEffect, useRef, useState } from "react";
import { cosmeticAchievements } from "../domain/cosmetic-achievements";
import { uiText, useLanguage } from "../i18n/runtime";
import { readStoredProfile, useStoredProfile } from "../hooks/use-stored-profile";
import { useEnglishProgress } from "../hooks/use-english-progress";
import { englishProgress } from "../domain/language-progress";
import { ENGLISH_PROGRESS_KEY, parseEnglishLedger } from "../domain/english-progress-ledger";
import type { WorkspaceState } from "../domain/workspace";
import { PROFILE_COVERS, profileCover, type ProfileCover } from "../domain/profile-covers";
import { PRIDE_THEMES, cosmeticUnlocked } from "../domain/profile-cosmetics";
import { decodeAvatar, DEFAULT_AVATAR, encodeAvatar, type Avatar } from "../domain/avatar";
import { writeSyncedStorage } from "../data/synced-storage";
import { createMathSound } from "../data/math-sound";
import { AvatarArt } from "./avatar-art";
import {
  AVATAR_CATEGORIES,
  AvatarOptions,
  CategoryTabs,
  type CustomizerCategory,
} from "./avatar-editor";
import { PaperCloseIcon } from "./paper-close-icon";
import { ProfileCoverArt } from "./profile-cover-art";
import { PaperCheckIcon } from "./paper-check-icon";
import "./profile-avatar-dialog.css";

const CATEGORIES = [...AVATAR_CATEGORIES, ["cover", "Headers"] as const];
const TOPICS = ["Padrões", "Orgulho gay", "Matérias", "Natal 2026"] as const;

function coverTopic(id: ProfileCover) {
  if (PRIDE_THEMES.some((theme) => theme.id === id)) return "Orgulho gay";
  if (id === "mathematics" || id === "english" || id === "chess") return "Matérias";
  return id.startsWith("natal_") ? "Natal 2026" : "Padrões";
}

export function ProfileAvatarDialog({
  onClose,
  initialCategory = "skin",
  workspace,
}: {
  onClose(): void;
  initialCategory?: CustomizerCategory;
  workspace?: WorkspaceState | undefined;
}) {
  useLanguage();
  const dialog = useRef<HTMLDialogElement>(null);
  const dirty = useRef(new Set<"avatar" | "cover">());
  const [category, setCategory] = useState<CustomizerCategory>(initialCategory);
  const [avatar, setAvatar] = useState(
    () => decodeAvatar(readStoredProfile().avatar) ?? DEFAULT_AVATAR,
  );
  const [cover, setCover] = useState(() => profileCover(readStoredProfile().cover));
  const [changes, setChanges] = useState(0);
  const [error, setError] = useState("");
  const [sound] = useState(createMathSound);
  const english = useEnglishProgress(workspace?.practiceActivities);
  const [profile] = useStoredProfile();
  const earned = cosmeticAchievements(english, profile.achievementHistory);
  useEffect(() => {
    dialog.current?.showModal();
  }, []);
  useEffect(() => () => sound.dispose(), [sound]);
  function close() {
    dialog.current?.close();
    onClose();
  }
  function changeAvatar(next: Avatar) {
    if (encodeAvatar(next) === encodeAvatar(avatar)) return;
    sound.unlock();
    sound.play(
      next.accessory !== avatar.accessory
        ? "avatarSparkle"
        : next.mouth !== avatar.mouth || next.brows !== avatar.brows || next.nose !== avatar.nose
          ? "avatarExpression"
          : "avatarPick",
    );
    dirty.current.add("avatar");
    setAvatar(next);
    setChanges((count) => count + 1);
  }
  function changeCover(next: ProfileCover) {
    if (next === cover) return;
    sound.unlock();
    sound.play("avatarSparkle");
    dirty.current.add("cover");
    setCover(next);
    setChanges((count) => count + 1);
  }
  function save() {
    try {
      const current = readStoredProfile();
      const latestEarned = cosmeticAchievements(
        englishProgress(
          workspace?.practiceActivities,
          "english",
          parseEnglishLedger(localStorage.getItem(ENGLISH_PROGRESS_KEY)),
        ),
        current.achievementHistory,
      );
      const values = {
        avatar: encodeAvatar(avatar),
        cover: cosmeticUnlocked("cover", cover, latestEarned) ? cover : profileCover(current.cover),
      };
      writeSyncedStorage(
        "helena.profile.v1",
        JSON.stringify({
          ...current,
          ...Object.fromEntries([...dirty.current].map((key) => [key, values[key]])),
        }),
      );
      close();
    } catch {
      setError(uiText(830));
    }
  }
  return (
    <dialog
      ref={dialog}
      className="avatar-customizer"
      aria-labelledby="profile-avatar-title"
      onCancel={(event) => {
        event.preventDefault();
        close();
      }}
    >
      <header>
        <button className="icon-button" type="button" aria-label={uiText(828)} onClick={close}>
          <PaperCloseIcon />
        </button>
        <h2 id="profile-avatar-title">{uiText("Personalize seu perfil")}</h2>
      </header>
      <div className="avatar-stage">
        <ProfileCoverArt theme={cover} />
        <span className="avatar-stage__person" key={changes} data-bounce={changes > 0}>
          <AvatarArt avatar={avatar} framing="bust" label={uiText("Seu avatar")} />
        </span>
        {changes > 0 && (
          <span className="avatar-stage__sparks" key={`sparks-${changes}`} aria-hidden="true">
            {Array.from({ length: 10 }, (_, index) => (
              <i key={index} style={{ "--spark": index } as React.CSSProperties} />
            ))}
          </span>
        )}
      </div>
      <CategoryTabs categories={CATEGORIES} selected={category} onSelect={setCategory} />
      <div className="avatar-customizer__options">
        {category === "cover" ? (
          TOPICS.map((topic) => (
            <section key={topic} className="avatar-headers" aria-label={uiText(topic)}>
              <h3>{uiText(topic)}</h3>
              {PROFILE_COVERS.filter((item) => coverTopic(item.id) === topic).map((item) => {
                const unlocked = cosmeticUnlocked("cover", item.id, earned);
                return (
                  <button
                    key={item.id}
                    type="button"
                    aria-pressed={cover === item.id}
                    aria-disabled={!unlocked}
                    onClick={() => {
                      if (unlocked) changeCover(item.id);
                    }}
                  >
                    <ProfileCoverArt theme={item.id} />
                    <span>
                      {uiText(item.name)} {cover === item.id && <PaperCheckIcon size={16} />}
                    </span>
                    {!unlocked && (
                      <small>
                        {uiText(
                          item.id === "english"
                            ? "Acerte 100 atividades de Inglês."
                            : item.id === "chess"
                              ? "Vença 10 partidas de xadrez contra a Olena."
                              : "Acerte 100 contas em Matemática.",
                        )}
                      </small>
                    )}
                  </button>
                );
              })}
            </section>
          ))
        ) : (
          <AvatarOptions avatar={avatar} category={category} onChange={changeAvatar} />
        )}
      </div>
      {error && <p role="alert">{uiText(error)}</p>}
      <footer>
        <button className="secondary-button" type="button" onClick={close}>
          {uiText(155)}
        </button>
        <button className="primary-button" type="button" onClick={save}>
          {uiText(831)}
        </button>
      </footer>
    </dialog>
  );
}
