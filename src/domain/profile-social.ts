import type { SocialProfileDetails } from "./social-profile-details.js";
import type { AchievementWire } from "./achievement-wire.js";
import type { Showcase } from "./profile-showcase.js";
export type SocialProfile = {
  blocked?: boolean;
  achievements?: string[];
  achievementDates?: Record<string, string>;
  achievementFavorites?: string[];
  cards?: string[];
  cardDates?: Record<string, string>;
  cardFavorites?: string[];
  username: string;
  name: string;
  photoUrl: string;
  followers: number;
  following: number;
  followsYou: boolean;
  followed: boolean;
  shared: boolean;
  cover?: string;
  /** Personagem montado por peças, no texto "av1". */
  avatar?: string;
  showcase?: { streak: number; elo: number; xp: number };
  /** Tags dadas pela equipe. A cor é um nome de TAG_COLORS. */
  tags?: { text: string; color: string }[];
  details?: SocialProfileDetails;
};
export type SocialActivitySummary = {
  id: string;
  kind: "practice" | "focus" | "quiz" | "streak" | "module" | "card" | "achievement";
  // ID de carta ou conquista (kind card/achievement). Raridade e arte vêm do catálogo local.
  ref?: string;
  course?: string;
  level?: number;
  value: number;
  at: number;
};
export type SocialActivity = SocialActivitySummary & {
  person: SocialProfile;
  liked: boolean;
  likes: { username: string; name: string }[];
};
export type SocialNotice = {
  person: SocialProfile;
  at: number;
  read: boolean;
  kind?: "activity" | "like";
  activity?: SocialActivitySummary;
};
export type SocialFeed = {
  friendStreaks?: {
    limit: number;
    pairs: {
      person: SocialProfile;
      status: "sent" | "received" | "active";
      count: number;
      meToday: boolean;
      friendToday: boolean;
      nudgedMe: boolean;
      nudged: boolean;
    }[];
    candidates: SocialProfile[];
  };
  self: SocialProfile;
  notifications: SocialNotice[];
  activities?: SocialActivity[];
  activitySharing?: boolean;
  results?: SocialProfile[];
  profile?: SocialProfile;
  suggestions?: (SocialProfile & { mutualCount: number })[];
  connections?: {
    kind: "followers" | "following";
    owner: string;
    people: SocialProfile[];
    next?: number;
  };
};
export type SocialAction =
  | { action: "block" | "unblock"; username: string }
  | { action: "activity-privacy"; enabled: boolean }
  | { action: "publish-activities" }
  | { action: "like-activity"; username: string; activityId: string; liked: boolean }
  | { action: "follow" | "unfollow" | "remove-follower"; username: string }
  | { action: "read" }
  | {
      action: "share";
      enabled: boolean;
      name?: string;
      photoUrl?: string;
      cover?: string;
      expectedUsername?: string;
      details?: SocialProfileDetails;
      achievements?: string[];
      achievementDates?: Record<string, string>;
      achievementWire?: AchievementWire;
      achievementFavorites?: string[];
      cards?: string[];
      cardDates?: Record<string, string>;
      cardFavorites?: string[];
      avatar?: string;
      showcase?: Showcase;
    };
