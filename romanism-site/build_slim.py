#!/usr/bin/env python3
"""Regenerate worker-slim.js: replace NEW_GZ with gzipped index.html (/old URL)."""
import base64, gzip, pathlib, re

here = pathlib.Path(__file__).parent
html = (here / "index.html").read_text()
html = html.replace('var OLD_VERSION_URL = "https://romanism.ir/?v=old";',
                    'var OLD_VERSION_URL = "/old";')
assert 'OLD_VERSION_URL = "/old"' in html
gz = base64.b64encode(gzip.compress(html.encode(), 9)).decode()
worker = (here / "worker-slim.js").read_text()
worker, n = re.subn(r'(const NEW_GZ = ")[^"]+(")', r"\g<1>" + gz + r"\g<2>", worker)
assert n == 1
(here / "worker-slim.js").write_text(worker)
print("worker-slim.js bytes:", len(worker), "NEW_GZ b64:", len(gz))
