from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import hashlib, json

root = Path(__file__).parent
font = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 24)
small = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 21)
manifest, metrics = [], []
for folder in ['before', 'after']:
    files = sorted((root / folder).glob('*.png'))
    assert len(files) == 28, (folder, len(files))
    for path in files:
        size = Image.open(path).size
        # Paparazzi output caps the long edge at 1000px. The viewport assertion
        # inside the test still checks the 720px / density2 = 360dp layout.
        expected = (450, 1000) if 'ProfileHeaderCompositionTest' in path.name else (720, 840)
        assert size == expected, (path, size)
        manifest.append(dict(file=f'{folder}/{path.name}', size=size, sha256=hashlib.sha256(path.read_bytes()).hexdigest()))

def read(folder, cls, state, dark, scale):
    pattern = f'*_{cls}_{state}[[]dark={dark}_font={scale}[]].png'
    paths = list((root / folder).glob(pattern))
    assert len(paths) == 1, (folder, pattern, paths)
    result = Image.open(paths[0]).convert('RGB')
    if cls == 'ProfileHeaderCompositionTest':
        result = result.resize((720, 1600), Image.Resampling.NEAREST)
    return result

web = Image.open(root / 'web-owner.png').convert('RGB')
installed = Image.open(root / 'installed-owner.png').convert('RGB')
assert web.size == (374, 197) and installed.size == (720, 1600)
for dark in ['false', 'true']:
    for scale in ['1', '2']:
        before = read('before', 'ProfileHeaderCompositionTest', 'expanded', dark, scale)
        after = read('after', 'ProfileHeaderCompositionTest', 'expanded', dark, scale)
        board = Image.new('RGB', (2160, 1690), '#fff9ef')
        draw = ImageDraw.Draw(board)
        for x, title in [(10, 'Samsung enviado: expandido/parcial'), (730, 'Base b09e4540: ProfileScreen'), (1450, 'Candidato: ProfileScreen')]:
            draw.text((x, 8), title, font=font, fill='#19171e')
        draw.text((730, 40), f'360dp; escuro={dark}; fonte={scale}00%', font=small, fill='#19171e')
        draw.text((1450, 40), 'Sem AccountRuntime: dados reais NAO PROVADOS', font=small, fill='#19171e')
        board.paste(installed.crop((0, 58, 720, 1600)), (0, 80))
        board.paste(before, (720, 80))
        board.paste(after, (1440, 80))
        board.save(root / f'expanded-dark-{dark}-font-{scale}.png')

        board = Image.new('RGB', (2160, 960), '#fff9ef')
        draw = ImageDraw.Draw(board)
        for x, title in [(10, 'Web enviada: recolhido, escala nao informada'), (730, 'P2: ProfileScreen sem conta'), (1450, 'P1: compacto com etiquetas sinteticas')]:
            draw.text((x, 8), title, font=small, fill='#19171e')
        draw.text((730, 40), f'360dp; escuro={dark}; fonte={scale}00%', font=small, fill='#19171e')
        board.paste(web.resize((720, 379), Image.Resampling.NEAREST), (0, 80))
        board.paste(read('after', 'ProfileHeaderCompositionTest', 'collapsed', dark, scale).crop((0, 0, 720, 300)), (720, 80))
        compact = read('after', 'ProfileFixedHeaderParityTest', 'collapsed', dark, scale)
        board.paste(compact.crop((0, 0, 720, 300)), (1440, 80))
        for x, title in [(10, 'Samsung enviado: parcial; estado difere da web'), (730, 'ProfileScreen: rolagem parcial'), (1450, 'Componente compacto: progress0,12')]:
            draw.text((x, 494), title, font=small, fill='#19171e')
        board.paste(installed.crop((0, 58, 720, 358)), (0, 540))
        board.paste(read('after', 'ProfileHeaderCompositionTest', 'partial_scroll', dark, scale).crop((0, 0, 720, 300)), (720, 540))
        board.paste(read('after', 'ProfileFixedHeaderParityTest', 'partial_twelve_percent', dark, scale).crop((0, 0, 720, 300)), (1440, 540))
        draw.text((10, 880), 'Referencias fornecidas nao incluem web expandida/escura/200% nem Samsung candidato. Paridade fisica NAO PROVADA.', font=small, fill='#19171e')
        board.save(root / f'sticky-dark-{dark}-font-{scale}.png')
        board = Image.new('RGB', (2160, 540), '#fff9ef')
        draw = ImageDraw.Draw(board)
        for x, title in [(10, 'Web enviada: referencia'), (730, 'Base b09: compacto com etiquetas'), (1450, 'Candidato: compacto com etiquetas')]:
            draw.text((x, 8), title, font=small, fill='#19171e')
        draw.text((730, 40), f'360dp; escuro={dark}; fonte={scale}00%', font=small, fill='#19171e')
        board.paste(web.resize((720, 379), Image.Resampling.NEAREST), (0, 80))
        board.paste(read('before', 'ProfileFixedHeaderParityTest', 'collapsed', dark, scale).crop((0, 0, 720, 300)), (720, 80))
        board.paste(compact.crop((0, 0, 720, 300)), (1440, 80))
        draw.text((10, 480), 'Dados sinteticos. Web escura/200% e Samsung candidato NAO PROVADOS.', font=small, fill='#19171e')
        board.save(root / f'compact-before-after-dark-{dark}-font-{scale}.png')
        ys = [y for y in range(260) for x in range(200, 584)
              if compact.getpixel((x, y)) in [(250, 204, 21), (184, 140, 19)]]
        height = max(ys) - min(ys) + 1
        assert height == (24 if scale == '1' else 38)
        if scale == '1': assert min(ys) == 94
        metrics.append(dict(dark=dark, font=scale, label_height_px=height, label_top_px=min(ys)))
(root / 'manifest.json').write_text(json.dumps(manifest, indent=2), encoding='utf-8')
(root / 'label-metrics.json').write_text(json.dumps(metrics, indent=2), encoding='utf-8')
print('56 PNGs checked; 12 comparison boards; label geometry checked')
