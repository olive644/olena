import { useEffect, useState } from "react";
import { practiceXp } from "../domain/practice-xp";
import { mergeXpLedgers, parseXpLedger } from "../domain/xp-ledger";
import { ACCOUNT_PROFILE_KEY, profileRecord } from "../domain/profile-progress";
import { ROOM_XP_CHANGED, ROOM_XP_KEY } from "../data/room-xp";
import type { WorkspaceState } from "../domain/workspace";

function readRewards() {
  try {
    return (
      parseXpLedger(
        mergeXpLedgers(
          localStorage.getItem(ROOM_XP_KEY),
          JSON.stringify(profileRecord(localStorage.getItem(ACCOUNT_PROFILE_KEY))["xpLedger"]),
        ) ?? localStorage.getItem(ROOM_XP_KEY),
      )?.rewards ?? {}
    );
  } catch {
    /* Cache inválido não concede XP. */
    return {};
  }
}

export function usePracticeXp(workspace: WorkspaceState | undefined) {
  const [rewards, setRewards] = useState(readRewards);
  useEffect(() => {
    const update = () => setRewards(readRewards());
    window.addEventListener(ROOM_XP_CHANGED, update);
    return () => window.removeEventListener(ROOM_XP_CHANGED, update);
  }, []);
  return practiceXp(rewards, workspace?.practiceActivities ?? []);
}
