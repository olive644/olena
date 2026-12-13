import { useEffect, useState, type ReactNode } from "react";
import { uiText, useLanguage } from "../i18n/runtime";
import { HelenaLoading } from "./helena-loading";
import { RoomSocialIcon } from "./room-social-icon";
import { PaperEditorIcon } from "./paper-editor-icon";
import "./share-card-screen.css";

const NETWORKS = [
  ["Instagram", "/navigation-icons/paper/share-instagram.png"],
  ["X", "/navigation-icons/paper/share-x.png"],
  ["WhatsApp", "/navigation-icons/paper/share-whatsapp.svg"],
  ["Facebook", "/navigation-icons/paper/profile-facebook.svg"],
] as const;

function networkUrl(network: string, text: string, link: string) {
  const query = new URLSearchParams(
    network === "X"
      ? { text, url: link }
      : network === "WhatsApp"
        ? { text: `${text} ${link}` }
        : { u: link },
  );
  if (network === "X") return `https://x.com/intent/post?${query}`;
  if (network === "WhatsApp") return `https://wa.me/?${query}`;
  return `https://www.facebook.com/sharer/sharer.php?${query}`;
}

/**
 * Tela de compartilhar do cartão do perfil e das Práticas: a prévia é o próprio PNG, com a folha
 * de redes embaixo.
 */
export function ShareCardScreen({
  render,
  renderKey,
  fileName,
  previewLabel,
  shareTitle,
  shareText,
  link,
  disabled = false,
  children,
}: {
  render(): Promise<Blob>;
  renderKey: string;
  fileName: string;
  previewLabel: string;
  shareTitle: string;
  shareText: string;
  link: string;
  disabled?: boolean;
  /** Fontes escondidas das artes e avisos próprios de quem chama. */
  children?: ReactNode;
}) {
  useLanguage();
  const [card, setCard] = useState<{ key: string; blob?: Blob; url?: string }>({ key: "" });
  const [status, setStatus] = useState("");
  useEffect(() => {
    if (disabled) return;
    let active = true;
    let url: string | undefined;
    render()
      .then((blob) => {
        if (!active) return;
        url = URL.createObjectURL(blob);
        setCard({ key: renderKey, blob, url });
      })
      .catch(() => {
        if (active) setCard({ key: renderKey });
      });
    return () => {
      active = false;
      if (url) URL.revokeObjectURL(url);
    };
    // O desenho é refeito quando a chave muda, não a cada nova função.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [renderKey, disabled]);
  const ready = card.key === renderKey;
  const blob = ready ? card.blob : undefined;

  function save() {
    if (!blob) return false;
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement("a");
    anchor.href = url;
    anchor.download = fileName;
    anchor.click();
    window.setTimeout(() => URL.revokeObjectURL(url), 1000);
    setStatus(uiText(905));
    return true;
  }
  async function copy() {
    try {
      await navigator.clipboard.writeText(link);
      setStatus(uiText(1909));
    } catch {
      setStatus(uiText(901));
    }
  }
  async function more() {
    try {
      const files = blob ? [new File([blob], fileName, { type: "image/png" })] : [];
      await navigator.share(
        files.length && navigator.canShare?.({ files })
          ? { title: shareTitle, text: `${shareText} ${link}`, files }
          : { title: shareTitle, text: shareText, url: link },
      );
    } catch (cause) {
      if (!(cause instanceof DOMException && cause.name === "AbortError")) setStatus(uiText(902));
    }
  }

  return (
    <div className="share-screen">
      <div className="share-screen__preview">
        {blob && card.url ? (
          <img src={card.url} alt={previewLabel} />
        ) : ready ? (
          <p role="alert">{uiText(906)}</p>
        ) : (
          <HelenaLoading label={uiText(1911)} compact />
        )}
      </div>
      <div className="share-screen__sheet social-share-actions">
        {NETWORKS.map(([name, icon]) => (
          <button
            key={name}
            type="button"
            onClick={() => {
              if (name !== "Instagram") {
                window.open(networkUrl(name, shareText, link), "_blank", "noopener,noreferrer");
                return;
              }
              // O site não entrega imagem direto ao Instagram: salva o PNG e avisa o próximo passo.
              if (save()) setStatus("Imagem salva. Publique pelo Instagram.");
            }}
          >
            <span className="share-screen__icon">
              <img src={icon} alt="" width="52" height="52" />
            </span>
            {name}
          </button>
        ))}
        <button type="button" aria-label={uiText(909)} disabled={!blob} onClick={save}>
          <span className="share-screen__icon">
            <img src="/navigation-icons/paper/share-download.png" alt="" width="26" height="26" />
          </span>
          {uiText("Salvar")}
        </button>
        <button type="button" aria-label={uiText(461)} onClick={() => void copy()}>
          <span className="share-screen__icon">
            <RoomSocialIcon kind="copy" />
          </span>
          {uiText("Copiar")}
        </button>
        {typeof navigator.share === "function" && (
          <button type="button" aria-label={uiText(677)} onClick={() => void more()}>
            <span className="share-screen__icon">
              <PaperEditorIcon name="share" />
            </span>
            {uiText("Mais")}
          </button>
        )}
      </div>
      {children}
      {status && <p role="status">{uiText(status)}</p>}
    </div>
  );
}
