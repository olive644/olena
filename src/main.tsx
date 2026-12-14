import { uiText, initializeLanguage } from "./i18n/runtime";
import { StrictMode, lazy, Suspense } from "react";
import { HelenaLoading } from "./components/helena-loading";
import { createRoot } from "react-dom/client";
import "./styles.css";
import "./local-room-flat.css";
import "./paper-buttons.css";
import "./notebook-editor.css";
import "./notebook-workspace.css";
import "./notebook-mobile.css";
import "./navigation-refinements.css";
import "./paper-controls.css";
import "./paper-cursor.css";
import "./accessibility.css";
import "./room-social.css";
import { initializeAccessibility } from "./data/accessibility-preferences";
import { initializeAppHaptics } from "./data/settings-haptics";
import { webPaused } from "./domain/web-access";
import { PaperRecoveryPage } from "./components/paper-recovery-page";

initializeAccessibility();
initializeAppHaptics();

const NotebookReader = lazy(() => import("./views/notebook-reader"));
const NotebookCollaborationInvite = lazy(() => import("./views/notebook-collaboration-invite"));
const params = new URLSearchParams(location.search);
const viewToken = params.get("notebook-view");
const collaborationCode = params.get("notebook-collab");

const root = document.getElementById("root");

if (!root) {
  throw new Error(uiText(1146));
}

const appRoot = createRoot(root);
appRoot.render(<HelenaLoading label="Preparando / Preparing…" />);
async function boot() {
  let languageReady = false;
  try {
    await initializeLanguage();
    languageReady = true;
    const { App } = await import("./app");
    appRoot.render(
      <StrictMode>
        {viewToken || (collaborationCode && !webPaused()) ? (
          <Suspense fallback={<HelenaLoading label={uiText(1147)} />}>
            {viewToken ? (
              <NotebookReader token={viewToken} />
            ) : (
              <NotebookCollaborationInvite code={collaborationCode!} />
            )}
          </Suspense>
        ) : (
          <App />
        )}
      </StrictMode>,
    );
  } catch {
    appRoot.render(
      <PaperRecoveryPage
        title={
          languageReady
            ? uiText("Não foi possível abrir seu espaço.")
            : "Não foi possível carregar o idioma. / Could not load the language."
        }
        description={
          languageReady
            ? uiText("Tente novamente ou volte ao início para continuar.")
            : "Tente novamente. / Please try again."
        }
        homeLabel={languageReady ? uiText("Voltar ao início") : "Voltar ao início / Go home"}
        retryLabel={languageReady ? uiText("Tentar novamente") : "Tentar novamente / Retry"}
        onRetry={() => (languageReady ? location.reload() : void boot())}
      />,
    );
  }
}
void boot();
