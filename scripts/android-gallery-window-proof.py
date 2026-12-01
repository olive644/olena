"""Coleta local autorizada do X, sem modificar favoritas ou limpar dados.

Execute somente na janela de aparelho liberada pelo dono. Capturas da conta
ficam em artifacts e nao devem ser anexadas sem revisar dados pessoais.
"""

import argparse
import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("action", choices=["profile", "open", "inspect", "capture", "close"])
    parser.add_argument("label", help="Arcano, Conquistas ou nome da coleta")
    parser.add_argument("--serial", required=True)
    parser.add_argument("--adb", default="C:/Android/Sdk/platform-tools/adb.exe")
    parser.add_argument("--output", default="artifacts/arcana-window/real")
    args = parser.parse_args()
    package = "olenastudy.app.debug"
    out = Path(args.output)
    out.mkdir(parents=True, exist_ok=True)

    def adb(*command):
        return subprocess.run([args.adb, "-s", args.serial, *command], check=True, capture_output=True).stdout

    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
    policy = adb("shell", "dumpsys", "window", "policy").decode(errors="replace")
    if not re.search(r"^\s+showing=false\s*$", policy, re.M):
        raise RuntimeError("Samsung bloqueado. Nenhum toque executado.")

    def nodes():
        # Verificar pacote antes de ler conteudo ou capturar imagem de outro app.
        focused = adb("shell", "dumpsys", "window").decode(errors="replace")
        focus = re.search(r"mCurrentFocus=.*", focused)
        if not focus or package not in focus.group():
            raise RuntimeError("OlenaStudy nao esta em foco. Nenhum toque/captura executado.")
        adb("shell", "uiautomator", "dump", "/sdcard/olena-gallery-proof.xml")
        try:
            data = adb("exec-out", "cat", "/sdcard/olena-gallery-proof.xml")
        finally:
            adb("shell", "rm", "/sdcard/olena-gallery-proof.xml")
        return list(ET.fromstring(data).iter("node"))

    def point(node):
        values = list(map(int, re.findall(r"\d+", node.attrib["bounds"])))
        x1, y1, x2, y2 = values
        if x2 <= x1 or y2 <= y1:
            raise RuntimeError("Alvo vazio")
        return (x1 + x2) // 2, (y1 + y2) // 2

    def capture(suffix, tree):
        # Nada de XML ou textos privados persistidos. Apenas geometria do X.
        close = [node for node in tree if node.get("content-desc", "").startswith("Fechar")]
        geometry = [{"bounds": node.get("bounds"), "center": point(node)} for node in close]
        (out / f"{args.label}-{suffix}.json").write_text(json.dumps(geometry, indent=2), encoding="utf-8")
        (out / f"{args.label}-{suffix}.png").write_bytes(adb("exec-out", "screencap", "-p"))
        windows = adb("shell", "dumpsys", "window").decode(errors="replace")
        lines = [line for line in windows.splitlines() if re.search(
            r"Window #|mCurrentFocus=|Frames:|mTouchableInsets=|mGivenTouchableRegion|mViewVisibility=|touchableRegion=", line
        )]
        input_state = adb("shell", "dumpsys", "input").decode(errors="replace")
        lines += [line for line in input_state.splitlines() if re.search(
            r"name=|touchableRegion=|frame=|obscur|TouchStates|pointerIds=", line, re.I
        )]
        (out / f"{args.label}-{suffix}-windows.txt").write_text("\n".join(lines), encoding="utf-8")
        return geometry

    if args.action == "profile":
        focused = adb("shell", "dumpsys", "window").decode(errors="replace")
        focus = re.search(r"mCurrentFocus=.*", focused)
        if not focus or not any(name in focus.group() for name in (package, "com.sec.android.app.launcher")):
            raise RuntimeError("Outro app em foco. Nenhuma abertura executada.")
        adb("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d",
            "https://www.olenastudy.com.br/perfil", "-p", package)
        print("Perfil solicitado. Sem acao em favoritas.")
        return
    if args.action == "open":
        if args.label not in ("Arcano", "Conquistas"):
            raise RuntimeError("Somente as secoes Arcano e Conquistas sao permitidas")
        for attempt in range(6):
            tree = nodes()
            if any(node.get("content-desc", "").startswith("Fechar") for node in tree):
                raise RuntimeError("Ja ha modal aberto. Nenhum toque executado.")
            targets = [node for node in tree if node.get("text") == args.label]
            if len(targets) == 1:
                x, y = point(targets[0])
                adb("shell", "input", "tap", str(x), str(y))
                print(f"Secao {args.label}: input tap {x} {y}")
                return
            if len(targets) > 1:
                raise RuntimeError("Titulo ambiguo. Nenhum toque executado.")
            adb("shell", "input", "swipe", "540", "1750", "540", "700", "400")
            time.sleep(0.4)
        raise RuntimeError("Secao nao encontrada apos rolar")
    if args.action == "inspect":
        # Apenas inspecionar arte; nunca selecionar estrela ou remover destaque.
        tree = nodes()
        targets = [node for node in tree if node.get("clickable") == "true" and (
            node.get("content-desc", "").startswith("Inspecionar carta O Sol") or
            node.get("content-desc", "").startswith("Explorador das contas")
        )]
        if len(targets) != 1:
            raise RuntimeError(f"Arte ausente ou ambigua: {len(targets)}. Nenhum toque executado.")
        x, y = point(targets[0])
        adb("shell", "input", "tap", str(x), str(y))
        print(f"Inspecao: input tap {x} {y}")
        return
    tree = nodes()
    geometry = capture("before", tree)
    if args.action == "capture":
        print(json.dumps(geometry))
        return
    if len(geometry) != 1:
        raise RuntimeError("X ausente ou ambiguo. Nenhum toque executado.")
    x, y = geometry[0]["center"]
    adb("shell", "input", "tap", str(x), str(y))
    time.sleep(0.7)
    after = capture("after", nodes())
    result = {"point": [x, y], "closed": not after}
    (out / f"{args.label}-result.json").write_text(json.dumps(result, indent=2), encoding="utf-8")
    print(json.dumps(result))
    if after:
        raise RuntimeError("Reproduzido: X continua presente apos toque central. Estado preservado.")


if __name__ == "__main__":
    main()
