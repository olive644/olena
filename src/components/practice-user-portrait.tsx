import { uiText, useLanguage } from "../i18n/runtime";
import type { StoredProfile } from "../hooks/use-stored-profile";
import { decodeAvatar, DEFAULT_AVATAR } from "../domain/avatar";
import { AvatarArt } from "./avatar-art";
export function PracticeUserPortrait({
  profile,
  className = "",
  level,
}: {
  profile: StoredProfile;
  className?: string;
  level?: number;
}) {
  useLanguage();

  return (
    <span className={`practice-user-portrait ${className}`}>
      <AvatarArt
        avatar={decodeAvatar(profile.avatar) ?? DEFAULT_AVATAR}
        label={level ? uiText(1887, [level]) : uiText(818)}
      />
    </span>
  );
}
