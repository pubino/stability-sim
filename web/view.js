/**
 * @template {Element} T
 * @param {string} id
 * @param {{new(): T}} constructor
 */
export function find(id, constructor) {
  const node = document.getElementById(id);
  if (!(node instanceof constructor)) throw new Error(`Missing element ${id}`);
  return node;
}

const canvas = find("plot", HTMLCanvasElement);
const phaseValue = find("phase-value", HTMLOutputElement);
const matrix = find("matrix", HTMLTableElement);
const multipliers = find("multipliers", HTMLTableElement);

/** @param {import("./protocol").Result} result @param {number} index */
export function plot(result, index) {
  const pen = canvas.getContext("2d");
  if (!pen) throw new Error("Canvas rendering is unavailable.");
  const { width, height } = canvas;
  let extent = 0;
  for (const path of result.paths) {
    for (const [x, y] of path) extent = Math.max(extent, Math.abs(x), Math.abs(y));
  }
  const scale = width / (2.25 * (extent || 1));
  pen.fillStyle = "#f5f8fb";
  pen.fillRect(0, 0, width, height);
  pen.strokeStyle = "#e0e8ef";
  pen.beginPath();
  pen.moveTo(width / 2, 0);
  pen.lineTo(width / 2, height);
  pen.moveTo(0, height / 2);
  pen.lineTo(width, height / 2);
  pen.stroke();
  result.paths.forEach((path, body) => {
    const color = `#${result.colors[body].toString(16).padStart(6, "0")}`;
    pen.beginPath();
    path.forEach(([x, y], sample) => {
      const px = width / 2 + x * scale, py = height / 2 - y * scale;
      if (sample === 0) pen.moveTo(px, py);
      else pen.lineTo(px, py);
    });
    pen.strokeStyle = "#8094aa";
    pen.lineWidth = 1.7;
    pen.stroke();
    const [x, y] = path[index];
    pen.beginPath();
    pen.arc(width / 2 + x * scale, height / 2 - y * scale, 6, 0, Math.PI * 2);
    pen.fillStyle = color;
    pen.fill();
    pen.strokeStyle = "#334f68";
    pen.stroke();
  });
  phaseValue.textContent = `${(100 * result.indices[index] / result.samples).toFixed(0)}%`;
}

/** @param {number} value */
export function format(value) {
  return value === 0 ? "0" : value.toPrecision(7);
}

/** @param {import("./protocol").Result} result */
export function showMatrix(result) {
  /** @type {string[]} */
  const labels = [];
  for (const prefix of ["", "v"]) {
    for (let body = 1; body <= result.colors.length; body++) {
      labels.push(`${prefix}x${body}`, `${prefix}y${body}`);
    }
  }
  matrix.replaceChildren();
  const heading = matrix.createTHead().insertRow();
  heading.insertCell();
  for (const label of labels) heading.append(header(label, "col"));
  const contents = matrix.createTBody();
  result.matrix.forEach((values, index) => {
    const row = contents.insertRow();
    row.append(header(labels[index], "row"));
    for (const value of values) row.insertCell().textContent = format(value);
  });
  const eigenvalues = multipliers.tBodies[0];
  eigenvalues.replaceChildren();
  for (const triple of result.multipliers) {
    const row = eigenvalues.insertRow();
    for (const value of triple) row.insertCell().textContent = format(value);
  }
}

/** @param {string} label @param {"row" | "col"} scope */
function header(label, scope) {
  const element = document.createElement("th");
  element.scope = scope;
  element.textContent = label;
  return element;
}
