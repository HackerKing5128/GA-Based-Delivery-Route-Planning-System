"use strict";

const el = (id) => document.getElementById(id);
let result;
const units = (value) => value.toFixed(6) + " units";

async function request(path) {
  const response = await fetch(path);
  if (!response.ok) throw new Error(await response.text());
  return response.json();
}

function surface(id) {
  const canvas = el(id);
  const width = canvas.clientWidth;
  const height = canvas.clientHeight;
  const ratio = window.devicePixelRatio || 1;
  canvas.width = Math.round(width * ratio);
  canvas.height = Math.round(height * ratio);
  const ctx = canvas.getContext("2d");
  ctx.scale(ratio, ratio);
  ctx.font = "12px Segoe UI, sans-serif";
  return { ctx, width, height };
}

function drawMap(id, order, color) {
  const { ctx, width, height } = surface(id);
  const points = result.points;
  const xs = points.map((p) => p[1]),
    ys = points.map((p) => p[2]);
  const left = Math.min(...xs),
    right = Math.max(...xs);
  const bottom = Math.min(...ys),
    top = Math.max(...ys);
  const scale = Math.min(
    (width - 88) / Math.max(right - left, 1),
    (height - 40) / Math.max(top - bottom, 1),
  );
  const xy = points.map(([, x, y]) => [
    width / 2 + (x - (left + right) / 2) * scale,
    height / 2 - (y - (top + bottom) / 2) * scale,
  ]);
  ctx.strokeStyle = "#e3ebeb";
  ctx.beginPath();
  for (let x = 0; x < width; x += 24) {
    ctx.moveTo(x, 0);
    ctx.lineTo(x, height);
  }
  for (let y = 0; y < height; y += 24) {
    ctx.moveTo(0, y);
    ctx.lineTo(width, y);
  }
  ctx.stroke();
  ctx.beginPath();
  ctx.moveTo(...xy[0]);
  for (const i of order) ctx.lineTo(...xy[i]);
  ctx.closePath();
  ctx.lineWidth = 1.7;
  ctx.strokeStyle = color;
  ctx.stroke();
  for (let i = 1; i < xy.length; i++) {
    const [x, y] = xy[i];
    ctx.beginPath();
    ctx.arc(x, y, 3.6, 0, 2 * Math.PI);
    ctx.fillStyle = color;
    ctx.fill();
    if (order.length <= 12) {
      ctx.fillStyle = "#213740";
      ctx.fillText(
        points[i][0],
        Math.min(x + 5, width - ctx.measureText(points[i][0]).width - 2),
        y - 5,
      );
    }
  }
  ctx.save();
  ctx.translate(...xy[0]);
  ctx.rotate(Math.PI / 4);
  ctx.fillStyle = "#183941";
  ctx.fillRect(-5, -5, 10, 10);
  ctx.restore();
}

function drawHistory() {
  const { ctx, width, height } = surface("history");
  const values = result.history;
  const first = values[0],
    last = values[values.length - 1];
  const x = (i) => 64 + ((width - 90) * i) / Math.max(values.length - 1, 1);
  const y = (value) =>
    15 + ((height - 48) * (first - value)) / (first - last || 1);
  ctx.fillStyle = "#b3c4c5";
  for (const tick of new Set([first, last])) {
    ctx.fillText(tick.toFixed(2), 9, y(tick) + 4);
    ctx.fillStyle = "#34474d";
    ctx.fillRect(63, y(tick), width - 88, 1);
    ctx.fillStyle = "#b3c4c5";
  }
  ctx.beginPath();
  ctx.moveTo(x(0), y(first));
  for (let i = 1; i < values.length; i++) {
    ctx.lineTo(x(i), y(values[i - 1]));
    ctx.lineTo(x(i), y(values[i]));
  }
  ctx.strokeStyle = "#64dcbd";
  ctx.lineWidth = 2.5;
  ctx.stroke();
  ctx.fillText("0", x(0), height - 8);
  ctx.textAlign = "right";
  ctx.fillText(String(values.length - 1), width - 18, height - 8);
}

function redraw() {
  if (!result || el("results").hidden) return;
  drawMap("inputMap", result.baseline, "#9a5733");
  drawMap("bestMap", result.order, "#097e70");
  drawHistory();
}

function display(r) {
  el("copyStatus").textContent = "";
  el("manualCommand").hidden = true;
  result = r;
  el("results").hidden = false;
  const ids = (order) =>
    [0, ...order, 0].map((i) => r.points[i][0]).join(" → ");
  el("inputOrder").textContent = ids(r.baseline);
  el("bestOrder").textContent = ids(r.order);
  el("initial").textContent = units(r.initial);
  el("distance").textContent = units(r.distance);
  el("saving").textContent =
    r.improvement === null
      ? "Improvement N/A"
      : r.improvement.toFixed(2) + "% improvement";
  el("status").textContent = [
    r.file,
    r.order.length + " deliveries",
    "Seed " + r.seed,
    r.valid ? "Valid route" : "Invalid route",
    r.millis.toFixed(2) + " ms",
  ].join("  ·  ");
  el("chartSummary").textContent =
    "Initial best " +
    units(r.history[0]) +
    " · Final best first reached at generation " +
    r.history.indexOf(r.distance);
  el("settings").textContent = [
    "Population " + r.population,
    r.generations + " generations",
    "Crossover " + r.crossover,
    "Mutation " + r.mutation,
    "Tournament " + r.tournament,
    "Elites " + r.elites,
  ].join("  ·  ");
  redraw();
}

function terminalCommand(run) {
  // PowerShell also treats typographic single quotes as quote delimiters.
  const file = run.file.replace(/['\u2018-\u201b]/g, ch => "'" + ch);
  const args = [run.seed, run.population, run.generations, run.crossover,
    run.mutation, run.tournament, run.elites];
  return 'java -cp out planner.app.Main ' + "'examples/" + file + "' " + args.join(" ");
}

el("copyCommand").addEventListener("click", async () => {
  const command = terminalCommand(result);
  try {
    await navigator.clipboard.writeText(command);
    el("copyStatus").textContent = "Copied for PowerShell.";
  } catch {
    const field = el("manualCommand");
    field.value = command;
    field.hidden = false;
    field.select();
    el("copyStatus").textContent = "Press Ctrl+C to copy the selected command.";
  }
});

const parameters = [
  ["population", "Population size", 2, 500, 1, 100],
  ["generations", "Generations", 0, 2000, 1, 500],
  ["crossover", "Crossover probability", 0, 1, 0.01, 0.9],
  ["mutation", "Mutation probability", 0, 1, 0.01, 0.05],
  ["tournament", "Tournament size", 1, 100, 1, 3],
  ["elites", "Elite count", 0, 99, 1, 2],
];

function createParameter([key, title, min, max, step, initial]) {
  const row = document.createElement("div");
  row.className = "parameter";
  const label = document.createElement("label");
  label.htmlFor = key;
  label.textContent = title;
  const number = document.createElement("input");
  Object.assign(number, {
    type: "number",
    id: key,
    name: key,
    min,
    max,
    step,
    value: initial,
    required: true,
  });
  const slider = document.createElement("input");
  Object.assign(slider, {
    type: "range",
    id: key + "Range",
    min,
    max,
    step,
    value: initial,
  });
  slider.setAttribute("aria-label", title + " slider");
  slider.addEventListener("input", () => {
    number.value = slider.value;
  });
  number.addEventListener("input", () => {
    if (number.validity.valid) slider.value = number.value;
  });
  row.append(label, number, slider);
  el("parameters").append(row);
}

function updateLimits() {
  if (!el("population").validity.valid) return;
  for (const key of ["tournament", "elites"]) {
    const limit = Number(el("population").value) - (key === "elites" ? 1 : 0);
    el(key).max = el(key + "Range").max = limit;
  }
}

function pending() {
  updateLimits();
  el("status").textContent =
    "Settings changed · Run optimization to update the plots.";
}

async function run() {
  const query = new URLSearchParams(new FormData(el("controls")));
  el("panel").disabled = true;
  el("status").textContent = "Computing routes…";
  try {
    display(await request("/api/run?" + query));
  } catch (e) {
    el("status").textContent = e.message;
  } finally {
    el("panel").disabled = el("run").disabled = false;
  }
}

parameters.forEach(createParameter);
el("defaults").addEventListener("click", () => {
  for (const [key, , , , , initial] of parameters) el(key).value = initial;
  updateLimits();
  for (const [key] of parameters) el(key + "Range").value = el(key).value;
  pending();
});
el("controls").addEventListener("submit", (event) => {
  event.preventDefault();
  run();
});
el("controls").addEventListener("input", pending);
window.addEventListener("resize", redraw);

async function start() {
  const files = await request("/api/examples");
  if (!files.length)
    throw new Error("Add a delivery file to the examples folder.");
  for (const file of files) el("file").add(new Option(file, file));
  el("file").value = files.includes("first-ten.txt")
    ? "first-ten.txt"
    : files[0];
  await run();
}
start().catch((e) => {
  el("status").textContent = e.message;
});
