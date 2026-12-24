#!/usr/bin/env python3
"""Regenerate worker-slim.js: replace NEW_GZ with gzipped index.html (/old URL)."""
import base64, gzip, pathlib, re

here = pathlib.Path(__file__).parent
html = (here / "index.html").read_text()
html = html.replace('var OLD_VERSION_URL = "https://romanism.ir/?v=old";',
                    'var OLD_VERSION_URL = "/old";')
assert 'OLD_VERSION_URL = "/old"' in html
def gz_b64(text):
    return base64.b64encode(gzip.compress(text.encode(), 9)).decode()

worker = (here / "worker-slim.js").read_text()
for name, text in [
    ("NEW_GZ", html),
    ("ONLINE_GZ", (here / "online.html").read_text()),
    ("READER_GZ", (here / "reader.html").read_text()),
]:
    gz = gz_b64(text)
    if f"const {name} =" in worker:
        worker, n = re.subn(r'(const ' + name + r' = ")[^"]+(")', r"\g<1>" + gz + r"\g<2>", worker)
        assert n == 1, name
    else:
        worker = worker.replace('const OLD_GZ =', f'const {name} = "{gz}";\nconst OLD_GZ =', 1)
(here / "worker-slim.js").write_text(worker)
print("worker-slim.js bytes:", len(worker))
