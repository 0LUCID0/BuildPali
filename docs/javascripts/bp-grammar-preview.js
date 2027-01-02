// Pattern and mask previews of the docs site: choose a kind and its numbers, and see the blocks BuildPali's own code places or matches.
// Parts: texts, block colours, the blocks (canvas), the controls with the command line, start on each page.
(function () {
  const DATA = new URL("../assets/grammar-preview.json", document.currentScript.src);

  const TEXT = {
    ko: {
      copy: "명령 복사",
      copied: "복사했습니다",
      pattern: {
        title: "패턴 미리보기",
        kind: "패턴 종류",
        kinds: { single: "단일 블록", several: "여러 블록", weight: "비율로 섞기", alternate: "번갈아 놓기", gradient: "그라디언트", noise: "노이즈", spaced: "간격 두기" },
        about: {
          single: "모든 칸에 같은 블록을 놓습니다.",
          several: "쉼표로 나열한 블록을 같은 비율로 섞습니다.",
          weight: "앞 블록이 뒤 블록보다 몇 배 자주 나올지 정합니다.",
          alternate: "땅을 위에서 본 모습입니다. 블록을 차례로 번갈아 놓습니다. 무늬는 좌표로 정해져, 놓는 순서와 상관없이 이웃한 편집끼리 이어집니다.",
          gradient: "한쪽 끝에서 다른 쪽 끝으로 블록이 바뀝니다. dither는 경계를 섞는 방식입니다.",
          noise: "비슷한 블록끼리 덩어리를 이룹니다. size가 클수록 덩어리가 커집니다.",
          spaced: "땅을 위에서 본 모습입니다. 적은 거리보다 가깝지 않게 흩뿌리고, 나머지 칸은 원래 블록을 그대로 둡니다.",
        },
        options: { shape: "무늬", "weight n": "비율", "spaced n": "거리", axis: "방향", dither: "경계", type: "모양", size: "덩어리 크기" },
        values: { "cycle({0},{2})": "체크무늬", "cycle({0},{1},{2})": "대각선 줄무늬", "ignore(z,cycle2d({0},{2},x=2))": "곧은 줄무늬", "cycle2d({0},{2},x=3,z=3)": "큰 체크무늬", y: "아래에서 위로", x: "가로로", none: "섞지 않음", blue: "자연스럽게", bayer: "규칙적으로" },
        sets: ["돌", "나무", "테라코타"],
        set: "재료",
        before: "원래 블록",
        picture: (list) => `가로 24칸, 세로 12칸: ${list}`,
        note: (area) => `모드의 패턴 코드가 계산한 결과입니다. ${area}을 선택하고 명령을 실행하면 같은 배치가 나옵니다. 색은 블록을 구분하는 표시입니다.`,
        wall: "x 0~23, y 0~11, z 0인 벽",
        floor: "x 0~23, y 0, z 0~11인 바닥",
      },
      mask: {
        title: "마스크 미리보기",
        kind: "마스크 종류",
        kinds: {
          single: "단일 블록", several: "여러 블록", not: "제외하기", both: "둘 다 맞는 칸", function: "함수",
          height: "높이", neighbour: "이웃 블록", near: "가까운 칸", chance: "확률",
        },
        about: {
          single: "적은 블록만 고릅니다.",
          several: "|로 이은 블록 가운데 하나면 고릅니다.",
          not: "!를 붙인 블록만 빼고 모두 고릅니다.",
          both: "&로 이은 두 조건에 모두 맞는 칸만 고릅니다. 여기서는 공기와 맞닿은 블록입니다.",
          function: "블록의 성질이나 놓인 자리로 고릅니다. surface는 드러난 블록, wall은 옆면이 드러난 블록, underground는 드러나지 않은 블록입니다.",
          height: "적은 높이 이상만 고릅니다. 그림의 맨 아랫줄이 y 0입니다.",
          neighbour: "above는 그 블록 바로 위, below는 바로 아래, touching은 맞닿은 칸을 고릅니다.",
          near: "그 블록에서 적은 거리 안에 있는 칸을 고릅니다.",
          chance: "적은 확률로 칸을 고릅니다. 0.3이면 열 칸에 세 칸쯤입니다.",
        },
        options: { block: "블록", blocks: "블록", f: "함수", from: "높이", n: "거리", p: "확률" },
        values: {},
        picked: (n, all) => `${all}칸 가운데 ${n}칸이 맞습니다`,
        picture: (list) => `언덕, 굴, 나무, 연못이 있는 땅의 단면. 마스크에 맞는 칸: ${list}`,
        none: "없음",
        note: () => "모드의 마스크 코드가 계산한 결과입니다. 밝게 테두리가 쳐진 칸만 명령이 바꿉니다. 색은 블록을 구분하는 표시입니다.",
      },
    },
    en: {
      copy: "Copy command",
      copied: "Copied",
      pattern: {
        title: "Pattern preview",
        kind: "Kind of pattern",
        kinds: { single: "One block", several: "Several blocks", weight: "Weighted mix", alternate: "In turn", gradient: "Gradient", noise: "Noise", spaced: "Spacing" },
        about: {
          single: "Places the same block in every cell.",
          several: "Mixes the listed blocks in equal shares.",
          weight: "Sets how many times more often the first block comes up than the second.",
          alternate: "Ground seen from above. Places the blocks in turn. The coordinates decide the layout, not the order of placing, so edits side by side join up.",
          gradient: "Changes from one block to the next across the wall. dither is how the borders mix.",
          noise: "Groups the same blocks into patches. A larger size makes larger patches.",
          spaced: "Ground seen from above. Scatters a block no closer than the distance and leaves the other cells as they were.",
        },
        options: { shape: "Layout", "weight n": "Share", "spaced n": "Distance", axis: "Direction", dither: "Borders", type: "Shape", size: "Patch size" },
        values: { "cycle({0},{2})": "Checkerboard", "cycle({0},{1},{2})": "Diagonal stripes", "ignore(z,cycle2d({0},{2},x=2))": "Straight stripes", "cycle2d({0},{2},x=3,z=3)": "Large checkerboard", y: "Bottom to top", x: "Left to right", none: "Sharp", blue: "Natural", bayer: "Regular" },
        sets: ["Stone", "Wood", "Terracotta"],
        set: "Material",
        before: "Block that was there",
        picture: (list) => `24 by 12 blocks: ${list}`,
        note: (area) => `Computed by the mod's own pattern code. Select the ${area} and run the command to get the same layout. The colours only tell the blocks apart.`,
        wall: "wall x 0 to 23, y 0 to 11, z 0",
        floor: "floor x 0 to 23, y 0, z 0 to 11",
      },
      mask: {
        title: "Mask preview",
        kind: "Kind of mask",
        kinds: {
          single: "One block", several: "Any of several", not: "All but one", both: "Both at once", function: "Function",
          height: "Height", neighbour: "Neighbours", near: "Nearby", chance: "Chance",
        },
        about: {
          single: "Matches only the block you name.",
          several: "Matches any of the blocks joined by |.",
          not: "Matches everything but the block after !.",
          both: "Matches cells that fit both conditions joined by &. Here: that block where it touches air.",
          function: "Matches by what a block is or where it lies. surface is open to air, wall has a side open, underground has no face open.",
          height: "Matches from that height up. The bottom row of the picture is y 0.",
          neighbour: "above matches the cell right above that block, below the one right below, touching the cells next to it.",
          near: "Matches cells within that distance of the block.",
          chance: "Matches cells by chance. 0.3 is about three cells in ten.",
        },
        options: { block: "Block", blocks: "Blocks", f: "Function", from: "Height", n: "Distance", p: "Chance" },
        values: {},
        picked: (n, all) => `${n} of ${all} cells match`,
        picture: (list) => `Cut through ground with hills, a cave, a tree and a pond. Cells the mask matches: ${list}`,
        none: "none",
        note: () => "Computed by the mod's own mask code. The command changes only the bright outlined cells. The colours only tell the blocks apart.",
      },
    },
  };

  const COLOURS = {
    deepslate: "#55555b", stone: "#8b8b8b", calcite: "#dedfda",
    spruce_planks: "#735532", oak_planks: "#ab8b55", birch_planks: "#d3c389",
    red_terracotta: "#8f3d2e", orange_terracotta: "#b8662f", yellow_terracotta: "#d9a23c",
    grass_block: "#6f9f4a", dirt: "#8a6242", coal_ore: "#3f3f42", water: "#3f76d6", sand: "#dccf9f",
    oak_log: "#6b5232", oak_leaves: "#3f7a34",
  };
  const FADE = 260; // milliseconds a changed cell takes
  const still = matchMedia("(prefers-reduced-motion: reduce)");

  let ids = 0;
  let data = null; // the promise of the walls, loaded once

  const el = (tag, name, text) => {
    const e = document.createElement(tag);
    if (name) e.className = name;
    if (text) e.textContent = text;
    return e;
  };

  // ---- The blocks ----

  /** Draws cells into the canvas; the ones that change fade. A cell is {colour, match}: match is true, false or not given. */
  function createPicture(canvas, width, height) {
    const pen = canvas.getContext("2d");
    let cells = [];
    let old = [];
    let style = null; // read once per picture
    let from = 0;
    let only = null; // the one colour shown in full while the legend points at it
    const same = (a, b) => a && a.colour === b.colour && a.match === b.match;

    function cell(x, y, size, { colour, match }, light) {
      pen.globalAlpha = light * (only !== null && colour !== only ? 0.18 : 1) * (match === false ? 0.3 : 1);
      if (colour) {
        pen.fillStyle = colour;
        pen.fillRect(x * size, y * size, size, size);
        // a little light and dark per cell and an edge, so neighbours of one block still read as blocks
        const shade = ((x * 7 + y * 13 + x * y * 5) % 7) - 3;
        pen.fillStyle = shade < 0 ? `rgba(0, 0, 0, ${-shade * 0.018})` : `rgba(255, 255, 255, ${shade * 0.018})`;
        pen.fillRect(x * size, y * size, size, size);
        pen.fillStyle = "rgba(255, 255, 255, 0.16)";
        pen.fillRect(x * size, y * size, size, Math.max(1, size * 0.06));
        pen.fillStyle = "rgba(0, 0, 0, 0.2)";
        pen.fillRect(x * size, (y + 1) * size - Math.max(1, size * 0.06), size, Math.max(1, size * 0.06));
        pen.fillRect((x + 1) * size - Math.max(1, size * 0.05), y * size, Math.max(1, size * 0.05), size);
      } else if (match) {
        pen.fillStyle = style.getPropertyValue("--match-air");
        pen.fillRect(x * size, y * size, size, size);
      } else if (match === undefined) {
        pen.strokeStyle = style.getPropertyValue("--before");
        pen.lineWidth = Math.max(1, size * 0.05);
        pen.strokeRect((x + 0.14) * size, (y + 0.14) * size, size * 0.72, size * 0.72);
      }
    }

    function draw(now) {
      if (!canvas.isConnected) return;
      style = getComputedStyle(canvas);
      const done = still.matches ? 1 : Math.min(1, (now - from) / FADE);
      const size = canvas.width / width;
      pen.clearRect(0, 0, canvas.width, canvas.height);
      cells.forEach((c, i) => {
        const x = i % width;
        const y = Math.floor(i / width);
        const kept = same(old[i], c);
        if (done < 1 && old[i] && !kept) cell(x, y, size, old[i], 1 - done);
        cell(x, y, size, c, kept ? 1 : done);
      });
      outline(size, done);
      pen.globalAlpha = 1;
      if (done < 1) requestAnimationFrame(draw);
    }

    /** The edge around the matching cells, drawn last so no neighbour covers it. */
    function outline(size, light) {
      const match = (x, y) => x >= 0 && y >= 0 && x < width && y < height && cells[y * width + x].match;
      const wide = Math.max(2, size * 0.1);
      pen.globalAlpha = light;
      pen.fillStyle = style.getPropertyValue("--match");
      cells.forEach((c, i) => {
        if (!c.match) return;
        const x = i % width;
        const y = Math.floor(i / width);
        if (!match(x, y - 1)) pen.fillRect(x * size, y * size, size, wide);
        if (!match(x, y + 1)) pen.fillRect(x * size, (y + 1) * size - wide, size, wide);
        if (!match(x - 1, y)) pen.fillRect(x * size, y * size, wide, size);
        if (!match(x + 1, y)) pen.fillRect((x + 1) * size - wide, y * size, wide, size);
      });
    }

    const redraw = () => requestAnimationFrame(draw);
    new ResizeObserver(() => {
      canvas.width = Math.round(canvas.clientWidth * Math.min(2, devicePixelRatio || 1));
      canvas.height = Math.round((canvas.width * height) / width);
      redraw();
    }).observe(canvas);
    new MutationObserver(redraw).observe(document.body, { attributeFilter: ["data-md-color-scheme"] });

    return {
      show(next) {
        old = cells;
        cells = next;
        from = performance.now();
        redraw();
      },
      point(colour) {
        only = colour;
        redraw();
      },
    };
  }

  // ---- The controls ----

  /** One choice out of a few words, as a row of radio buttons. */
  function choices(label, names, chosen, pick) {
    const group = el("fieldset", "pp-choices");
    const name = `pp-${++ids}`;
    group.append(el("legend", "", label));
    names.forEach((text, i) => {
      const input = el("input");
      input.type = "radio";
      input.name = name;
      input.checked = i === chosen;
      input.addEventListener("change", () => pick(i));
      const item = el("label");
      item.append(input, el("span", "", text));
      group.append(item);
    });
    return group;
  }

  /** One number out of a list, as a slider. */
  function slider(label, values, chosen, pick) {
    const row = el("label", "pp-slider");
    const shown = el("output", "", values[chosen]);
    const input = el("input");
    input.type = "range";
    input.min = 0;
    input.max = values.length - 1;
    input.value = chosen;
    const say = () => input.setAttribute("aria-valuetext", values[input.value]);
    say();
    input.addEventListener("input", () => {
      shown.textContent = values[input.value];
      say();
      pick(Number(input.value));
    });
    row.append(el("span", "", label), input, shown);
    return row;
  }

  /** Blocks of a pattern wall: [what the canvas draws, the command's words, rows of the legend]. */
  function wall(found, kind, text, set, t) {
    const blocks = found.pattern.sets[set];
    const cells = [...kind.cells[text][set]];
    const names = cells.map((c) => (c === "." ? null : blocks[c]));
    return {
      cells: names.map((name) => ({ colour: name && COLOURS[name] })),
      line: [
        "/bp edit set ",
        ...text.split(/(\{\d\})/).map((part) => (/^\{\d\}$/.test(part) ? el("b", "", blocks[part[1]]) : part)),
        ` seed=${found.seed}`,
      ],
      counted: names.map((name) => name || t.before),
    };
  }

  /** The ground with the cells a mask matches. */
  function ground(found, kind, text) {
    const names = [...found.mask.ground].map((c) => found.mask.blocks[c]);
    const match = [...kind.cells[text]].map((c) => c === "1");
    return {
      cells: names.map((name, i) => ({ colour: COLOURS[name] || null, match: match[i] })),
      line: ["/bp edit replace ", el("b", "", text), " glowstone"],
      counted: names.filter((name, i) => match[i]),
    };
  }

  function mount(root, found, grammar) {
    const shared = TEXT[document.documentElement.lang === "en" ? "en" : "ko"];
    const t = shared[grammar];
    // data-kind on the page: a preview of that kind alone, beside the section that explains it
    const kinds = found[grammar].kinds.filter((k) => !root.dataset.kind || k.id === root.dataset.kind);
    const state = { kind: Math.max(0, kinds.findIndex((k) => k.id === "weight")), set: 0, options: {} };

    const canvas = el("canvas", "pp-wall");
    canvas.setAttribute("role", "img");
    const options = el("div", "pp-options");
    const about = el("p", "pp-about");
    const line = el("code", "pp-line");
    const copy = el("button", "pp-copy", shared.copy);
    copy.type = "button";
    const picked = el("p", "pp-picked");
    const legend = el("div", "pp-legend");
    legend.setAttribute("role", "list");
    const note = el("p", "pp-note");
    const command = el("div", "pp-command");
    command.append(line, copy);
    const side = el("div", "pp-side");
    const result = el("div", "pp-result");
    result.append(about, picked, legend);
    side.append(options, result);
    const main = el("div", "pp-main");
    main.append(canvas, side);
    root.replaceChildren(
      el("p", "pp-title", t.title),
      kinds.length > 1 ? choices(t.kind, kinds.map((k) => t.kinds[k.id]), state.kind, (i) => {
        state.kind = i;
        showOptions();
        show();
      }) : "",
      main,
      command,
      note,
    );
    const picture = createPicture(canvas, found.width, found.height);
    const isNumber = (values) => /^\d/.test(values[0]);

    /** Index chosen for an option; numbers start past the first so both directions are open. */
    const chosen = (kind, name) => (state.options[`${kind.id} ${name}`] ??= isNumber(kind.options[name]) ? 2 : 0);

    function showOptions() {
      const kind = kinds[state.kind];
      about.textContent = t.about[kind.id];
      note.textContent = t.note(kind.id === "spaced" || kind.id === "alternate" ? t.floor : t.wall);
      options.replaceChildren(
        ...Object.entries(kind.options).map(([name, values]) => {
          const label = t.options[`${kind.id} ${name}`] || t.options[name];
          const pick = (i) => {
            state.options[`${kind.id} ${name}`] = i;
            show();
          };
          return isNumber(values)
            ? slider(label, values, chosen(kind, name), pick)
            : choices(label, values.map((v) => t.values[v] || v), chosen(kind, name), pick);
        }),
      );
      if (t.sets) {
        options.append(
          choices(t.set, t.sets, state.set, (i) => {
            state.set = i;
            show();
          }),
        );
      }
    }

    function show() {
      const kind = kinds[state.kind];
      let text = kind.text;
      for (const name of Object.keys(kind.options)) text = text.replace(`{${name}}`, kind.options[name][chosen(kind, name)]);
      const shown = grammar === "mask" ? ground(found, kind, text) : wall(found, kind, text, state.set, t);

      picture.show(shown.cells);
      picture.point(null);
      line.replaceChildren(...shown.line);

      const all = shown.cells.length;
      picked.textContent = t.picked ? t.picked(shown.counted.length, all) : "";
      const count = {};
      for (const name of shown.counted) count[name] = (count[name] || 0) + 1;
      const rows = Object.entries(count).sort((a, b) => b[1] - a[1]);
      const amount = (n) => (t.picked ? String(n) : `${Math.round((n / all) * 100)}%`);
      canvas.setAttribute("aria-label", t.picture(rows.map(([name, n]) => `${name} ${amount(n)}`).join(", ") || t.none));
      legend.replaceChildren(
        ...rows.map(([name, n]) => {
          const colour = COLOURS[name];
          const item = el("div");
          item.setAttribute("role", "listitem");
          const swatch = el("i");
          if (colour) swatch.style.background = colour;
          item.append(swatch, el("span", "", name), el("small", "", amount(n)));
          item.addEventListener("pointerenter", () => colour && picture.point(colour));
          item.addEventListener("pointerleave", () => picture.point(null));
          return item;
        }),
      );
    }

    copy.addEventListener("click", async () => {
      await navigator.clipboard.writeText(line.textContent);
      copy.textContent = shared.copied;
      setTimeout(() => (copy.textContent = shared.copy), 1600);
    });

    showOptions();
    show();
  }

  // ---- Start ----

  function start() {
    document.querySelectorAll(".bp-preview:not([data-ready])").forEach(fill);
  }

  async function fill(root) {
    root.dataset.ready = "";
    try {
      data ||= fetch(DATA).then((r) => (r.ok ? r.json() : Promise.reject(new Error(r.status))));
      mount(root, await data, root.dataset.grammar);
    } catch (e) {
      data = null;
      root.hidden = true;
      console.warn("grammar preview:", e);
    }
  }

  if (window.document$) window.document$.subscribe(start);
  else if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", start);
  else start();
})();
