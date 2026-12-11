document.documentElement.classList.add("js");
const calm = matchMedia("(prefers-reduced-motion: reduce)").matches;

/* The ring at the top of the page: a small working copy of the app's Home screen. */
const ring = document.getElementById("ring");
if (ring) {
  const ICONS = {
    house: "M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z",
    transport: "M12 2c-4.42 0-8 .5-8 4v9.5C4 17.43 5.57 19 7.5 19L6 20.5v.5h12v-.5L16.5 19c1.93 0 3.5-1.57 3.5-3.5V6c0-3.5-3.58-4-8-4zM7.5 17c-.83 0-1.5-.67-1.5-1.5S6.67 14 7.5 14s1.5.67 1.5 1.5S8.33 17 7.5 17zm3.5-6H6V6h5v5zm5.5 6c-.83 0-1.5-.67-1.5-1.5s.67-1.5 1.5-1.5 1.5.67 1.5 1.5-.67 1.5-1.5 1.5zm1.5-6h-5V6h5v5z",
    food: "M11 9H9V2H7v7H5V2H3v7c0 2.12 1.66 3.84 3.75 3.97V22h2.5v-9.03C11.34 12.84 13 11.12 13 9V2h-2v7zm5-3v8h2.5v8H21V2c-2.76 0-5 2.24-5 4z",
    movies: "M18 4l2 4h-3l-2-4h-2l2 4h-3l-2-4H8l2 4H7L5 4H4c-1.1 0-1.99.9-1.99 2L2 18c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V4h-4z",
    petrol: "M19.77 7.23l.01-.01-3.72-3.72L15 4.56l2.11 2.11c-.94.36-1.61 1.26-1.61 2.33 0 1.38 1.12 2.5 2.5 2.5.36 0 .69-.08 1-.21v7.21c0 .55-.45 1-1 1s-1-.45-1-1V14c0-1.1-.9-2-2-2h-1V5c0-1.1-.9-2-2-2H6c-1.1 0-2 .9-2 2v16h10v-7.5h1.5v5c0 1.38 1.12 2.5 2.5 2.5s2.5-1.12 2.5-2.5V9c0-.69-.28-1.32-.73-1.77zM12 10H6V5h6v5zm6 0c-.55 0-1-.45-1-1s.45-1 1-1 1 .45 1 1-.45 1-1 1z",
    health: "M20 6h-4V4c0-1.1-.9-2-2-2h-4c-1.1 0-2 .9-2 2v2H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V8c0-1.1-.9-2-2-2zM10 4h4v2h-4V4zm6 11h-3v3h-2v-3H8v-2h3v-3h2v3h3v2z",
    salary: "M20 6h-4V4c0-1.11-.89-2-2-2h-4c-1.11 0-2 .89-2 2v2H4c-1.11 0-1.99.89-1.99 2L2 19c0 1.11.89 2 2 2h16c1.11 0 2-.89 2-2V8c0-1.11-.89-2-2-2zm-6 0h-4V4h4v2z",
    friends: "M16 11c1.66 0 2.99-1.34 2.99-3S17.66 5 16 5c-1.66 0-3 1.34-3 3s1.34 3 3 3zm-8 0c1.66 0 2.99-1.34 2.99-3S9.66 5 8 5C6.34 5 5 6.34 5 8s1.34 3 3 3zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5c0-2.33-4.67-3.5-7-3.5zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z",
  };
  const SPENT = [
    ["house", "House", "#795548"], ["transport", "Transport", "#2196F3"], ["food", "Food", "#4CAF50"],
    ["movies", "Movies", "#E91E63"], ["petrol", "Petrol", "#FF9800"], ["health", "Health", "#F44336"],
  ];
  const RECEIVED = [["salary", "Salary", "#2E9E5B"], ["friends", "Friends", "#8BC34A"]];
  const START = { house: 0, transport: 0, food: 0, movies: 0, petrol: 0, health: 0 };
  const income = { salary: 52000, friends: 1800 };
  const spent = { ...START };

  const NS = "http://www.w3.org/2000/svg";
  const C = 270, R = 124, W = 68, NODE = 223, AROUND = 2 * Math.PI * R;
  const el = (tag, attrs, parent, text) => {
    const node = document.createElementNS(NS, tag);
    for (const [k, v] of Object.entries(attrs)) node.setAttribute(k, v);
    if (text != null) node.textContent = text;
    parent.appendChild(node);
    return node;
  };
  const rupees = n => "₹" + Math.round(n).toLocaleString("en-IN");
  const sum = o => Object.values(o).reduce((a, b) => a + b, 0);

  let mode = "spent", slices = [], nodes = [], now = {}, frame = 0;

  el("circle", { class: "track", cx: C, cy: C, r: R, "stroke-width": W }, ring);
  const sliceLayer = el("g", {}, ring);
  const nodeLayer = el("g", {}, ring);
  const hub = el("g", { class: "hub", tabindex: 0, role: "button", "aria-label": "Switch between spent and received" }, ring);
  el("circle", { cx: C, cy: C, r: R - W / 2 - 5 }, hub);
  const modeText = el("text", { class: "mode", x: C, y: C - 27 }, hub);
  const totalText = el("text", { class: "total num", x: C, y: C + 10 }, hub);
  const otherText = el("text", { class: "other num", x: C, y: C + 36 }, hub);

  const cats = () => (mode === "spent" ? SPENT : RECEIVED);
  const data = () => (mode === "spent" ? spent : income);

  function build() {
    sliceLayer.replaceChildren();
    nodeLayer.replaceChildren();
    slices = cats().map(([key, , colour]) => {
      const arc = el("circle", { class: "slice", cx: C, cy: C, r: R, "stroke-width": W, stroke: colour }, sliceLayer);
      arc.addEventListener("click", () => bump(key));
      return arc;
    });
    nodes = cats().map(([key, name, colour], i) => {
      const a = (i * 360 / cats().length - 90) * Math.PI / 180;
      const x = C + NODE * Math.cos(a), y = C + NODE * Math.sin(a) - 12;
      const g = el("g", { class: "node" }, nodeLayer);
      el("circle", { cx: x, cy: y, r: 29, fill: colour + "26", stroke: colour, "stroke-width": 1.6 }, g);
      el("path", { d: ICONS[key], fill: colour, transform: `translate(${x - 14} ${y - 14}) scale(1.1667)` }, g);
      el("text", { class: "name", x, y: y + 47 }, g, name);
      return { g, pct: el("text", { class: "pct num", x, y: y + 65, style: `fill:${colour}` }, g) };
    });
  }

  /* Turn the ring so each slice sits near its own icon, like the app does. */
  function target() {
    const values = cats().map(([key]) => data()[key]), total = values.reduce((a, b) => a + b, 0);
    const share = values.map(v => (total ? v / total : 0));
    let from = 0, sx = 0, sy = 0;
    share.forEach((f, i) => {
      const off = (i * 360 / share.length - (from + f / 2) * 360) * Math.PI / 180;
      sx += Math.cos(off) * Math.min(f, .3); sy += Math.sin(off) * Math.min(f, .3);
      from += f;
    });
    return { share, total, turn: total ? Math.atan2(sy, sx) * 180 / Math.PI : 0 };
  }

  function draw(s) {
    let from = 0;
    s.share.forEach((f, i) => {
      const gap = f > .999 || f === 0 ? 0 : Math.min(3.5, f * AROUND * .4);
      slices[i].setAttribute("stroke-dasharray", `${Math.max(0, f * AROUND - gap)} ${AROUND}`);
      slices[i].setAttribute("transform", `rotate(${s.turn + from * 360 - 90} ${C} ${C})`);
      slices[i].style.display = f < .0005 ? "none" : "";
      nodes[i].pct.textContent = f >= .005 ? Math.round(f * 100) + "%" : "";
      from += f;
    });
    totalText.textContent = rupees(s.total);
    now = s;
  }

  function show(animate = true) {
    const end = target(), start = now.share && now.share.length === end.share.length ? now : { share: end.share.map(() => 0), total: 0, turn: end.turn - 60 };
    modeText.textContent = mode === "spent" ? "SPENT" : "RECEIVED";
    totalText.style.fill = mode === "spent" ? "var(--red)" : "var(--green)";
    otherText.textContent = mode === "spent" ? "+" + rupees(sum(income)) : "−" + rupees(sum(spent));
    otherText.style.fill = mode === "spent" ? "var(--green)" : "var(--red)";
    cancelAnimationFrame(frame);
    if (calm || !animate) return draw(end);
    const turnBy = ((end.turn - start.turn + 540) % 360) - 180, t0 = performance.now();
    (function tick(t) {
      const p = Math.min(1, Math.max(0, (t - t0) / 620)), e = 1 - Math.pow(1 - p, 3);
      draw({
        share: end.share.map((f, i) => start.share[i] + (f - start.share[i]) * e),
        total: start.total + (end.total - start.total) * e,
        turn: start.turn + turnBy * e,
      });
      if (p < 1) frame = requestAnimationFrame(tick);
    })(t0);
  }

  function bump(key) {
    const node = nodes[cats().findIndex(c => c[0] === key)];
    if (!node) return;
    node.g.classList.add("hit");
    setTimeout(() => node.g.classList.remove("hit"), 260);
  }

  function flip() {
    mode = mode === "spent" ? "received" : "spent";
    now = {};
    build();
    show();
  }
  function spend(key, amount) {
    if (mode !== "spent") { mode = "spent"; now = {}; build(); }
    spent[key] += amount;
    show();
    bump(key);
  }

  hub.addEventListener("click", flip);
  hub.addEventListener("keydown", e => { if (e.key === "Enter" || e.key === " ") { e.preventDefault(); flip(); } });
  document.querySelectorAll("[data-spend]").forEach(b => b.addEventListener("click", () => { stopIntro(); spend(b.dataset.spend, +b.dataset.amount); }));
  document.getElementById("again").addEventListener("click", () => { stopIntro(); Object.assign(spent, START); if (mode !== "spent") flip(); else show(); });

  /* A few days of spending play in, then it's the visitor's turn. */
  const month = [["house", 12000], ["food", 1480], ["transport", 2160], ["petrol", 1200], ["movies", 700], ["food", 1900], ["health", 420]];
  let timer = 0, left = [...month];
  const stopIntro = () => { clearTimeout(timer); left.forEach(([k, v]) => { spent[k] += v; }); left = []; };
  build();
  if (calm) { stopIntro(); show(false); } else {
    show(false);
    (function next() {
      const entry = left.shift();
      if (!entry) return;
      spend(...entry);
      timer = setTimeout(next, 430);
    })();
  }
}

/* The trackers: names and arrows move the row sideways. */
const rail = document.querySelector(".rail");
if (rail) {
  const cards = [...rail.children], tabs = [...document.querySelectorAll(".tabs a")], bar = document.querySelector(".tabs");
  const arrows = [...document.querySelectorAll("[data-go]")];
  const how = calm ? "auto" : "smooth";
  let at = -1, goal = -1; // goal: the card a click is still sliding to
  const mark = i => {
    if (i === at) return;
    at = i;
    tabs.forEach((t, k) => (k === i ? t.setAttribute("aria-current", "true") : t.removeAttribute("aria-current")));
    bar.scrollTo({ left: tabs[i].offsetLeft - bar.offsetLeft - (bar.clientWidth - tabs[i].offsetWidth) / 2, behavior: how });
    arrows[0].disabled = i === 0;
    arrows[1].disabled = i === cards.length - 1;
  };
  const go = i => {
    goal = i;
    rail.scrollTo({ left: cards[i].offsetLeft - cards[0].offsetLeft, behavior: how });
    mark(i);
  };
  const read = () => {
    const end = rail.scrollWidth - rail.clientWidth;
    const offs = cards.map(c => Math.abs(Math.min(end, c.offsetLeft - cards[0].offsetLeft) - rail.scrollLeft));
    if (goal >= 0) { if (offs[goal] < 4) goal = -1; return; }
    mark(rail.scrollLeft >= end - 4 ? cards.length - 1 : offs.indexOf(Math.min(...offs)));
  };
  rail.addEventListener("scroll", read, { passive: true });
  rail.addEventListener("scrollend", () => { goal = -1; read(); });
  ["wheel", "pointerdown", "touchstart", "keydown"].forEach(e => rail.addEventListener(e, () => { goal = -1; }, { passive: true }));
  tabs.forEach((t, i) => t.addEventListener("click", e => { e.preventDefault(); go(i); }));
  arrows.forEach(b => b.addEventListener("click", () => go(Math.min(cards.length - 1, Math.max(0, at + +b.dataset.go)))));
  mark(0);
}

/* Paid back: other trackers against just.track. */
const bill = document.getElementById("bill");
if (bill) {
  const say = {
    others: ["₹14,000", "₹10,500", "Your friends paid their share, so the app says you earned ₹10,500 and overspent by the same."],
    fair: ["₹3,500", "₹0", "The stay cost you ₹3,500. That’s what the month shows, and nothing is counted as income."],
  };
  const buttons = bill.querySelectorAll("[data-view]");
  buttons.forEach(b => b.addEventListener("click", () => {
    const view = b.dataset.view, [out, into, why] = say[view];
    buttons.forEach(o => o.setAttribute("aria-pressed", o === b));
    bill.classList.toggle("fair", view === "fair");
    document.getElementById("out").textContent = out;
    document.getElementById("into").textContent = into;
    document.getElementById("why").textContent = why;
  }));
}
