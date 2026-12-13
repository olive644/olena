import "./profile-customization.css";
import { uiText, useLanguage } from "../i18n/runtime";
import { profilePronounsLabel } from "../i18n/profile-pronouns";
import { lazy, Suspense, useEffect, useRef, useState, type ReactNode } from "react";
import { useStoredProfile } from "../hooks/use-stored-profile";
import type { WorkspaceAction, WorkspaceState } from "../domain/workspace";
import type { Dispatch } from "react";
import { useAccessibility } from "../data/accessibility-preferences";
import { ProfileEditor, ProfilePaperIcon } from "./profile-editor";
import { ProfileNetworks } from "./profile-networks";
import { PaperEditorIcon } from "./paper-editor-icon";
import { ProfileAvatarDialog } from "./profile-avatar-dialog";
import { OwnAvatar } from "./avatar-art";
import { PaperCardTitle } from "./paper-card-title";
import { PracticeChipContent, ProfilePractices } from "./profile-practices";
import { usePracticeXp } from "../hooks/use-practice-xp";
import { ProfileStreaks } from "./profile-streaks";
import { useProfileHandle } from "../hooks/use-profile-handle";
import { ProfileCoverArt } from "./profile-cover-art";
import { ProfileCoverDialog } from "./profile-cover-dialog";
import { profileCover } from "../domain/profile-covers";
import { FriendIcon } from "./profile-friend-icon";
import { useSocialFeed } from "../hooks/use-social-feed";
import { readProfileSnapshot } from "../data/profile-snapshot";
import { HelenaLoading } from "./helena-loading";
import "./profile-social.css";
import "./profile-header.css";
const SocialDirectory = lazy(() =>
  import("./profile-social").then((module) => ({ default: module.SocialDirectory })),
);
const MathAchievements = lazy(() =>
  import("./math-achievements").then((module) => ({ default: module.MathAchievements })),
);
const ProfileCards = lazy(() =>
  import("./profile-cards").then((module) => ({ default: module.ProfileCards })),
);

import { ProfileLabels } from "./profile-labels";
import { ProfileXpBar, ProfileLevelBadge } from "./profile-study-widgets";
import { ProfileQrIcon } from "./profile-qr-icon";
import { ProfileJourney } from "./profile-journey";
import "./profile-journey.css";
import { useProfileCompletion } from "../hooks/use-profile-completion";

export function ProfileShowcase({
  children,
  settingsOpen,
  nameFallback,
  guest = false,
  workspace,
  presentationReady = true,
  syncStatus,
}: {
  children: ReactNode;
  settingsOpen: boolean;
  nameFallback: string;
  guest?: boolean;
  workspace?: WorkspaceState;
  presentationReady?: boolean;
  syncStatus?: string;
}) {
  useLanguage();

  const [profile] = useStoredProfile();
  const [dismissedRecommendation, setDismissedRecommendation] = useState<string>();
  const { handle } = useProfileHandle(guest);
  const [editing, setEditing] = useState(false);
  const [choosingAvatar, setChoosingAvatar] = useState(false);
  const [choosingCover, setChoosingCover] = useState(false);
  const [connectionList, setConnectionList] = useState<"followers" | "following">();
  const [sharingProfile, setSharingProfile] = useState(false);
  const [friends, setFriends] = useState<string | undefined>(() => {
    const username = new URLSearchParams(window.location.search).get("usuario");
    return username && /^[a-z0-9._]{1,30}$/.test(username) ? username : undefined;
  });
  const social = useSocialFeed(!guest);
  const practices = usePracticeXp(workspace);
  const [practicing, setPracticing] = useState(false);
  // Números da última visita, só até o servidor responder: o Perfil não abre com buracos.
  const [lastCounts] = useState(() => (guest ? undefined : readProfileSnapshot()));
  const friendButton = useRef<HTMLButtonElement>(null);
  const friendActions = useRef<HTMLDivElement>(null);
  const connections = useRef<HTMLDivElement>(null);
  const journey = useRef<HTMLDivElement>(null);
  const { reduceMotion } = useAccessibility();
  const chrome = useRef<HTMLDivElement>(null);
  const anchor = useRef<HTMLDivElement>(null);
  const editButton = useRef<HTMLButtonElement>(null);
  const coverButton = useRef<HTMLButtonElement>(null);
  const toolbar = useRef<HTMLDivElement>(null);
  useEffect(() => {
    const element = chrome.current;
    const origin = anchor.current;
    if (!element || !origin || settingsOpen) return;
    const motion = window.matchMedia?.("(prefers-reduced-motion: reduce)");
    let frame = 0;
    const update = () => {
      frame = 0;
      const distance = -origin.getBoundingClientRect().top;
      const start = window.scrollY - distance;
      const availableScroll = document.documentElement.scrollHeight - window.innerHeight - start;
      const range = Math.max(1, Math.min(168, availableScroll));
      const progress = Math.min(1, Math.max(0, distance / range));
      element.style.setProperty(
        "--profile-collapse",
        String(motion?.matches || reduceMotion ? Number(progress > 0.5) : progress),
      );
      element.dataset["compact"] = String(progress >= 1);
      if (toolbar.current) {
        toolbar.current.dataset["compact"] = String(distance > 32);
        toolbar.current.style.setProperty(
          "--profile-collapse",
          String(motion?.matches || reduceMotion ? Number(progress > 0.5) : progress),
        );
      }
      if (journey.current) journey.current.inert = progress > 0.2;
    };
    const schedule = () => {
      if (!frame) frame = requestAnimationFrame(update);
    };
    update();
    window.addEventListener("scroll", schedule, { passive: true });
    window.addEventListener("resize", schedule);
    motion?.addEventListener?.("change", schedule);
    return () => {
      cancelAnimationFrame(frame);
      window.removeEventListener("scroll", schedule);
      window.removeEventListener("resize", schedule);
      motion?.removeEventListener?.("change", schedule);
    };
  }, [settingsOpen, reduceMotion]);
  const name = guest ? nameFallback : profile.name?.trim() || nameFallback;
  const verification = useProfileCompletion(
    profile,
    handle.username,
    !guest && presentationReady,
    syncStatus,
  );
  const recommendationKey = JSON.stringify([handle.username, verification.completion?.steps]);
  const completion =
    !guest &&
    presentationReady &&
    verification.completion?.next &&
    dismissedRecommendation !== recommendationKey ? (
      <ProfileJourney
        completion={verification.completion}
        onDismiss={() => setDismissedRecommendation(recommendationKey)}
        onChoose={(step) => {
          if (step === "identity") setEditing(true);
          else if (step === "avatar") setChoosingAvatar(true);
          else setChoosingCover(true);
        }}
      />
    ) : null;
  const chooseCover = (
    <button
      ref={coverButton}
      className="secondary-button profile-cover__choose"
      type="button"
      onClick={() => setChoosingCover(true)}
      aria-label={uiText(910)}
      title={uiText(910)}
    >
      <PaperEditorIcon name="pen" />
    </button>
  );
  const editName = (
    <button
      ref={editButton}
      type="button"
      className="secondary-button profile-cover__edit"
      aria-label={uiText(836)}
      title={uiText(836)}
      onClick={() => setEditing(true)}
    >
      <PaperEditorIcon name="pen" />
    </button>
  );
  const openSocial = (sharingCard: boolean, list?: "followers" | "following") => {
    setSharingProfile(sharingCard);
    setConnectionList(list);
    setFriends("");
  };
  const actions = (
    <div ref={friendActions} className="profile-cover__actions">
      <button
        ref={friendButton}
        type="button"
        className="secondary-button profile-cover__friends"
        onClick={() => openSocial(false)}
      >
        <FriendIcon />
        {uiText(911)}
      </button>
      <button
        type="button"
        className="secondary-button profile-cover__qr"
        aria-label={uiText(912)}
        onClick={() => openSocial(true)}
      >
        <ProfileQrIcon />
      </button>
    </div>
  );
  const networks = (
    <nav className="profile-cover__networks" aria-label={uiText(913)}>
      <ProfileNetworks links={profile.socialLinks ?? []} />
    </nav>
  );
  const practiceChip = (
    <button type="button" onClick={() => setPracticing(true)}>
      <PracticeChipContent entries={practices} />
    </button>
  );
  const counts = (
    <>
      <button type="button" onClick={() => openSocial(false, "followers")} title={uiText(915)}>
        <ProfilePaperIcon name="followers" />
        <strong>
          {social?.self.followers ?? lastCounts?.followers ?? (guest ? 0 : null)}
        </strong>{" "}
        {uiText(916)}
      </button>
      <button type="button" onClick={() => openSocial(false, "following")} title={uiText(917)}>
        <ProfilePaperIcon name="following" />
        <strong>
          {social?.self.following ?? lastCounts?.following ?? (guest ? 0 : null)}
        </strong>{" "}
        {uiText(918)}
      </button>
    </>
  );
  return (
    <>
      <div ref={anchor} className="profile-scroll-anchor" aria-hidden="true" />
      <div ref={toolbar} className="profile-toolbar">
        {children}
        {!settingsOpen && (
          <div className="profile-compact-identity" aria-hidden="true">
            <div>
              <strong>{name}</strong>
            </div>
            <div>
              {handle.username && <span>@{handle.username}</span>}
              {profile.pronouns && <span>{profilePronounsLabel(profile.pronouns)}</span>}
            </div>
            <ProfileLabels creks={handle.creks} username={handle.username} />
            <OwnAvatar className="profile-compact-identity__avatar" />
          </div>
        )}
      </div>
      <div ref={chrome} className="profile-chrome" data-settings={settingsOpen}>
        {!settingsOpen && (
          <section className="profile-cover profile-cover--app" aria-label={uiText(863)}>
            <div className="profile-cover__stage">
              <div className="profile-cover__art">
                <ProfileCoverArt theme={profileCover(profile.cover)} />
              </div>
              <h1 className="profile-cover__lettering" title={name}>
                <PaperCardTitle value={name} />
              </h1>
              {chooseCover}
            </div>
            <div className="profile-cover__details">
              <div className="profile-cover__user">
                <span aria-hidden="true" />
                {handle.username && <strong>@{handle.username}</strong>}
                {editName}
              </div>
              <div className="profile-cover__tags">
                <ProfileLabels creks={handle.creks} username={handle.username} />
                {profile.pronouns && <span>{profilePronounsLabel(profile.pronouns)}</span>}
              </div>
              <ProfileXpBar />
              {actions}
              <div
                ref={connections}
                className="profile-cover__connections"
                aria-label={uiText(914)}
              >
                {practiceChip}
                {counts}
              </div>
              <div className="profile-cover__streaks" aria-label={uiText(919)}>
                {workspace && <ProfileStreaks workspace={workspace} />}
              </div>
              {networks}
            </div>
          </section>
        )}
        {!settingsOpen && (
          <button
            type="button"
            className="profile-cover__portrait profile-cover__portrait--app"
            aria-label={uiText(920)}
            title={uiText(921)}
            onClick={() => setChoosingAvatar(true)}
          >
            <OwnAvatar className="profile-cover__avatar" framing="bust" label={uiText(922)} />
            <ProfileLevelBadge />
          </button>
        )}
      </div>
      {!settingsOpen && <div className="profile-cover-spacer" aria-hidden="true" />}
      {!settingsOpen && completion && (
        <div ref={journey} className="profile-journey-slot--below">
          {completion}
        </div>
      )}
      {editing && (
        <ProfileEditor
          profile={{ ...profile, name, username: handle.username || profile.username || "" }}
          guest={guest}
          onClose={() => setEditing(false)}
        />
      )}
      {choosingAvatar && (
        <ProfileAvatarDialog onClose={() => setChoosingAvatar(false)} workspace={workspace} />
      )}
      {choosingCover && (
        <ProfileCoverDialog onClose={() => setChoosingCover(false)} workspace={workspace} />
      )}
      {practicing && (
        <ProfilePractices
          entries={practices}
          name={name}
          username={handle.username}
          signedOut={guest}
          onClose={() => setPracticing(false)}
        />
      )}
      {friends !== undefined && (
        <Suspense fallback={<HelenaLoading label={uiText(923)} compact />}>
          <SocialDirectory
            initialSharing={sharingProfile}
            {...(connectionList ? { initialList: connectionList } : {})}
            initialUsername={friends}
            nameFallback={name}
            onClose={() => {
              setFriends(undefined);
              requestAnimationFrame(() => friendButton.current?.focus());
            }}
          />
        </Suspense>
      )}
    </>
  );
}

export function ProfileOverview({
  workspace,
}: {
  workspace: WorkspaceState;
  dispatch?: Dispatch<WorkspaceAction> | undefined;
}) {
  useLanguage();

  return (
    <div className="profile-overview">
      <div className="profile-settings-grid">
        <Suspense fallback={<HelenaLoading label={uiText(2805)} />}>
          <MathAchievements workspace={workspace} />
        </Suspense>
      </div>
      <div className="profile-study-grid">
        <Suspense fallback={<HelenaLoading label={uiText("Arcano")} />}>
          <ProfileCards />
        </Suspense>
      </div>
    </div>
  );
}
