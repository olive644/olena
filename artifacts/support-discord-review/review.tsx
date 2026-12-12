import { initializeLanguage } from "../../src/i18n/runtime";
import "../../src/paper-buttons.css";
import "../../src/paper-controls.css";
import "../../src/accessibility.css";
import React from "react";
import { createRoot } from "react-dom/client";
import { SupportChat } from "../../src/components/support-chat";
import type { SupportFeed } from "../../src/domain/support";
import type { requestSupport } from "../../src/data/support";
import "../../src/styles.css";
import "../../src/components/settings-extras.css";

const feed: SupportFeed = {
  staff: false,
  discordAvailable: true,
  deliveryPending: false,
  ticket: {
    id: "a".repeat(64),
    updatedAt: Date.UTC(2026, 11, 11, 15),
    messages: [
      {
        id: crypto.randomUUID(),
        text: "Não estou conseguindo abrir minha prova.",
        at: Date.UTC(2026, 11, 11, 15),
        from: "user",
      },
      {
        id: crypto.randomUUID(),
        text: "Olá! Pode me dizer qual prova você está tentando abrir?",
        at: Date.UTC(2026, 11, 11, 15, 1),
        from: "team",
      },
    ],
  },
};
let opened = !new URLSearchParams(location.search).has("new");
const request: typeof requestSupport = async (options) => {
  if (options?.operation === "open") {
    opened = true;
    feed.ticket!.messages = [];
  }
  if (!opened) return { staff: false, discordAvailable: true };
  if (options?.operation === "close") feed.ticket!.closedAt = Date.now();
  if (options?.operation === "reopen") delete feed.ticket!.closedAt;
  if (options?.text)
    feed.ticket!.messages.push({
      id: options.requestId!,
      text: options.text,
      at: Date.now(),
      from: "user",
    });
  return structuredClone(feed);
};
const dark = new URLSearchParams(location.search).has("dark");
document.documentElement.dataset.theme = dark ? "dark" : "light";
document.body.dataset.theme = dark ? "dark" : "light";
await initializeLanguage();
createRoot(document.getElementById("root")!).render(
  <main style={{ maxWidth: 760, margin: "24px auto", padding: 16 }}>
    <p>Prévia local, mensagens de exemplo. Nenhum envio ao Discord.</p>
    <SupportChat request={request} />
  </main>,
);
