#!/usr/bin/env python3
"""Builds web-assets.zip (the offline copy of the app) from the built page and the npm libraries.
   python3 tools/make-web.py <slayt-defteri.html> <node_modules> <BricolageGrotesque-Bold.ttf> <OFL.txt>"""
import sys, zipfile, pathlib
page, modules, font, ofl = map(pathlib.Path, sys.argv[1:5])
root = pathlib.Path(__file__).resolve().parent.parent
src = page.read_text(encoding='utf-8')
app_js = src[src.rindex('<script>') + 8:src.rindex('</script>')]
head = src[:src.index('<script src=')]
# fonts come from the package, not from the network
head = '\n'.join(l for l in head.split('\n') if 'fonts.googleapis.com' not in l)
csp = ("default-src 'self'; script-src 'self' 'wasm-unsafe-eval'; style-src 'self' 'unsafe-inline'; "
       "img-src 'self' data: blob:; font-src 'self' data:; connect-src 'self' data: blob:; worker-src 'self' blob:")
index = ('<!doctype html><html><head><meta charset="utf-8">'
  f'<meta http-equiv="Content-Security-Policy" content="{csp}">'
  '<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">'
  '<style>@font-face{font-family:"Bricolage Grotesque";font-weight:700;src:url(lib/fonts/BricolageGrotesque-Bold.ttf)}'
  'body{margin:0;font:14px system-ui}img{max-width:100%}[hidden]{display:none!important}claude-header{display:flex}</style></head><body>\n'
  + head + '<script type="module" src="boot.js"></script></body></html>\n')
boot = """const pdf = await import('./lib/pdfjs/pdf.min.mjs');
pdf.GlobalWorkerOptions.workerSrc = 'lib/pdfjs/pdf.worker.min.mjs';
window.pdfjsLib = pdf;
window.PDF_EXTRAS = { cMapUrl: 'lib/pdfjs/cmaps/', cMapPacked: true, standardFontDataUrl: 'lib/pdfjs/standard_fonts/', wasmUrl: 'lib/pdfjs/wasm/', iccUrl: 'lib/pdfjs/iccs/' };
for (const url of ['lib/pdf-lib.min.js', 'lib/pptxgen.bundle.js', 'lib/jszip.min.js', 'app.js'])
  await new Promise((done, fail) => { const s = document.createElement('script'); s.src = url; s.onload = done; s.onerror = fail; document.body.append(s); });
"""
out = zipfile.ZipFile(root / 'web-assets.zip', 'w', zipfile.ZIP_DEFLATED, compresslevel=9)
out.writestr('index.html', index); out.writestr('boot.js', boot); out.writestr('app.js', app_js)
pj = modules / 'pdfjs-dist'
def add(path, name): out.write(path, name)
def first(*paths):
    return next(p for p in paths if p.exists())
add(first(pj / 'legacy/build/pdf.min.mjs', pj / 'legacy/build/pdf.mjs'), 'lib/pdfjs/pdf.min.mjs')
add(first(pj / 'legacy/build/pdf.worker.min.mjs', pj / 'legacy/build/pdf.worker.mjs'), 'lib/pdfjs/pdf.worker.min.mjs')
for folder in ['cmaps', 'standard_fonts', 'wasm', 'iccs']:
    for f in sorted((pj / folder).iterdir()):
        if f.is_file(): add(f, f'lib/pdfjs/{folder}/{f.name}')
add(modules / 'pdf-lib/dist/pdf-lib.min.js', 'lib/pdf-lib.min.js')
add(modules / 'pptxgenjs/dist/pptxgen.bundle.js', 'lib/pptxgen.bundle.js')
add(modules / 'jszip/dist/jszip.min.js', 'lib/jszip.min.js')
add(font, 'lib/fonts/BricolageGrotesque-Bold.ttf')
# the fonts converted documents are written with (the page fetches them as fonts/<name>.ttf)
for f in sorted((page.parent / 'fonts').glob('*.ttf')): add(f, f'fonts/{f.name}')
add(page.parent / 'fonts' / 'LICENSE-FONTS.txt', 'licenses/document-fonts-OFL.txt')
# the fonts of the slide studio (the page fetches them as fonts/studio/<name>.woff)
for f in sorted((page.parent / 'fonts' / 'studio').glob('*.woff')): add(f, f'fonts/studio/{f.name}')
add(page.parent / 'fonts' / 'studio' / 'LICENSE.txt', 'licenses/studio-fonts.txt')
for path, name in [(pj / 'LICENSE', 'pdfjs'), (modules / 'pdf-lib/LICENSE.md', 'pdf-lib'), (modules / 'pptxgenjs/LICENSE', 'pptxgenjs'),
                   (modules / 'jszip/LICENSE.markdown', 'jszip'), (ofl, 'BricolageGrotesque-OFL')]:
    add(path, f'licenses/{name}.txt')
out.close()
print('web-assets.zip', (root / 'web-assets.zip').stat().st_size // 1024, 'KB')
