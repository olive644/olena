from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import hashlib, json
import xml.etree.ElementTree as ET

root = Path(__file__).parent
font = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 24)
small = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 21)
manifest = []
for folder in ['before', 'after']:
    paths = list((root / folder).glob('*.png'))
    assert len(paths) == 40, (folder, len(paths))
    for path in paths:
        size = Image.open(path).size
        expected = (720, 840) if 'ProfileFixedHeaderParityTest' in path.name else (450, 1000)
        assert size == expected, (path, size)
        manifest.append(dict(file=f'{folder}/{path.name}', size=size, sha256=hashlib.sha256(path.read_bytes()).hexdigest()))

def read(folder, state, dark, scale):
    paths = list((root / folder).glob(f'*_ProfileOriginalReferenceTest_{state}[[]dark={dark}_font={scale}[]].png'))
    assert len(paths) == 1, paths
    return Image.open(paths[0]).convert('RGB').resize((720, 1600), Image.Resampling.NEAREST)

for dark in ['false', 'true']:
    for scale in ['1', '2']:
        for state, reference in [('expanded_originals', 'web-expanded.png'), ('compact_originals', 'web-compact.png')]:
            web = Image.open(root / reference).convert('RGB')
            assert web.size == (720, 1600)
            board = Image.new('RGB', (2160, 1740), '#fff9ef')
            draw = ImageDraw.Draw(board)
            for x, title in [(10, 'Web enviada: dados da conta'), (730, 'Antes: base717e97ee'), (1450, 'Depois: proposta local')]:
                draw.text((x, 8), title, fill='#19171e', font=font)
            draw.text((730, 43), f'360dp; escuro={dark}; fonte={scale}00%; dados sinteticos', fill='#19171e', font=small)
            # Original reference has system status/navigation areas. Only status is removed here.
            board.paste(web.crop((0, 58, 720, 1600)), (0, 100))
            board.paste(read('before', state, dark, scale), (720, 100))
            board.paste(read('after', state, dark, scale), (1440, 100))
            draw.text((10, 1705), 'Sem AppShell/conta real. Web escura/200% e toque Samsung NAO PROVADOS. PNGs originais preservados.', fill='#19171e', font=small)
            board.save(root / f'{state}-dark-{dark}-font-{scale}.png')

results = {}
for phase in ['baseline-results', 'candidate-results', 'verify-results']:
    suites = [ET.parse(p).getroot() for p in (root / phase).glob('*.xml')]
    assert len(suites) == 4, (phase, len(suites))
    report = {key: sum(int(s.attrib[key]) for s in suites) for key in ['tests', 'failures', 'errors']}
    assert report == dict(tests=46, failures=0, errors=0), (phase, report)
    results[phase] = report
(root / 'manifest.json').write_text(json.dumps(manifest, indent=2), encoding='utf-8')
(root / 'results.json').write_text(json.dumps(results, indent=2), encoding='utf-8')
print('80 PNGs, 8 boards, and 46/46 per phase checked')
