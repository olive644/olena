import { useRef } from "react";
import { uiText, useLanguage } from "../i18n/runtime";
import type { SocialProfile } from "../domain/profile-social";
import { profileCover } from "../domain/profile-covers";
import { profileLabelNames } from "../domain/profile-labels";
import { useProfileStudy } from "../hooks/use-profile-study";
import { AchievementArt } from "./math-achievements";
import { ALL_ACHIEVEMENTS } from "../domain/math-achievements";
import { activeArcanaId, useArcanaCatalog } from "../data/arcana-catalog";
import { effectiveCardFavorites } from "../domain/arcana-profile";
import { encodeAvatar } from "../domain/avatar";
import { renderProfileCard } from "../data/profile-card-png";
import { useOwnAvatar } from "./avatar-art";
import { OliverCard } from "./oliver-card";
import { ShareCardScreen } from "./share-card-screen";
import "./profile-cards.css";

export function ProfileShareCard({
  person,
  featured = [],
}: {
  person: SocialProfile;
  featured?: readonly string[];
}) {
  useLanguage();

  const { level } = useProfileStudy();
  const avatar = useOwnAvatar();
  const { cards: catalog, error: catalogError, retry } = useArcanaCatalog();
  const labels = profileLabelNames(person.username, person.username === "oliver644");
  const highlights = featured
    .flatMap((id) => ALL_ACHIEVEMENTS.find((item) => item.id === id) ?? [])
    .slice(0, 3);
  const cards = effectiveCardFavorites(
    person.cardFavorites,
    new Set(person.cards ?? []),
    person.cards ?? [],
  ).flatMap((id) => activeArcanaId(id) ?? []);
  const sources = useRef<HTMLDivElement>(null);
  const link = new URL(
    `/perfil?usuario=${encodeURIComponent(person.username)}`,
    window.location.origin,
  ).href;
  const cover = profileCover(person.cover);
  return (
    <section className="social-share" aria-label={uiText(903)}>
      <ShareCardScreen
        disabled={cards.length > 0 && catalog.length !== 78}
        renderKey={JSON.stringify([
          person.name,
          person.username,
          cover,
          encodeAvatar(avatar),
          level,
          highlights.map((item) => item.id),
          cards,
        ])}
        render={() =>
          renderProfileCard({
            name: person.name,
            username: person.username,
            cover,
            avatar,
            link,
            level,
            levelLabel: uiText(464),
            labels,
            achievements: [
              ...(sources.current?.querySelectorAll<SVGSVGElement>(
                ".social-share-highlights .math-achievement-art > svg",
              ) ?? []),
            ],
            cards: [
              ...(sources.current?.querySelectorAll<HTMLElement>(
                ".social-share-cards .arcana-paper",
              ) ?? []),
            ],
          })
        }
        fileName={uiText(2297, [person.username])}
        previewLabel={uiText("Cartão de {0}", [person.name])}
        shareTitle={uiText(2551, [person.name])}
        shareText={uiText(908)}
        link={link}
      >
        <div ref={sources} className="share-screen__sources" aria-hidden="true" inert>
          {highlights.length > 0 && (
            <div className="social-share-highlights">
              {highlights.map((item) => (
                <AchievementArt key={item.id} item={item} thumb />
              ))}
            </div>
          )}
          {cards.length > 0 && (
            <div className="social-share-cards">
              {cards.map((id) => (
                <span key={id} className="profile-cards__miniature">
                  <OliverCard id={id} thumbnail />
                </span>
              ))}
            </div>
          )}
        </div>
        {cards.length > 0 && catalogError && (
          <p role="alert">
            {uiText("Não foi possível carregar o baralho.")}{" "}
            <button className="secondary-button" type="button" onClick={retry}>
              {uiText("Tentar novamente")}
            </button>
          </p>
        )}
      </ShareCardScreen>
    </section>
  );
}
