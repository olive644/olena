import { useEffect, useRef, useState } from "react";
import { uiText, useLanguage } from "../i18n/runtime";
import { PRACTICE_SUBJECT_NAMES, type PracticeXpEntry } from "../domain/practice-xp";
import { profileCover } from "../domain/profile-covers";
import { encodeAvatar } from "../domain/avatar";
import { renderPracticeCard } from "../data/practice-card-png";
import { useStoredProfile } from "../hooks/use-stored-profile";
import { useOwnAvatar } from "./avatar-art";
import { PaperCloseIcon } from "./paper-close-icon";
import { PaperArrow } from "./paper-arrow";
import { ShareCardScreen } from "./share-card-screen";
import "./profile-practices.css";

function roundsLabel(rounds: number) {
  return rounds === 1 ? uiText("1 rodada") : uiText("{0} rodadas", [rounds]);
}

/** Tela "Práticas": as matérias da maior para a menor em XP, com rodadas, e o cartão para compartilhar. */
export function ProfilePractices({
  entries,
  name,
  username,
  signedOut,
  onClose,
}: {
  entries: readonly PracticeXpEntry[];
  name: string;
  username: string;
  signedOut: boolean;
  onClose(): void;
}) {
  useLanguage();
  const dialog = useRef<HTMLDialogElement>(null);
  const [sharing, setSharing] = useState(false);
  const [profile] = useStoredProfile();
  const avatar = useOwnAvatar();
  const cover = profileCover(profile.cover);
  useEffect(() => {
    dialog.current?.showModal();
  }, []);
  const rows = entries.map((entry) => ({
    ...entry,
    label: uiText(PRACTICE_SUBJECT_NAMES[entry.subject]),
    roundsLabel: roundsLabel(entry.rounds),
  }));
  return (
    <dialog
      ref={dialog}
      className="profile-practices"
      aria-labelledby="profile-practices-title"
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
    >
      <header>
        <h2 id="profile-practices-title">
          {sharing ? uiText("Compartilhar Práticas") : uiText("Práticas")}
        </h2>
        <button type="button" className="icon-button" aria-label={uiText(930)} onClick={onClose}>
          <PaperCloseIcon />
        </button>
      </header>
      {sharing ? (
        <>
          <button type="button" className="secondary-button" onClick={() => setSharing(false)}>
            <PaperArrow back />
            {uiText(374)}
          </button>
          <ShareCardScreen
            renderKey={JSON.stringify([name, username, cover, encodeAvatar(avatar), rows])}
            render={() =>
              renderPracticeCard({
                name,
                username,
                cover,
                avatar,
                title: uiText("Práticas"),
                rows,
              })
            }
            fileName="olena-praticas.png"
            previewLabel={uiText("Cartão de Práticas de {0}", [name])}
            shareTitle={uiText("Compartilhar Práticas")}
            shareText={uiText("Minhas Práticas no OlenaStudy")}
            link={
              new URL(
                username ? `/perfil?usuario=${encodeURIComponent(username)}` : "/",
                window.location.origin,
              ).href
            }
          />
        </>
      ) : (
        <>
          {signedOut ? (
            <p>
              {uiText(
                "Entre na sua conta para ver o XP de cada prática. Sem login nada é salvo na nuvem.",
              )}
            </p>
          ) : (
            <>
              <ol className="profile-practices__list">
                {rows.map((row) => (
                  <li key={row.subject}>
                    <img
                      src={`/navigation-icons/paper/achievement-${row.subject}.svg`}
                      alt=""
                      width="52"
                      height="52"
                    />
                    <span>
                      <strong>{row.label}</strong>
                      <small>{row.roundsLabel}</small>
                    </span>
                    <b>{`${row.xp} XP`}</b>
                  </li>
                ))}
              </ol>
              <p className="profile-practices__note">
                {uiText(
                  "O XP antigo, registrado sem a atividade de origem, não é dividido por matéria.",
                )}
              </p>
            </>
          )}
          <button
            type="button"
            className="primary-button"
            disabled={signedOut}
            onClick={() => setSharing(true)}
          >
            {uiText("Compartilhar Práticas")}
          </button>
        </>
      )}
    </dialog>
  );
}

/** Ícone e nome "Praticando", com a matéria mais praticada. */
export function PracticeChipContent({
  entries,
}: {
  entries: readonly { subject: PracticeXpEntry["subject"]; rounds: number; xp?: number }[];
}) {
  // Sem prática ainda, o app mostra o brasão de matemática.
  const top = entries.find((entry) => (entry.xp ?? 0) > 0 || entry.rounds > 0);
  const subject = top?.subject ?? "mathematics";
  return (
    <>
      <img
        className="profile-paper-icon"
        src={`/navigation-icons/paper/achievement-${subject}.svg`}
        alt=""
        width="24"
        height="24"
      />
      {uiText("Praticando")}
    </>
  );
}
