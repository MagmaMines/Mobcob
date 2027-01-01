package com.example.engine

/**
 * Generates the self-contained Pyodide (CPython WebAssembly) execution host HTML.
 * Supports NumPy, Pandas, Polars (via micropip), and full UTF-8 / Polish diacritics output.
 */
object PythonRuntimeHtml {

    fun buildHostHtml(isDark: Boolean): String {
        val bg = if (isDark) "#0B1120" else "#F6F8FC"
        val fg = if (isDark) "#E6ECF5" else "#0F172A"
        val muted = if (isDark) "#94A3B8" else "#475569"
        val card = if (isDark) "#111827" else "#FFFFFF"
        val border = if (isDark) "#1E293B" else "#E2E8F0"
        val accent = if (isDark) "#60A5FA" else "#1D4ED8"

        return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Mobcob Python Runtime</title>
  <style>
    * { box-sizing: border-box; }
    body {
      margin: 0;
      padding: 14px;
      background: $bg;
      color: $fg;
      font-family: ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace;
      font-size: 13px;
      line-height: 1.55;
    }
    .status {
      display: flex;
      align-items: center;
      gap: 8px;
      padding: 8px 12px;
      margin-bottom: 10px;
      border-radius: 10px;
      background: $card;
      border: 1px solid $border;
      color: $muted;
      font-size: 12px;
    }
    .dot {
      width: 8px;
      height: 8px;
      border-radius: 99px;
      background: #F59E0B;
      flex-shrink: 0;
    }
    .dot.ready { background: #10B981; }
    .dot.error { background: #EF4444; }
    pre {
      margin: 0;
      padding: 12px;
      background: $card;
      border: 1px solid $border;
      border-radius: 12px;
      white-space: pre-wrap;
      word-break: break-word;
      overflow-x: auto;
      min-height: 84px;
    }
    .meta {
      margin-top: 8px;
      color: $muted;
      font-size: 11px;
    }
    .err { color: #EF4444; }
    .accent { color: $accent; font-weight: 600; }
  </style>
</head>
<body>
  <div class="status">
    <span id="dot" class="dot"></span>
    <span id="statusText">Initializing Python WebAssembly runtime…</span>
  </div>
  <pre id="output">Mobcob Browser · Native Python Studio (CPython WASM)
Supported libraries: NumPy · Pandas · Polars · SciPy · UTF-8 / Polish (ą ć ę ł ń ó ś ź ż)

Tap Run to execute code. First launch downloads Pyodide packages and caches them locally.</pre>
  <div id="meta" class="meta">Engine: Idle</div>

  <script>
    let pyodideReadyPromise = null;
    let loadedPkgs = new Set();

    function notify(type, payload) {
      const val = String(payload ?? '');
      try {
        window.dispatchEvent(new CustomEvent('mobcob-py-event', { detail: { type: String(type), payload: val } }));
      } catch (_) {}
      if (window.MobcobPyBridge && typeof window.MobcobPyBridge.onEvent === 'function') {
        window.MobcobPyBridge.onEvent(type, val);
      }
    }

    function setStatus(state, text) {
      const dot = document.getElementById('dot');
      const st = document.getElementById('statusText');
      dot.className = 'dot ' + (state === 'ready' ? 'ready' : state === 'error' ? 'error' : '');
      st.textContent = text;
      notify('status', text);
    }

    function appendScript(src) {
      return new Promise((resolve, reject) => {
        const s = document.createElement('script');
        s.src = src;
        s.async = true;
        s.onload = resolve;
        s.onerror = () => reject(new Error('Could not reach Pyodide CDN. Check internet connection for initial download.'));
        document.head.appendChild(s);
      });
    }

    async function ensurePyodide() {
      if (pyodideReadyPromise) return pyodideReadyPromise;
      pyodideReadyPromise = (async () => {
        try {
          setStatus('loading', 'Downloading CPython WebAssembly core…');
          if (typeof loadPyodide !== 'function') {
            await appendScript('https://cdn.jsdelivr.net/pyodide/v0.27.2/full/pyodide.js');
          }
          const py = await loadPyodide({
            indexURL: 'https://cdn.jsdelivr.net/pyodide/v0.27.2/full/'
          });
          setStatus('ready', 'Python ' + py.version + ' WASM ready (cached)');
          return py;
        } catch (err) {
          pyodideReadyPromise = null;
          setStatus('error', err.message || 'Runtime initialization failed');
          throw err;
        }
      })();
      return pyodideReadyPromise;
    }

    window.mobcobInstallPkg = async function(pkgName) {
      const out = document.getElementById('output');
      try {
        const py = await ensurePyodide();
        const pkg = String(pkgName || '').trim().toLowerCase();
        if (!pkg) return;
        setStatus('loading', 'Installing ' + pkg + '…');
        if (pkg === 'polars') {
          await py.loadPackage('micropip');
          const micropip = py.pyimport('micropip');
          try {
            await micropip.install('polars');
          } catch (plErr) {
            out.className = '';
            out.textContent = 'Note: Official Polars wheel requires a compatible WASM build or newer runtime.\nTrying polars-lts-cpu / pure-Python fallback info:\n' + String(plErr);
            setStatus('ready', 'Python ready (see Polars notice)');
            return;
          }
        } else {
          await py.loadPackage(pkg);
        }
        loadedPkgs.add(pkg);
        setStatus('ready', 'Installed ' + pkg + ' · Ready');
        notify('pkg', pkg);
        out.className = '';
        out.textContent = 'Package "' + pkg + '" loaded into WebAssembly runtime and cached.';
      } catch (err) {
        out.className = 'err';
        out.textContent = 'Install error: ' + String(err);
        setStatus('error', 'Failed to install ' + pkgName);
      }
    };

    window.mobcobRunPython = async function(encodedCode) {
      const out = document.getElementById('output');
      const meta = document.getElementById('meta');
      const code = decodeURIComponent(encodedCode);
      const t0 = performance.now();
      try {
        const py = await ensurePyodide();
        // Auto-detect common scientific imports
        const autoPkgs = [];
        if (/\bimport\s+numpy\b|\bfrom\s+numpy\b/.test(code) && !loadedPkgs.has('numpy')) autoPkgs.push('numpy');
        if (/\bimport\s+pandas\b|\bfrom\s+pandas\b/.test(code) && !loadedPkgs.has('pandas')) autoPkgs.push('pandas');
        if (/\bimport\s+micropip\b/.test(code) && !loadedPkgs.has('micropip')) autoPkgs.push('micropip');
        if (autoPkgs.length > 0) {
          setStatus('loading', 'Loading ' + autoPkgs.join(', ') + '…');
          await py.loadPackage(autoPkgs);
          autoPkgs.forEach(p => loadedPkgs.add(p));
        }

        if (/\bimport\s+polars\b|\bfrom\s+polars\b/.test(code) && !loadedPkgs.has('polars')) {
          setStatus('loading', 'Installing polars via micropip…');
          await py.loadPackage('micropip');
          const mp = py.pyimport('micropip');
          await mp.install('polars');
          loadedPkgs.add('polars');
        }

        setStatus('loading', 'Running script…');
        let stdoutBuf = '';
        let stderrBuf = '';
        py.setStdout({ batched: (msg) => { stdoutBuf += msg + '\n'; } });
        py.setStderr({ batched: (msg) => { stderrBuf += msg + '\n'; } });

        const result = await py.runPythonAsync(code);
        const dt = (performance.now() - t0).toFixed(1);

        let text = '';
        if (stdoutBuf.trim().length > 0) text += stdoutBuf;
        if (result !== undefined && result !== null) text += (text ? '\n' : '') + '→ ' + String(result);
        if (stderrBuf.trim().length > 0) text += (text ? '\n' : '') + '[stderr]\n' + stderrBuf;
        if (!text.trim()) text = '(Completed with no output)';

        out.className = '';
        out.textContent = text;
        meta.textContent = 'Executed in ' + dt + ' ms · Active packages: ' + (loadedPkgs.size ? Array.from(loadedPkgs).join(', ') : 'stdlib');
        setStatus('ready', 'Completed in ' + dt + ' ms');
        notify('done', dt);
      } catch (err) {
        const dt = (performance.now() - t0).toFixed(1);
        out.className = 'err';
        out.textContent = String(err);
        meta.textContent = 'Error after ' + dt + ' ms';
        setStatus('error', 'Execution error');
        notify('error', String(err));
      }
    };
  </script>
</body>
</html>
        """.trimIndent()
    }

    data class PythonTemplate(
        val id: String,
        val label: String,
        val code: String
    )

    val templates = listOf(
        PythonTemplate(
            id = "basics",
            label = "UTF-8 & Basics",
            code = """
import sys, math

# Full Unicode & Polish diacritics support
greeting = "Witaj w Mobcob Browser — żółć, gęślą jaźń!"
print(greeting)
print("Python:", sys.version.split()[0])

phi = (1 + math.sqrt(5)) / 2
print(f"Harmonic ratio: {phi:.6f}")

squares = [n * n for n in range(1, 8)]
print("Squares:", squares)
            """.trimIndent()
        ),
        PythonTemplate(
            id = "numpy",
            label = "NumPy Matrix",
            code = """
import numpy as np

a = np.array([[2.0, 1.0, 3.0],
              [1.0, 4.0, 2.0],
              [3.0, 2.0, 5.0]])

det = np.linalg.det(a)
eigvals = np.linalg.eigvals(a)
print("Matrix A:\n", a)
print(f"\nDeterminant: {det:.4f}")
print("Eigenvalues:", np.round(eigvals, 4))
print("Row means:  ", np.round(a.mean(axis=1), 3))
            """.trimIndent()
        ),
        PythonTemplate(
            id = "pandas",
            label = "Pandas Table",
            code = """
import pandas as pd

data = {
    "City": ["Warsaw", "Kraków", "Gdańsk", "Wrocław", "Poznań"],
    "Latency_ms": [12.4, 15.1, 18.7, 14.2, 16.0],
    "Cache_Hit": [0.94, 0.91, 0.89, 0.95, 0.92]
}
df = pd.DataFrame(data)
print(df.to_string(index=False))
print("\nAverage latency:", round(df["Latency_ms"].mean(), 2), "ms")
print("Mean cache hit: ", f"{df['Cache_Hit'].mean() * 100:.1f}%")
            """.trimIndent()
        ),
        PythonTemplate(
            id = "polars",
            label = "Polars DataFrame",
            code = """
import polars as pl

df = pl.DataFrame({
    "module": ["Engine", "WASM", "Cache", "Python"],
    "score": [98, 95, 97, 94],
    "region": ["EU", "EU", "Global", "Global"]
})

summary = (
    df.group_by("region")
      .agg(pl.col("score").mean().alias("avg_score"))
      .sort("avg_score", descending=True)
)
print(df)
print("\nGrouped Summary:")
print(summary)
            """.trimIndent()
        )
    )
}
