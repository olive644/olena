const skinPalette = [
  ["Pêssego", "#efaa89", "none"],
  ["Claro", "#f4c9ad", "sepia(.2) brightness(1.1)"],
  ["Caramelo", "#b97958", "sepia(.3) saturate(1.15) brightness(.8)"],
  ["Castanho", "#80523b", "sepia(.4) saturate(1.1) brightness(.6)"],
  ["Lilás", "#b69ac8", "hue-rotate(280deg) saturate(.55)"],
  ["Porcelana", "#f7d8c6", "sepia(.12) saturate(.7) brightness(1.2)"],
  ["Dourado", "#d9a16d", "sepia(.4) saturate(1.2) brightness(.95)"],
  ["Mel", "#c28a5b", "sepia(.45) saturate(1.2) brightness(.83)"],
  ["Canela", "#9d6244", "sepia(.45) saturate(1.15) brightness(.69)"],
  ["Cacau", "#60412f", "sepia(.48) saturate(1.05) brightness(.47)"],
  ["Ébano", "#403027", "sepia(.5) saturate(.9) brightness(.34)"],
  ["Rosado", "#eea5ae", "hue-rotate(337deg) saturate(.8) brightness(1.05)"],
  ["Rosa", "#e793ca", "hue-rotate(305deg) saturate(1.05) brightness(1.02)"],
  ["Lavanda", "#a8a0d4", "hue-rotate(250deg) saturate(.62) brightness(1.05)"],
  ["Azul", "#85b9ce", "hue-rotate(180deg) saturate(.65) brightness(1.03)"],
  ["Menta", "#9bbca1", "hue-rotate(105deg) saturate(.45)"],
  ["Oliva", "#a7ad78", "hue-rotate(65deg) saturate(.4) brightness(.85)"],
  ["Cinza", "#aaa39d", "grayscale(1) brightness(.83)"],
];
const skins = skinPalette.map((t) => t[2]),
  skinOrder = [5, 1, 0, 6, 7, 2, 8, 3, 9, 10, 11, 12, 4, 13, 14, 15, 16, 17];
const names = {
  roupa: ["Camiseta", "Moletom", "Jaqueta", "Polo", "Gola alta", "Camisa"],
  skin: skinPalette.map((t) => t[0]),
  cabelo: [
    "Bagunçado",
    "Bob verde",
    "Dois coques",
    "Ondulado azul",
    "Curto loiro",
    "Sem cabelo",
    "Afro",
    "Crespo curto",
    "Longo ruivo",
    "Tranças",
    "Pixie",
    "Moicano",
    "Degradê cacheado",
    "Topete branco",
    "Coque alto",
    "Coque baixo",
    "Rabo alto",
    "Rabo baixo",
    "Afro arredondado",
    "Cachos longos",
    "Dreads",
    "Box braids",
    "Longo com franja",
    "Liso repartido",
    "Trança lateral",
    "Coques trançados",
  ],
  olhos: [
    "De lado",
    "Outro lado",
    "Fechados",
    "Piscando",
    "Redondos",
    "Alongados",
    "Sorrindo",
    "Curiosos",
    "Serenos",
    "Determinados",
    "Surpresos",
    "Suaves",
    "Olhar alto",
    "Olhar baixo",
    "Olhar central",
    "Piscada esquerda",
  ],
  sobrancelhas: ["Anguladas", "Invertidas", "Retas", "Suaves", "Levantadas", "Assimétricas"],
  nariz: ["Riscado", "Pequeno", "Arredondado", "Alongado", "Discreto"],
  boca: ["Concentrada", "Sorriso"],
  acessorio: ["Sem acessório", "Estrela"],
};
const labels = {
  roupa: "Roupas",
  skin: "Tom de pele",
  cabelo: "Cabelo",
  olhos: "Olhos",
  sobrancelhas: "Sobrancelhas",
  nariz: "Nariz",
  boca: "Boca",
  acessorio: "Acessórios",
};
const defaults = {
  roupa: 0,
  rosto: 0,
  cabelo: 0,
  olhos: 0,
  sobrancelhas: 0,
  nariz: 0,
  boca: 0,
  acessorio: 1,
  skin: 0,
};
let state = { ...defaults },
  cat = "roupa",
  history = [];
if (typeof location !== "undefined") {
  const params = new URLSearchParams(location.search);
  if (params.has("cabelo")) {
    state.cabelo = Number(params.get("cabelo"));
    cat = "cabelo";
  }
}
function normalize(raw) {
  const s = { ...defaults, ...raw, rosto: 0 };
  for (const key of Object.keys(names))
    if (!Number.isInteger(s[key]) || s[key] < 0 || s[key] >= names[key].length)
      s[key] = defaults[key];
  return s;
}
function hasHair(id) {
  return id !== 5 && id >= 0 && id < names.cabelo.length;
}
function img(k, i, style = "") {
  return (
    '<img alt="" data-layer="' +
    k +
    '" src="reconstruidas/' +
    k +
    "-" +
    i +
    ".png" +
    (k.startsWith("cabelo") ? "?v=encaixe8" : "") +
    '" style="' +
    style +
    '">'
  );
}
function artHead(raw, part) {
  const s = normalize(raw);
  if (part === "skin")
    return '<span class="layers">' + img("rosto", 0, "filter:" + skins[s.skin]) + "</span>";
  if (part)
    return (
      '<span class="layers">' +
      (part === "acessorio"
        ? s.acessorio
          ? img("acessorio", 0)
          : '<span class="none">×</span>'
        : part === "cabelo" && !hasHair(s.cabelo)
          ? '<span class="none">×</span>'
          : img(
              part === "cabelo"
                ? "cabelo-completo"
                : ["olhos", "sobrancelhas", "nariz", "boca"].includes(part)
                  ? part + "-opcao"
                  : part,
              s[part],
              part === "nariz" ? "filter:" + skins[s.skin] : "",
            )) +
      "</span>"
    );
  return (
    '<span class="layers">' +
    (hasHair(s.cabelo) ? img("cabelo-fundo", s.cabelo) : "") +
    '<span class="skin-layer" style="filter:' +
    skins[s.skin] +
    '">' +
    img("rosto", 0) +
    img("nariz", s.nariz) +
    "</span>" +
    (s.cabelo === 16
      ? img("cabelo", s.cabelo) + img("orelhas", 0, "filter:" + skins[s.skin])
      : "") +
    img("olhos", s.olhos) +
    img("sobrancelhas", s.sobrancelhas) +
    img("boca", s.boca) +
    (hasHair(s.cabelo) && s.cabelo !== 16 ? img("cabelo", s.cabelo) : "") +
    (s.acessorio ? img("acessorio", 0) : "") +
    "</span>"
  );
}
function art(raw, part) {
  const s = normalize(raw);
  if (part === "roupa") return '<span class="layers">' + img("roupa-opcao", s.roupa) + "</span>";
  if (part) return artHead(s, part);
  return (
    '<span class="bust"><img class="bust-neck" data-layer="pescoco" src="reconstruidas/busto-pescoco-referencia.png" alt="" style="filter:' +
    skins[s.skin] +
    '"><img class="bust-shirt" data-layer="roupa" src="reconstruidas/roupa-' +
    s.roupa +
    '.png" alt=""><span class="bust-head">' +
    artHead(s) +
    "</span></span>"
  );
}

const reduceMotion = () => matchMedia("(prefers-reduced-motion: reduce)").matches;
let renderToken = 0,
  renderedState = null;
const imageCache = new Map();
function ready(src) {
  if (!imageCache.has(src))
    imageCache.set(
      src,
      new Promise((resolve) => {
        const im = new Image();
        im.onload = () => resolve();
        im.onerror = () => resolve();
        im.src = src;
      }),
    );
  return imageCache.get(src);
}
async function renderAvatar(next) {
  const hero = document.querySelector("#hero"),
    token = ++renderToken,
    html = art(next),
    temp = document.createElement("div");
  temp.innerHTML = html;
  hero.setAttribute("aria-busy", "true");
  await Promise.all([...temp.querySelectorAll("img")].map((im) => ready(im.src)));
  if (token !== renderToken) return;
  hero.getAnimations({ subtree: true }).forEach((a) => a.cancel());
  hero.querySelectorAll("[data-fx-ghost],.avatar-fx").forEach((n) => n.remove());
  const old = hero.firstElementChild?.cloneNode(true),
    changed = renderedState && Object.keys(names).filter((k) => next[k] !== renderedState[k]);
  hero.innerHTML = html;
  renderedState = { ...next };
  hero.setAttribute("aria-busy", "false");
  if (!old || !changed?.length || reduceMotion()) return;
  old.dataset.fxGhost = "true";
  old.style.cssText = "position:absolute;inset:0;height:100%;margin:auto;pointer-events:none";
  hero.append(old);
  const current = hero.firstElementChild;
  current.animate(
    [
      { opacity: 0, transform: "translateY(3px) scale(.985)" },
      { opacity: 1, transform: "translateY(0) scale(1)" },
    ],
    { duration: 280, easing: "cubic-bezier(.2,.75,.3,1)" },
  );
  const fade = old.animate([{ opacity: 1 }, { opacity: 0 }], {
    duration: 230,
    easing: "ease-out",
    fill: "forwards",
  });
  fade.finished.then(
    () => old.remove(),
    () => old.remove(),
  );
  const fx = document.createElement("span");
  fx.className = "avatar-fx";
  fx.setAttribute("aria-hidden", "true");
  hero.append(fx);
  for (let i = 0; i < 6; i++) {
    const n = document.createElement("i"),
      angle = (i / 6) * Math.PI * 2;
    n.style.cssText =
      "left:" +
      (50 + Math.cos(angle) * 35) +
      "%;top:" +
      (40 + Math.sin(angle) * 30) +
      "%;background:" +
      ["#f5cd39", "#ab8bc9", "#e8d8ad"][i % 3];
    fx.append(n);
    n.animate(
      [
        { opacity: 0, transform: "translate(0,6px) scale(.3) rotate(0deg)" },
        { opacity: 1, offset: 0.25 },
        {
          opacity: 0,
          transform:
            "translate(" +
            Math.cos(angle) * 18 +
            "px," +
            (Math.sin(angle) * 18 - 8) +
            "px) scale(.8) rotate(70deg)",
        },
      ],
      { duration: 500, delay: i * 18, easing: "ease-out" },
    );
  }
  setTimeout(() => fx.remove(), 650);
}

function snapshot() {
  history.push({ ...state });
  if (history.length > 60) history.shift();
}
let lastCategory;
function draw() {
  state = normalize(state);
  if (!names[cat]) cat = "roupa";
  renderAvatar({ ...state });
  const tabs = document.querySelector(".tabs"),
    scroll = tabs.scrollLeft;
  tabs.classList.remove("hide");
  tabs.innerHTML = Object.entries(labels)
    .map(
      ([k, v]) =>
        '<button data-cat="' +
        k +
        '" class="' +
        (cat === k ? "active" : "") +
        '" aria-pressed="' +
        (cat === k) +
        '">' +
        v +
        "</button>",
    )
    .join("");
  tabs.scrollLeft = scroll;
  document.querySelectorAll("[data-cat]").forEach(
    (b) =>
      (b.onclick = () => {
        cat = b.dataset.cat;
        draw();
      }),
  );
  document.querySelector("#sectionlabel").textContent = labels[cat];
  document.querySelector("#count").textContent = names[cat].length + " opções";
  const options = document.querySelector("#options"),
    oldScroll = cat === lastCategory ? options.scrollTop : 0,
    changedCategory = cat !== lastCategory;
  lastCategory = cat;
  const choices = cat === "skin" ? skinOrder : names[cat].map((_, i) => i);
  document.querySelector("#options").innerHTML = choices
    .map(
      (i) =>
        '<button class="tile ' +
        (state[cat] === i ? "selected" : "") +
        '" data-i="' +
        i +
        '" aria-label="' +
        names[cat][i] +
        '" aria-pressed="' +
        (state[cat] === i) +
        '">' +
        art({ ...state, [cat]: i }, cat) +
        "<span>" +
        names[cat][i] +
        "</span></button>",
    )
    .join("");
  options.scrollTop = oldScroll;
  if (changedCategory && !reduceMotion())
    options.animate(
      [
        { opacity: 0, transform: "translateY(8px)" },
        { opacity: 1, transform: "translateY(0)" },
      ],
      { duration: 220, easing: "ease-out" },
    );
  document.querySelectorAll("[data-i]").forEach(
    (b) =>
      (b.onclick = () => {
        if (state[cat] === +b.dataset.i) return;
        snapshot();
        state[cat] = +b.dataset.i;
        draw();
      }),
  );
}
document.querySelector(".random").onclick = () => {
  snapshot();
  for (const key of Object.keys(names)) state[key] = Math.floor(Math.random() * names[key].length);
  state.rosto = 0;
  draw();
};
document.querySelector(".undo").onclick = () => {
  if (history.length) {
    state = history.pop();
    draw();
  }
};
document.querySelector(".theme").onclick = () =>
  document.querySelector(".app").classList.toggle("dark");
document.querySelector("#save").onclick = () => {
  state = normalize(state);
  localStorage.setItem("olena-reconstruido-preview", JSON.stringify(state));
  document.querySelector("#editor").classList.add("hide");
  document.querySelector(".savedpanel").classList.remove("hide");
  document.querySelector(".savedavatar").innerHTML = art(state);
  document.querySelector(".bottom").classList.add("hide");
};
function again() {
  document.querySelector("#editor").classList.remove("hide");
  document.querySelector(".savedpanel").classList.add("hide");
  document.querySelector(".bottom").classList.remove("hide");
}
document.querySelector("#again").onclick = again;
document.querySelector("#back").onclick = again;
draw();
