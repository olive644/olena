import { useId } from "react";
import {
  avatarForPerson,
  bustLayers,
  decodeAvatar,
  DEFAULT_AVATAR,
  encodeAvatar,
  headLayers,
  type Avatar,
  type AvatarLayer,
} from "../domain/avatar";
import { skinMatrixValues } from "../domain/avatar-skin";
import { useStoredProfile } from "../hooks/use-stored-profile";
import "./avatar-art.css";

export type AvatarFraming = "head" | "bust";

const FRAMES = {
  whole: { x: 0, y: 0, width: 296, height: 296 },
  "wide-front": { x: -32, y: 0, width: 360, height: 296 },
  "wide-back": { x: -32, y: 0, width: 360, height: 382 },
} as const;

/** Camadas de pele seguidas formam um grupo, que recebe o filtro depois de sobrepostas. */
function grouped(layers: readonly AvatarLayer[]) {
  const groups: { skin: boolean; layers: AvatarLayer[] }[] = [];
  for (const layer of layers) {
    const last = groups.at(-1);
    if (last && last.skin === layer.skin) last.layers.push(layer);
    else groups.push({ skin: layer.skin, layers: [layer] });
  }
  return groups;
}

export function AvatarArt({
  avatar,
  framing = "head",
  label,
  className = "",
}: {
  avatar: Avatar;
  framing?: AvatarFraming;
  label?: string | undefined;
  className?: string;
}) {
  const id = useId().replace(/[^a-zA-Z0-9_-]/g, "");
  const height = framing === "bust" ? 382 : 296;
  const layers = [...(framing === "bust" ? bustLayers(avatar) : []), ...headLayers(avatar)];
  return (
    <svg
      className={`avatar-art ${className}`}
      viewBox={`0 0 296 ${height}`}
      role={label ? "img" : undefined}
      aria-label={label}
      aria-hidden={label ? undefined : true}
      data-avatar={encodeAvatar(avatar)}
      data-framing={framing}
      focusable="false"
    >
      <filter id={`skin-${id}`} colorInterpolationFilters="sRGB">
        <feColorMatrix type="matrix" values={skinMatrixValues(avatar.skin)} />
      </filter>
      <svg width="296" height={height} overflow="hidden">
        {grouped(layers).map((group, index) => (
          <g key={index} filter={group.skin ? `url(#skin-${id})` : undefined}>
            {group.layers.map((layer) => (
              <image
                key={layer.src}
                href={layer.src}
                {...FRAMES[layer.frame]}
                // O pescoço e a roupa ocupam o busto inteiro.
                {...(framing === "bust" && /\/(pescoco|roupa)-/.test(layer.src)
                  ? { height: 382 }
                  : {})}
                preserveAspectRatio="none"
              />
            ))}
          </g>
        ))}
      </svg>
    </svg>
  );
}

/** Personagem montado por quem está usando, guardado no perfil. */
export function useOwnAvatar(): Avatar {
  const [profile] = useStoredProfile();
  return decodeAvatar(profile.avatar) ?? DEFAULT_AVATAR;
}

export function OwnAvatar(props: Omit<Parameters<typeof AvatarArt>[0], "avatar">) {
  return <AvatarArt {...props} avatar={useOwnAvatar()} />;
}

/** Em listas e visitas: o próprio personagem quando o @ é o da conta, senão o sorteado pelo @. */
export function PersonAvatar({
  username,
  ownUsername,
  ...props
}: Omit<Parameters<typeof AvatarArt>[0], "avatar"> & {
  username: string;
  ownUsername?: string | undefined;
}) {
  const own = useOwnAvatar();
  return (
    <AvatarArt
      {...props}
      avatar={ownUsername && username === ownUsername ? own : avatarForPerson(username)}
    />
  );
}
