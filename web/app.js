import { find, format, plot, showMatrix } from "./view.js";

const form = find("settings", HTMLFormElement);
const inputs = find("inputs", HTMLFieldSetElement);
const preset = find("preset", HTMLSelectElement);
const samples = find("samples", HTMLInputElement);
const phase = find("phase", HTMLInputElement);
const status = find("status", HTMLElement);
const error = find("error", HTMLElement);
const retry = find("retry", HTMLButtonElement);
const results = find("results", HTMLElement);
const download = find("download", HTMLButtonElement);
const modulus = find("modulus", HTMLElement);
const timeStep = find("time-step", HTMLElement);
const worker = new Worker(new URL("./worker.js", import.meta.url));
/** @type {import("./protocol").Result | null} */
let current = null;

function calculate() {
  if (inputs.disabled || !form.reportValidity()) return;
  inputs.disabled = true;
  phase.disabled = true;
  error.hidden = true;
  results.hidden = true;
  modulus.textContent = timeStep.textContent = "—";
  status.textContent = "Propagating the variation over one orbit…";
  worker.postMessage({ preset: preset.value, samples: samples.valueAsNumber });
}

function fatal() {
  worker.terminate();
  status.textContent = "";
  error.textContent = "Python could not load. Reload to try again.";
  error.hidden = retry.hidden = false;
}

worker.onerror = fatal;
worker.onmessage = (/** @type {MessageEvent<import("./protocol").Reply>} */ { data }) => {
  if (data.type === "ready") {
    const unavailable = document.createElement("optgroup");
    unavailable.label = "Java entries without Fourier paths";
    for (const item of data.presets) {
      const option = new Option(item.name, item.name);
      if (item.reason) {
        option.disabled = true;
        option.title = item.reason;
        unavailable.append(option);
      } else preset.add(option);
    }
    if (unavailable.children.length) preset.append(unavailable);
    preset.value = "FigureEight3";
    inputs.disabled = false;
    calculate();
  } else if (data.type === "result") {
    current = data.result;
    phase.max = String(current.indices.length - 1);
    phase.value = "0";
    plot(current, 0);
    showMatrix(current);
    timeStep.textContent = format(current.dt);
    modulus.textContent = format(current.multipliers[0][2]);
    phase.disabled = inputs.disabled = results.hidden = false;
    status.textContent = `${current.name} · ${current.samples.toLocaleString()} steps over one orbit`;
  } else if (data.type === "failed") {
    inputs.disabled = false;
    error.textContent = data.message;
    error.hidden = false;
    status.textContent = "";
  } else fatal();
};

form.addEventListener("submit", (event) => {
  event.preventDefault();
  calculate();
});
preset.addEventListener("change", calculate);
phase.addEventListener("input", () => { if (current) plot(current, phase.valueAsNumber); });
retry.addEventListener("click", () => window.location.reload());
download.addEventListener("click", () => {
  if (!current) return;
  const csv = current.matrix.map((row) => row.join(",")).join("\n");
  const url = URL.createObjectURL(new Blob([csv], { type: "text/csv" }));
  const link = document.createElement("a");
  link.href = url;
  link.download = `${current.name}-monodromy.csv`;
  link.click();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
});
