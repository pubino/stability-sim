const scope = /** @type {import("./protocol").WorkerScope} */ (/** @type {unknown} */ (self));

/** @param {string} file */
async function read(file) {
  const response = await fetch(new URL(file, scope.location.href));
  if (!response.ok) throw new Error(`Could not load ${file}.`);
  return response.text();
}

async function initialize() {
  const vendor = new URL("./vendor/", scope.location.href).href;
  scope.importScripts(new URL("pyodide.js", vendor).href);
  const [python, source, catalog] = await Promise.all([
    scope.loadPyodide({ indexURL: vendor }), read("simulation.py"), read("presets.json"),
  ]);
  await python.loadPackage("numpy");
  python.FS.writeFile("/home/pyodide/simulation.py", source);
  const analyze = /** @type {(preset: string, samples: number) => string} */ (
    python.runPython("from simulation import analyze\nanalyze")
  );
  const presets = /** @type {import("./protocol").Preset[]} */ (JSON.parse(catalog));
  const lookup = new Map(presets.map((preset) => [preset.name, preset]));
  scope.onmessage = ({ data }) => {
    try {
      const preset = lookup.get(data.preset);
      if (!preset || preset.reason) throw new Error("Choose a preset with Fourier paths.");
      const result = JSON.parse(analyze(JSON.stringify(preset), data.samples));
      scope.postMessage({ type: "result", result });
    } catch (error) {
      const message = String(error).match(/ValueError: ([^\r\n]+)/)?.[1];
      scope.postMessage({ type: "failed", message: message ?? "The calculation could not finish." });
    }
  };
  scope.postMessage({ type: "ready", presets: presets.map(({ name, reason }) => ({ name, reason })) });
}

initialize().catch(() => scope.postMessage({ type: "fatal" }));
