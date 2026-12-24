#!/usr/bin/env python3
"""Deploy worker-slim.js to Cloudflare Worker 'romansite' via connector CLI."""
import json, pathlib, subprocess, sys

here = pathlib.Path(__file__).parent
code_src = (here / "worker-slim.js").read_text()
js = """async () => {
  const code = %s;
  const metadata = { main_module: "worker.js", compatibility_date: "2026-11-02", bindings: [] };
  const form = new FormData();
  form.append("metadata", new Blob([JSON.stringify(metadata)], { type: "application/json" }));
  form.append("worker.js", new Blob([code], { type: "application/javascript+module" }), "worker.js");
  const r = await cloudflare.request({ method: "PUT", path: `/accounts/${accountId}/workers/scripts/romansite`, body: form });
  return { success: r.success, errors: r.errors, id: r.result && r.result.id, etag: r.result && r.result.etag, modified_on: r.result && r.result.modified_on };
}""" % json.dumps(code_src)
args = json.dumps({"code": js}, ensure_ascii=False)
res = subprocess.run(["/opt/hatch/bin/cloudflare", "execute", "--arguments-json", args],
                     capture_output=True, text=True, timeout=300)
print(res.stdout[-3000:])
print(res.stderr[-2000:], file=sys.stderr)
sys.exit(res.returncode)
