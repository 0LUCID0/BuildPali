// Faithful 60fps web port of BuildPali's ImGuiToolsetLauncher (real icons16 sprites, spring sibling parting, iOS drag jiggle, inline folder drawer, merge/promote gestures) paired with a live 1:1 /bp CLI mirror.
(function () {
  const DRAG_THRESHOLD_PX = 5;

  const TOOL_CATALOG = {
    "panel.sel.mode.box": { name: { ko: "상자 선택", en: "Box" }, icon: "marquee", cmd: "/bp selection pos1 ~-10 ~ ~-10\n/bp selection pos2 ~10 ~18 ~10", group: "select", hint: "/bp selection wand mode" },
    "panel.sel.mode.magic": { name: { ko: "마술봉 선택", en: "Magic" }, icon: "magic", cmd: "/bp selection connected 4096", group: "select", hint: "/bp selection connected" },
    "panel.sel.mode.free": { name: { ko: "자유 선택", en: "Free" }, icon: "freehand", cmd: "/bp selection sphere 12 at=aim", group: "select", hint: "/bp selection sphere" },
    "panel.sel.mode.lasso": { name: { ko: "올가미", en: "Lasso" }, icon: "lasso", cmd: "/bp selection lasso finish 60 80", group: "select", hint: "/bp selection lasso" },
    "panel.sel.mode.ruler": { name: { ko: "거리 자", en: "Ruler" }, icon: "ruler", cmd: "/bp selection info", group: "select", hint: "/bp selection info" },

    "brush:paint": { name: { ko: "칠하기", en: "Paint" }, icon: "roller", cmd: "/bp tool brush paint stone_bricks 6", group: "brush", hint: "/bp tool brush paint" },
    "brush:replace": { name: { ko: "치환 브러시", en: "Replace" }, icon: "roller_swap", cmd: "/bp tool bind replace", group: "brush", hint: "/bp tool bind replace" },
    "brush:smooth": { name: { ko: "부드럽게", en: "Smooth" }, icon: "wave_smooth", cmd: "/bp near sculpt smooth 14 2.0 smooth stone at=aim", group: "sculpt", mode: "smooth", hint: "/bp tool brush smooth" },
    "brush:raise": { name: { ko: "올리기", en: "Raise" }, icon: "raise", cmd: "/bp near sculpt raise 16 9.0 cosine stone at=aim", group: "sculpt", mode: "raise", hint: "/bp tool brush raise" },
    "brush:lower": { name: { ko: "내리기", en: "Lower" }, icon: "lower", cmd: "/bp near sculpt lower 14 6.0 cosine stone at=aim", group: "sculpt", mode: "lower", hint: "/bp tool brush lower" },
    "brush:flatten": { name: { ko: "평탄화", en: "Flatten" }, icon: "flatten", cmd: "/bp near sculpt flatten 14 4.0 linear stone at=aim", group: "sculpt", mode: "flatten", hint: "/bp tool brush flatten" },
    "brush:erode": { name: { ko: "침식", en: "Erode" }, icon: "erosion", cmd: "/bp near erode 10 at=aim", group: "sculpt", mode: "inflate", hint: "/bp tool brush erode" },
    "brush:noise": { name: { ko: "노이즈", en: "Noise" }, icon: "terrain_noise", cmd: "/bp tool brush noise stone,andesite 8", group: "brush", hint: "/bp tool brush noise" },
    "brush:heightmap": { name: { ko: "높이맵", en: "Heightmap" }, icon: "heightmap", cmd: "/bp tool brush heightmap 16", group: "brush", hint: "/bp tool brush heightmap" },
    "brush:surface": { name: { ko: "표면 칠", en: "Surface" }, icon: "surface", cmd: "/bp tool brush surface grass_block 10", group: "brush", hint: "/bp tool brush surface" },
    "brush:scatter": { name: { ko: "흩뿌리기", en: "Scatter" }, icon: "scatter", cmd: "/bp near scatter moss_block 10 0.25 at=aim", group: "brush", hint: "/bp tool brush scatter" },
    "brush:splatter": { name: { ko: "튀기기", en: "Splatter" }, icon: "splatter", cmd: "/bp near splatter cobblestone 8 0.2 at=aim", group: "brush", hint: "/bp tool brush splatter" },

    "shape:sphere": { name: { ko: "구", en: "Sphere" }, icon: "sphere", cmd: "/bp generate sphere glass 12 -h", group: "shape", shape: "sphere", hint: "/bp generate sphere" },
    "shape:dome": { name: { ko: "돔", en: "Dome" }, icon: "dome", cmd: "/bp generate dome light_blue_stained_glass 10 -h", group: "shape", shape: "dome", hint: "/bp generate dome" },
    "shape:cylinder": { name: { ko: "원기둥", en: "Cylinder" }, icon: "cylinder", cmd: "/bp generate cylinder quartz_pillar 4 14", group: "shape", shape: "cylinder", hint: "/bp generate cylinder" },
    "shape:cuboid": { name: { ko: "직육면체", en: "Cuboid" }, icon: "cube", cmd: "/bp generate cuboid oak_planks 10 8 12 -h", group: "shape", shape: "cuboid", hint: "/bp generate cuboid" },
    "shape:torus": { name: { ko: "토러스", en: "Torus" }, icon: "torus", cmd: "/bp generate torus quartz_block 12 2 dir=south", group: "shape", shape: "torus", hint: "/bp generate torus" },

    "panel.line.mode.line": { name: { ko: "직선", en: "Line" }, icon: "line", cmd: "/bp edit line stone_bricks 1", group: "edit", hint: "/bp edit line" },
    "panel.line.mode.path": { name: { ko: "곡선 경로", en: "Path" }, icon: "path", cmd: "/bp generate path line stone_bricks 0.5 2", group: "edit", hint: "/bp tool brush spline" },
    "panel.line.mode.slope": { name: { ko: "비탈", en: "Slope" }, icon: "wedge", cmd: "/bp generate slope 5 smooth=true", group: "edit", hint: "/bp generate slope" },
    "panel.line.mode.catenary": { name: { ko: "현수선", en: "Catenary" }, icon: "catenary", cmd: "/bp tool brush catenary oak_fence 0.35 1", group: "edit", hint: "/bp tool brush catenary" },
    "panel.line.mode.gradient": { name: { ko: "그라디언트", en: "Gradient" }, icon: "gradient", cmd: "/bp edit set #gradient[dither=blue](deepslate_tiles,stone_bricks,calcite)", group: "edit", hint: "/bp edit set" },
    "panel.line.mode.sweep": { name: { ko: "스윕", en: "Sweep" }, icon: "sweep", cmd: "/bp tool brush sweep stone_bricks 2", group: "edit", hint: "/bp tool brush sweep" },

    "quick.tool.biome": { name: { ko: "바이옴", en: "Biome" }, icon: "biome", cmd: "/bp near biome cherry_grove 20 at=aim", group: "brush", hint: "/bp near biome" },
    "panel.world.mode.clent": { name: { ko: "식생 꾸미기", en: "Dress" }, icon: "flower", cmd: "/bp near dress decorations 22 at=aim", group: "brush", hint: "/bp near dress" },
    "quick.tool.text": { name: { ko: "3D 글자", en: "Text" }, icon: "text", cmd: '/bp generate text "BUILDPALI" quartz_block 12', group: "edit", hint: "/bp generate text" },
    "quick.tool.feature": { name: { ko: "나무", en: "Tree" }, icon: "tree", cmd: "/bp generate tree cherry", group: "edit", hint: "/bp generate tree" },
    "quick.tool.structure": { name: { ko: "구조물", en: "Structure" }, icon: "house", cmd: "/bp generate structure village_plains", group: "edit", hint: "/bp generate structure" },
    "quick.tool.maze": { name: { ko: "미로", en: "Maze" }, icon: "maze", cmd: "/bp generate maze stone_bricks 25 25 3 1 shape=circle seed=42", group: "maze", hint: "/bp edit maze" },
    "section.operations": { name: { ko: "채우기/치환", en: "Fill/Replace" }, icon: "fill", cmd: "/bp edit replace dirt grass_block", group: "edit", hint: "/bp edit replace" },
    "section.mask": { name: { ko: "전역 마스크", en: "Mask" }, icon: "mask", cmd: "/bp mask set !air&surface()", group: "edit", hint: "/bp mask set" },
  };

  function defaultEntries() {
    return [
      { id: "panel.sel.mode.box", kind: "TOOL", items: ["panel.sel.mode.box"] },
      { id: "panel.sel.mode.magic", kind: "TOOL", items: ["panel.sel.mode.magic"] },
      { id: "folder:select", kind: "FOLDER", label: { ko: "선택", en: "Select" }, items: ["panel.sel.mode.free", "panel.sel.mode.lasso", "panel.sel.mode.ruler"] },
      { id: "brush:paint", kind: "TOOL", items: ["brush:paint"] },
      { id: "brush:replace", kind: "TOOL", items: ["brush:replace"] },
      { id: "folder:sculpt", kind: "FOLDER", label: { ko: "조각", en: "Sculpt" }, items: ["brush:smooth", "brush:raise", "brush:lower", "brush:flatten", "brush:erode"] },
      { id: "folder:terrain", kind: "FOLDER", label: { ko: "지형", en: "Terrain" }, items: ["brush:noise", "brush:heightmap", "brush:surface"] },
      { id: "folder:scatter", kind: "FOLDER", label: { ko: "흩뿌리기", en: "Scatter" }, items: ["brush:scatter", "brush:splatter"] },
      { id: "folder:shape", kind: "FOLDER", label: { ko: "도형", en: "Shape" }, items: ["shape:sphere", "shape:dome", "shape:cylinder", "shape:cuboid", "shape:torus"] },
      { id: "folder:line", kind: "FOLDER", label: { ko: "선/곡선", en: "Line" }, items: ["panel.line.mode.line", "panel.line.mode.path", "panel.line.mode.slope", "panel.line.mode.catenary", "panel.line.mode.gradient", "panel.line.mode.sweep"] },
      { id: "folder:biome", kind: "FOLDER", label: { ko: "바이옴", en: "Biome" }, items: ["quick.tool.biome", "panel.world.mode.clent"] },
      { id: "quick.tool.text", kind: "TOOL", items: ["quick.tool.text"] },
      { id: "quick.tool.feature", kind: "TOOL", items: ["quick.tool.feature"] },
      { id: "quick.tool.structure", kind: "TOOL", items: ["quick.tool.structure"] },
      { id: "quick.tool.maze", kind: "TOOL", items: ["quick.tool.maze"] },
      { id: "folder:edit_ops", kind: "FOLDER", label: { ko: "편집", en: "Edit" }, items: ["section.operations", "section.mask"] },
    ];
  }

  const COPY = {
    ko: {
      dockTitle: "Tools Workspace",
      foldDock: "좌측 도크 접기",
      unfoldDock: "좌측 도크 펼치기",
      resetLayout: "배치 초기화",
      densityTitles: ["아이콘 격자 (ICONS)", "이름 표시 (LABELS)", "명령어 힌트 표시 (COMMANDS)"],
      accToggle: "도구 격자 접기/펼치기",
      ungroup: "폴더 풀기",
      closeFolder: "폴더 닫기",
      folderHint: "클릭해 서랍 열기 · 드래그로 이동/합치기",
      gestureIdle: "도구 타일을 끌어 자리 바꾸기 · 도구 위에 겹쳐 폴더 생성 · 폴더 클릭해 서랍 열기 · 서랍 밖으로 꺼내기",
      gestureReorder: "자리 바꾸기 — 인접 타일이 자동으로 비켜납니다",
      gestureMerge: "폴더 생성 — 놓으면 두 도구가 새 폴더로 합쳐집니다",
      gestureDock: "폴더에 넣기 — 놓으면 이 폴더 안으로 들어갑니다",
      gesturePromote: "최상단으로 꺼내기 — 놓으면 폴더 밖으로 승격됩니다",
      gestureInFolder: "폴더 내부 순서 바꾸기",
      customFolder: "사용자 폴더",
      toolOptions: "Tool Options",
      more: "고급",
      cliBadge: "실시간 1:1 대응 /bp 명령어",
      copy: "명령어 복사",
      copied: "복사됨",
      statusLabel: "하단 상태바",
      size: "크기 (W × D)",
      levels: "층 수 (Levels)",
      corridor: "통로 너비",
      wallThick: "벽 두께",
      wallHeight: "벽 높이",
      loops: "순환 비율 (Loops)",
      seed: "시드",
      seedAuto: "자동",
      newSeed: "무작위 시드",
      clearSeed: "시드 지우기",
      symmetry: "X축 대칭",
      radius: "반경 (Radius)",
      strength: "세기 (Strength)",
      hollow: "속 비우기 (-h)",
      aim: "시선 기준 (at=aim)",
      maskAir: "!air 마스크",
      shape: "모양",
      falloff: "감쇠 곡선",
      material: "재질",
      presetsLabel: "역방향 프리셋 (CLI → GUI)",
      mazePresets: [
        { label: "원형 25×25 미로", patch: { shape: "circle", size: 25, levels: 1, corridor: 3, wallThick: 1, wallHeight: 4, loops: 0.15, seed: 42, symX: false } },
        { label: "3층 사각 미로", patch: { shape: "rect", size: 21, levels: 3, corridor: 2, wallThick: 1, wallHeight: 4, loops: 0.25, seed: 77, symX: false } },
        { label: "반원 대칭 미로", patch: { shape: "half", size: 23, levels: 1, corridor: 3, wallThick: 1, wallHeight: 3, loops: 0.1, seed: 108, symX: true } },
      ],
      sculptPresets: [
        { label: "완만한 언덕", patch: { radius: 16, strength: 9, falloff: "cosine", aim: true, maskAir: false, symX: false } },
        { label: "대칭 능선 다듬기", patch: { radius: 14, strength: 3, falloff: "smooth", aim: true, maskAir: true, symX: true } },
      ],
      shapePresets: [
        { label: "속 빈 유리 돔 (r=12)", patch: { radius: 12, height: 12, hollow: true, material: "light_blue_stained_glass" } },
        { label: "석영 기둥 (r=4, h=16)", patch: { radius: 4, height: 16, hollow: false, material: "quartz_pillar" } },
      ],
    },
    en: {
      dockTitle: "Tools Workspace",
      foldDock: "Collapse Left Dock",
      unfoldDock: "Expand Left Dock",
      resetLayout: "Reset layout",
      densityTitles: ["Icon Grid (ICONS)", "Labeled Grid (LABELS)", "Commands List (COMMANDS)"],
      accToggle: "Expand/Collapse tool grid",
      ungroup: "Ungroup folder",
      closeFolder: "Close folder",
      folderHint: "Click to open drawer · Drag to reorder or merge",
      gestureIdle: "Drag tiles to reorder with sibling parting · Drop onto a tool to merge into a folder · Click a folder to open its drawer · Drag out to promote",
      gestureReorder: "Reorder — sibling tiles part smoothly",
      gestureMerge: "Merge — release to group both tools into a new folder",
      gestureDock: "Dock — release to add into this folder",
      gesturePromote: "Promote — release to pull out to the top grid",
      gestureInFolder: "Reorder inside folder drawer",
      customFolder: "Folder",
      toolOptions: "Tool Options",
      more: "More",
      cliBadge: "Live 1:1 Canonical /bp Command",
      copy: "Copy command",
      copied: "Copied",
      statusLabel: "Status bar",
      size: "Size (W × D)",
      levels: "Levels",
      corridor: "Corridor Width",
      wallThick: "Wall thickness",
      wallHeight: "Wall height",
      loops: "Loops ratio",
      seed: "Seed",
      seedAuto: "Auto",
      newSeed: "Random seed",
      clearSeed: "Clear seed",
      symmetry: "X Symmetry",
      radius: "Radius",
      strength: "Strength",
      hollow: "Hollow (-h)",
      aim: "Crosshair (at=aim)",
      maskAir: "!air mask",
      shape: "Shape",
      falloff: "Falloff",
      material: "Material",
      presetsLabel: "Reverse presets (CLI → GUI)",
      mazePresets: [
        { label: "25×25 Round Maze", patch: { shape: "circle", size: 25, levels: 1, corridor: 3, wallThick: 1, wallHeight: 4, loops: 0.15, seed: 42, symX: false } },
        { label: "3-Level Square Maze", patch: { shape: "rect", size: 21, levels: 3, corridor: 2, wallThick: 1, wallHeight: 4, loops: 0.25, seed: 77, symX: false } },
        { label: "Mirrored Half Maze", patch: { shape: "half", size: 23, levels: 1, corridor: 3, wallThick: 1, wallHeight: 3, loops: 0.1, seed: 108, symX: true } },
      ],
      sculptPresets: [
        { label: "Smooth Hill", patch: { radius: 16, strength: 9, falloff: "cosine", aim: true, maskAir: false, symX: false } },
        { label: "Mirrored Smooth", patch: { radius: 14, strength: 3, falloff: "smooth", aim: true, maskAir: true, symX: true } },
      ],
      shapePresets: [
        { label: "Hollow Glass Dome (r=12)", patch: { radius: 12, height: 12, hollow: true, material: "light_blue_stained_glass" } },
        { label: "Quartz Pillar (r=4, h=16)", patch: { radius: 4, height: 16, hollow: false, material: "quartz_pillar" } },
      ],
    },
  };

  function resolveIconBase() {
    const logo = document.querySelector(".md-header__button.md-logo img");
    if (logo && logo.getAttribute("src")) {
      const abs = new URL(logo.getAttribute("src"), window.location.href).href;
      return abs.replace(/logo\.svg(\?.*)?$/i, "icons16/");
    }
    return "/BuildPali/assets/icons16/";
  }

  function escHtml(s) {
    return String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  }

  function animAlpha(speed, dt) {
    return 1 - Math.exp(-speed * dt);
  }

  function contains(r, x, y) {
    return x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3];
  }

  function containsCenter(r, x, y, ratio) {
    const mx = r[2] * (1 - ratio) * 0.5;
    const my = r[3] * (1 - ratio) * 0.5;
    return x >= r[0] + mx && x <= r[0] + r[2] - mx && y >= r[1] + my && y <= r[1] + r[3] - my;
  }

  function tok(key, text, activeKey) {
    const cls = key && key === activeKey ? "bp-pg-tok is-active" : "bp-pg-tok";
    return `<span class="${cls}">${escHtml(text)}</span>`;
  }

  function iconSpan(iconBase, name, sizePx) {
    const url = `${iconBase}${name}.png`;
    const sz = sizePx || 18;
    return `<span class="bp-px-icon" style="width:${sz}px;height:${sz}px;--bp-ic:url('${url}')" aria-hidden="true"></span>`;
  }

  function mountPlayground(host) {
    if (host.dataset.bpMounted) return;
    host.dataset.bpMounted = "1";

    const lang = host.dataset.lang === "en" ? "en" : "ko";
    const t = COPY[lang];
    const iconBase = resolveIconBase();
    const uid = Math.random().toString(36).slice(2, 7);

    let entries = defaultEntries();
    let lastUsedInFolder = { "folder:sculpt": "brush:raise", "folder:shape": "shape:dome", "folder:edit_ops": "section.mask" };
    let recentTools = ["quick.tool.maze", "brush:raise", "panel.sel.mode.box", "shape:dome"];
    let activeToolId = "quick.tool.maze";
    let customFolderSeq = 1;

    // Exact ImGuiToolsetLauncher animation state
    let dockFolded = false;
    let expanded = true;
    let accordionProgress = 1;
    let density = 0; // 0 = ICONS, 1 = LABELS, 2 = COMMANDS
    let openFolderId = null;
    let targetFolderOpen = false;
    let folderOpenProgress = 0;
    let jiggleTime = 0;

    const animRects = new Map();
    const childAnimRects = new Map();
    const tileScales = new Map();

    // Pointer / drag state
    let pointerInCanvas = false;
    let pointerX = 0;
    let pointerY = 0;
    let clientX = 0;
    let clientY = 0;
    let draggingId = null;
    let draggingKind = null;
    let dragSourceFolderId = null;
    let dragThresholdCrossed = false;
    let pressClientX = 0;
    let pressClientY = 0;
    let grabOffX = 0;
    let grabOffY = 0;
    let dragW = 36;
    let dragH = 36;

    // Current drop state
    let dropMode = "NONE";
    let dropTargetId = null;
    let dropInsertIdx = 0;

    // Live Tool Options state (1:1 CLI mirror)
    let moreOpen = false;
    let activeTokKey = "";
    let tokTimer = null;
    const optState = {
      maze: { shape: "circle", size: 25, levels: 1, corridor: 3, wallThick: 1, wallHeight: 4, loops: 0.15, seed: "42", symX: false },
      sculpt: { radius: 16, strength: 9, falloff: "cosine", aim: true, maskAir: false, symX: false },
      shape: { radius: 10, height: 14, hollow: true, material: "light_blue_stained_glass" },
      brush: { radius: 8, symX: false, material: "stone_bricks" },
    };

    function findEntry(id) {
      return entries.find((e) => e.id === id) || null;
    }

    function preferredChild(folder) {
      const last = lastUsedInFolder[folder.id];
      if (last && folder.items.includes(last)) return last;
      return folder.items[0];
    }

    function isFolderActive(folder) {
      return folder.items.includes(activeToolId);
    }

    function recordRecent(toolId) {
      recentTools = [toolId, ...recentTools.filter((x) => x !== toolId)].slice(0, 4);
    }

    function folderLabel(entry) {
      if (typeof entry.label === "string") return entry.label;
      return entry.label ? entry.label[lang] : t.customFolder;
    }

    function toolName(id) {
      const item = TOOL_CATALOG[id];
      return item ? item.name[lang] : id;
    }

    function buildCommand(activeKey) {
      const item = TOOL_CATALOG[activeToolId] || TOOL_CATALOG["quick.tool.maze"];
      const g = item.group;
      const lines = [];
      const plain = [];
      let status = `${toolName(activeToolId)}`;

      if (g === "maze") {
        const s = optState.maze;
        const toks = [
          tok("cmd", "/bp generate maze", activeKey),
          tok("mat", "stone_bricks", activeKey),
          tok("size", `${s.size} ${s.size}`, activeKey),
          tok("corridor", String(s.corridor), activeKey),
          tok("wallThick", String(s.wallThick), activeKey),
        ];
        const p = [`/bp generate maze stone_bricks ${s.size} ${s.size} ${s.corridor} ${s.wallThick}`];
        if (s.shape !== "rect") { toks.push(tok("shape", `shape=${s.shape}`, activeKey)); p.push(`shape=${s.shape}`); }
        if (s.levels > 1) { toks.push(tok("levels", `levels=${s.levels}`, activeKey)); p.push(`levels=${s.levels}`); }
        if (s.wallHeight !== 4) { toks.push(tok("wallHeight", `height=${s.wallHeight}`, activeKey)); p.push(`height=${s.wallHeight}`); }
        if (s.loops > 0) { toks.push(tok("loops", `loops=${s.loops.toFixed(2)}`, activeKey)); p.push(`loops=${s.loops.toFixed(2)}`); }
        if (s.seed && /^-?\d{1,18}$/.test(String(s.seed).trim())) {
          toks.push(tok("seed", `seed=${String(s.seed).trim()}`, activeKey));
          p.push(`seed=${String(s.seed).trim()}`);
        }
        lines.push(toks.join(" ")); plain.push(p.join(" "));
        if (s.symX) { lines.push(tok("symX", "/bp tool symmetry x", activeKey)); plain.push("/bp tool symmetry x"); }
        status = `Generate > Maze · ${s.size}×${s.size} · ${s.symX ? "/bp tool symmetry x" : "/bp tool symmetry off"}`;
      } else if (g === "sculpt") {
        const s = optState.sculpt;
        const mode = item.mode || "raise";
        const toks = [
          tok("cmd", "/bp near sculpt", activeKey),
          tok("tool", mode, activeKey),
          tok("radius", String(s.radius), activeKey),
          tok("strength", `${s.strength}.0`, activeKey),
          tok("falloff", s.falloff, activeKey),
          tok("mat", "stone", activeKey),
        ];
        const p = [`/bp near sculpt ${mode} ${s.radius} ${s.strength}.0 ${s.falloff} stone`];
        if (s.aim) { toks.push(tok("aim", "at=aim", activeKey)); p.push("at=aim"); }
        if (s.maskAir) { toks.push(tok("maskAir", "mask=!air", activeKey)); p.push("mask=!air"); }
        lines.push(toks.join(" ")); plain.push(p.join(" "));
        if (s.symX) { lines.push(tok("symX", "/bp tool symmetry x", activeKey)); plain.push("/bp tool symmetry x"); }
        status = `Sculpt > ${item.name.en} > ${s.radius} · ${s.symX ? "/bp tool symmetry x" : "/bp tool symmetry off"}`;
      } else if (g === "shape") {
        const s = optState.shape;
        const sh = item.shape || "sphere";
        const toks = [tok("cmd", `/bp generate ${sh}`, activeKey), tok("material", s.material, activeKey)];
        const p = [`/bp generate ${sh} ${s.material}`];
        if (sh === "cylinder") {
          toks.push(tok("radius", String(s.radius), activeKey), tok("height", String(s.height), activeKey));
          p.push(`${s.radius} ${s.height}`);
        } else if (sh === "cuboid") {
          toks.push(tok("radius", `${s.radius} ${s.height} ${s.radius}`, activeKey));
          p.push(`${s.radius} ${s.height} ${s.radius}`);
        } else if (sh === "torus") {
          toks.push(tok("radius", `${s.radius} 2`, activeKey));
          p.push(`${s.radius} 2`);
        } else {
          toks.push(tok("radius", String(s.radius), activeKey));
          p.push(String(s.radius));
        }
        if (s.hollow) { toks.push(tok("hollow", "-h", activeKey)); p.push("-h"); }
        lines.push(toks.join(" ")); plain.push(p.join(" "));
        status = `Shape > ${item.name.en} · r=${s.radius}${s.hollow ? " · hollow" : ""}`;
      } else if (g === "brush") {
        const s = optState.brush;
        lines.push(`${tok("cmd", item.hint, activeKey)} ${tok("material", s.material, activeKey)} ${tok("radius", String(s.radius), activeKey)}`);
        plain.push(`${item.hint} ${s.material} ${s.radius}`);
        if (s.symX) { lines.push(tok("symX", "/bp tool symmetry x", activeKey)); plain.push("/bp tool symmetry x"); }
        status = `Tool > ${item.name.en} · r=${s.radius}`;
      } else {
        item.cmd.split("\n").forEach((ln) => {
          lines.push(tok("cmd", ln, activeKey));
          plain.push(ln);
        });
        status = `${item.name.en} · ${item.hint}`;
      }

      return { html: lines.join("\n"), plain: plain.join("\n"), status };
    }

    // Build static shell DOM once; canvas tiles are rendered smoothly at 60fps
    host.innerHTML = `
      <div class="bp-pg-shell">
        <div class="bp-pg-dock-wrap">
          <div class="bp-pg-rail">
            <button type="button" class="bp-pg-rail-btn" data-action="fold" title="${escHtml(t.foldDock)}" aria-expanded="true">«</button>
            <button type="button" class="bp-pg-rail-btn is-active" data-action="focus-tools" title="Tools">${iconSpan(iconBase, "tools", 15)}</button>
            <button type="button" class="bp-pg-rail-btn" data-action="reset" title="${escHtml(t.resetLayout)}">${iconSpan(iconBase, "refresh", 14)}</button>
          </div>
          <aside class="bp-pg-dock">
            <div class="bp-pg-dock-head">
              <span>${escHtml(t.dockTitle)}</span>
              <button type="button" class="bp-pg-dock-close" data-action="fold" aria-label="${escHtml(t.foldDock)}">«</button>
            </div>
            <div class="bp-pg-strip">
              <div class="bp-pg-recent"></div>
              <div class="bp-pg-strip-actions">
                <button type="button" class="bp-pg-strip-btn" data-action="density" title="${escHtml(t.densityTitles[0])}">${iconSpan(iconBase, "grid", 14)}</button>
                <button type="button" class="bp-pg-strip-btn is-active" data-action="accordion" title="${escHtml(t.accToggle)}" aria-expanded="true">${iconSpan(iconBase, "arrow_up", 14)}</button>
              </div>
            </div>
            <div class="bp-pg-canvas-clip">
              <div class="bp-pg-canvas" role="region" aria-label="BuildPali Toolset Launcher">
                <div class="bp-pg-placeholder" hidden></div>
                <div class="bp-pg-top-layer"></div>
                <div class="bp-pg-drawer" hidden>
                  <div class="bp-pg-drawer-caret"></div>
                  <div class="bp-pg-drawer-head">
                    <span class="bp-pg-drawer-title"></span>
                    <div class="bp-pg-drawer-btns">
                      <button type="button" class="bp-pg-drawer-btn" data-action="ungroup" title="${escHtml(t.ungroup)}">${iconSpan(iconBase, "disconnect", 12)}</button>
                      <button type="button" class="bp-pg-drawer-btn" data-action="close-folder" title="${escHtml(t.closeFolder)}">${iconSpan(iconBase, "close", 12)}</button>
                    </div>
                  </div>
                  <div class="bp-pg-drawer-placeholder" hidden></div>
                  <div class="bp-pg-drawer-layer"></div>
                </div>
                <div class="bp-pg-floating" hidden></div>
                <div class="bp-pg-tooltip" hidden></div>
              </div>
            </div>
            <div class="bp-pg-options"></div>
          </aside>
        </div>

        <div class="bp-pg-cli">
          <div class="bp-pg-cli-head">
            <span class="bp-sym-badge bp-sym-badge--cli">${escHtml(t.cliBadge)}</span>
            <button type="button" class="bp-pg-copy" data-action="copy">${escHtml(t.copy)}</button>
          </div>
          <p class="bp-pg-gesture-bar">${escHtml(t.gestureIdle)}</p>
          <pre class="bp-pg-code"><code></code></pre>
          <div class="bp-pg-presets-wrap"></div>
          <div class="bp-pg-statusbar">
            <span class="bp-pg-status-dot" aria-hidden="true"></span>
            <span class="bp-pg-status-label">${escHtml(t.statusLabel)}:</span>
            <code></code>
          </div>
        </div>
      </div>`;

    const shellEl = host.querySelector(".bp-pg-shell");
    const dockEl = host.querySelector(".bp-pg-dock");
    const recentEl = host.querySelector(".bp-pg-recent");
    const densityBtn = host.querySelector('[data-action="density"]');
    const accBtn = host.querySelector('[data-action="accordion"]');
    const canvasClip = host.querySelector(".bp-pg-canvas-clip");
    const canvasEl = host.querySelector(".bp-pg-canvas");
    const placeholderEl = host.querySelector(".bp-pg-placeholder");
    const topLayer = host.querySelector(".bp-pg-top-layer");
    const drawerEl = host.querySelector(".bp-pg-drawer");
    const drawerCaret = host.querySelector(".bp-pg-drawer-caret");
    const drawerTitle = host.querySelector(".bp-pg-drawer-title");
    const drawerPlaceholder = host.querySelector(".bp-pg-drawer-placeholder");
    const drawerLayer = host.querySelector(".bp-pg-drawer-layer");
    const floatingEl = host.querySelector(".bp-pg-floating");
    const tooltipEl = host.querySelector(".bp-pg-tooltip");
    const optionsEl = host.querySelector(".bp-pg-options");
    const gestureBar = host.querySelector(".bp-pg-gesture-bar");
    const codeEl = host.querySelector(".bp-pg-code code");
    const presetsWrap = host.querySelector(".bp-pg-presets-wrap");
    const statusCode = host.querySelector(".bp-pg-statusbar code");

    const topNodes = new Map();
    const childNodes = new Map();

    function ensureTileNode(map, parent, key) {
      let el = map.get(key);
      if (!el) {
        el = document.createElement("div");
        el.className = "bp-pg-tile";
        el.tabIndex = 0;
        el.setAttribute("role", "button");
        parent.appendChild(el);
        map.set(key, el);
      }
      return el;
    }

    function renderRecentStrip() {
      recentEl.innerHTML = recentTools
        .map((id) => {
          const item = TOOL_CATALOG[id];
          if (!item) return "";
          const active = id === activeToolId ? " is-active" : "";
          return `<button type="button" class="bp-pg-recent-btn${active}" data-recent="${escHtml(id)}" title="${escHtml(item.name[lang])} · ${escHtml(item.hint)}">${iconSpan(iconBase, item.icon, 15)}</button>`;
        })
        .join("");
    }

    function syncSliders() {
      optionsEl.querySelectorAll('input[type="range"]').forEach((sl) => {
        sl.style.setProperty("--attr-min", sl.min || "0");
        sl.style.setProperty("--attr-max", sl.max || "100");
        sl.style.setProperty("--control-value", sl.value);
      });
    }

    function renderCliOutput(highlightKey) {
      activeTokKey = highlightKey || "";
      const cmd = buildCommand(activeTokKey);
      codeEl.innerHTML = cmd.html;
      statusCode.textContent = cmd.status;
      clearTimeout(tokTimer);
      if (highlightKey) {
        tokTimer = setTimeout(() => {
          activeTokKey = "";
          codeEl.innerHTML = buildCommand("").html;
        }, 850);
      }
    }

    function renderOptionsAndPresets() {
      const item = TOOL_CATALOG[activeToolId] || TOOL_CATALOG["quick.tool.maze"];
      const g = item.group;

      const slider = (field, label, val, min, max, step) => `
        <div class="bp-pg-field">
          <div class="bp-pg-field-row">
            <label for="bp-sl-${field}-${uid}">${escHtml(label)}</label>
            <output class="bp-pg-val">${escHtml(val)}</output>
          </div>
          <input id="bp-sl-${field}-${uid}" type="range" data-group="${g}" data-field="${field}" min="${min}" max="${max}" step="${step}" value="${val}" />
        </div>`;

      const pills = (field, label, vals, cur) => `
        <div class="bp-pg-field">
          <span class="bp-pg-label">${escHtml(label)}</span>
          <div class="bp-pg-pills">${vals
            .map((v) => `<button type="button" class="bp-pg-pill${v.v === cur ? " is-active" : ""}" data-group="${g}" data-pill="${field}" data-val="${escHtml(v.v)}">${escHtml(v.l)}</button>`)
            .join("")}</div>
        </div>`;

      const toggle = (field, label, checked) => `
        <label class="bp-pg-toggle">
          <span>${escHtml(label)}</span>
          <input type="checkbox" switch data-group="${g}" data-toggle="${field}" ${checked ? "checked" : ""} />
        </label>`;

      let core = "";
      let adv = "";
      let presets = [];

      if (g === "maze") {
        const s = optState.maze;
        core =
          pills("shape", t.shape, [{ v: "rect", l: "Square" }, { v: "circle", l: "Round" }, { v: "half", l: "Half" }, { v: "quarter", l: "Quarter" }], s.shape) +
          slider("size", t.size, s.size, 9, 45, 2) +
          slider("levels", t.levels, s.levels, 1, 5, 1);
        adv =
          slider("corridor", t.corridor, s.corridor, 1, 6, 1) +
          slider("wallThick", t.wallThick, s.wallThick, 1, 3, 1) +
          slider("wallHeight", t.wallHeight, s.wallHeight, 2, 10, 1) +
          slider("loops", t.loops, s.loops, 0, 0.6, 0.05) +
          `<div class="bp-pg-seed-row">
             <label class="bp-pg-label" for="bp-seed-${uid}">${escHtml(t.seed)}</label>
             <div class="bp-pg-seed-ctrls">
               <input id="bp-seed-${uid}" class="bp-pg-seed-input" type="text" inputmode="numeric" data-seed-input="maze" value="${escHtml(s.seed || "")}" placeholder="${escHtml(t.seedAuto)}" />
               <button type="button" class="bp-pg-seed-icon" data-action="seed" title="${escHtml(t.newSeed)}">${iconSpan(iconBase, "refresh", 13)}</button>
               <button type="button" class="bp-pg-seed-icon" data-action="seed-clear" title="${escHtml(t.clearSeed)}" ${!s.seed ? "disabled" : ""}>${iconSpan(iconBase, "close", 13)}</button>
             </div>
           </div>` +
          toggle("symX", t.symmetry, s.symX);
        presets = t.mazePresets;
      } else if (g === "sculpt") {
        const s = optState.sculpt;
        core =
          slider("radius", t.radius, s.radius, 3, 32, 1) +
          slider("strength", t.strength, s.strength, 1, 15, 1);
        adv =
          pills("falloff", t.falloff, [{ v: "cosine", l: "Cosine" }, { v: "linear", l: "Linear" }, { v: "smooth", l: "Smooth" }], s.falloff) +
          toggle("aim", t.aim, s.aim) +
          toggle("maskAir", t.maskAir, s.maskAir) +
          toggle("symX", t.symmetry, s.symX);
        presets = t.sculptPresets;
      } else if (g === "shape") {
        const s = optState.shape;
        core =
          slider("radius", t.radius, s.radius, 2, 24, 1) +
          toggle("hollow", t.hollow, s.hollow);
        adv =
          slider("height", t.height, s.height, 4, 32, 1) +
          pills("material", t.material, [
            { v: "light_blue_stained_glass", l: "glass" },
            { v: "quartz_pillar", l: "quartz" },
            { v: "stone_bricks", l: "bricks" },
          ], s.material);
        presets = t.shapePresets;
      } else if (g === "brush") {
        const s = optState.brush;
        core = slider("radius", t.radius, s.radius, 2, 24, 1);
        adv =
          toggle("symX", t.symmetry, s.symX) +
          pills("material", t.material, [{ v: "stone_bricks", l: "bricks" }, { v: "grass_block", l: "grass" }, { v: "moss_block", l: "moss" }], s.material);
      } else {
        core = `<p class="bp-pg-opt-note">${escHtml(item.hint)}</p>`;
      }

      const hasAdv = adv.length > 0;
      optionsEl.innerHTML = `
        <div class="bp-pg-opt-head">
          <span class="bp-pg-opt-active">${iconSpan(iconBase, item.icon, 14)} <strong>${escHtml(item.name[lang])}</strong></span>
          ${hasAdv ? `<button type="button" class="bp-pg-more-btn" data-action="more" aria-expanded="${moreOpen}"><span class="bp-pg-caret${moreOpen ? " is-open" : ""}" aria-hidden="true">▸</span> ${escHtml(t.more)}</button>` : ""}
        </div>
        <div class="bp-pg-core">${core}</div>
        ${hasAdv ? `<div class="bp-pg-adv${moreOpen ? " is-open" : ""}" ${moreOpen ? "" : 'aria-hidden="true"'}><div class="bp-pg-adv-inner">${adv}</div></div>` : ""}`;

      if (presets.length) {
        presetsWrap.innerHTML = `
          <div class="bp-pg-presets">
            <span class="bp-pg-presets-label">${escHtml(t.presetsLabel)}</span>
            <div class="bp-pg-presets-list">${presets
              .map((p, i) => `<button type="button" class="bp-pg-preset" data-preset-group="${g}" data-preset-idx="${i}">${escHtml(p.label)}</button>`)
              .join("")}</div>
          </div>`;
      } else {
        presetsWrap.innerHTML = "";
      }

      syncSliders();
      renderCliOutput("cmd");
      renderRecentStrip();
    }

    // Geometry helpers matching ToolsetTileRenderer.java
    function computeTopTargets(visibleTop, cols, cellW, cellH, gap, openRow, drawerTotalH, insertIdx) {
      const out = new Map();
      const total = visibleTop.length + (insertIdx >= 0 ? 1 : 0);
      let cursor = 0;
      for (let slot = 0; slot < total; slot++) {
        const c = slot % cols;
        const r = Math.floor(slot / cols);
        let y = r * (cellH + gap);
        if (openRow >= 0 && r > openRow) y += drawerTotalH;
        const x = c * (cellW + gap);
        if (slot === insertIdx) continue;
        if (cursor < visibleTop.length) {
          out.set(visibleTop[cursor++].id, [x, y, cellW, cellH]);
        }
      }
      return out;
    }

    function computeTopPlaceholder(sibCount, insertIdx, cols, cellW, cellH, gap, openRow, drawerTotalH) {
      const slot = Math.max(0, Math.min(sibCount, insertIdx));
      const c = slot % cols;
      const r = Math.floor(slot / cols);
      let y = r * (cellH + gap);
      if (openRow >= 0 && r > openRow) y += drawerTotalH;
      return [c * (cellW + gap), y, cellW, cellH];
    }

    function computeTopInsertIndex(sibCount, lmx, lmy, cellW, cellH, gap, cols, openRow, drawerTotalH) {
      let effY = lmy;
      if (openRow >= 0 && drawerTotalH > 0) {
        const afterRowY = (openRow + 1) * (cellH + gap);
        if (effY > afterRowY + drawerTotalH * 0.5) effY -= drawerTotalH;
      }
      const c = Math.max(0, Math.min(cols - 1, Math.floor((lmx + gap * 0.5) / (cellW + gap))));
      const r = Math.max(0, Math.floor((effY + gap * 0.5) / (cellH + gap)));
      return Math.max(0, Math.min(sibCount, r * cols + c));
    }

    function computeGridInsertIndex(sibCount, lmx, lmy, ox, oy, cellW, cellH, gap, cols) {
      const c = Math.max(0, Math.min(cols - 1, Math.floor((lmx - ox + gap * 0.5) / (cellW + gap))));
      const r = Math.max(0, Math.floor((lmy - oy + gap * 0.5) / (cellH + gap)));
      return Math.max(0, Math.min(sibCount, r * cols + c));
    }

    function updateTileContent(el, entry, isList, showCmd, active, open, isChild) {
      const iconSz = isList ? 16 : 22;
      if (isChild || entry.kind === "TOOL") {
        const tid = isChild ? entry : entry.id;
        const item = TOOL_CATALOG[tid];
        if (!item) return;
        const sig = `${tid}|${isList}|${showCmd}|${active}`;
        if (el.dataset.sig !== sig) {
          el.dataset.sig = sig;
          el.classList.toggle("is-list", isList);
          el.classList.toggle("is-folder", false);
          el.classList.toggle("is-active", active);
          el.innerHTML = isList
            ? `${iconSpan(iconBase, item.icon, iconSz)}<span class="bp-pg-tile-lbl">${escHtml(item.name[lang])}</span>${showCmd ? `<span class="bp-pg-tile-cmd">${escHtml(item.hint.replace("/bp ", ""))}</span>` : ""}`
            : iconSpan(iconBase, item.icon, iconSz);
          el.setAttribute("aria-label", item.name[lang]);
          el.setAttribute("aria-pressed", String(active));
        } else {
          el.classList.toggle("is-active", active);
        }
      } else {
        const pref = TOOL_CATALOG[preferredChild(entry)] || TOOL_CATALOG["quick.tool.maze"];
        const sig = `F:${entry.id}:${pref.icon}:${entry.items.length}|${isList}|${active}|${open}`;
        if (el.dataset.sig !== sig) {
          el.dataset.sig = sig;
          el.classList.toggle("is-list", isList);
          el.classList.toggle("is-folder", true);
          el.classList.toggle("is-active", active);
          el.classList.toggle("is-open", open);
          el.innerHTML = isList
            ? `${iconSpan(iconBase, pref.icon, iconSz)}<span class="bp-pg-tile-lbl">${escHtml(folderLabel(entry))}</span><span class="bp-pg-tile-chev">${open ? "v" : ">"}</span>`
            : `${iconSpan(iconBase, pref.icon, iconSz)}<span class="bp-pg-folder-corner" aria-hidden="true"></span>`;
          el.setAttribute("aria-label", folderLabel(entry));
          el.setAttribute("aria-expanded", String(open));
        } else {
          el.classList.toggle("is-active", active);
          el.classList.toggle("is-open", open);
        }
      }
    }

    // Mutate ToolsetGridModel cleanly on drop (exact 5 modes from ImGuiToolsetLauncher.java)
    function applyDrop() {
      if (dropMode === "NONE" || !draggingId) return;

      if (dropMode === "REORDER_TOP") {
        const fromIdx = entries.findIndex((e) => e.id === draggingId);
        if (fromIdx >= 0) {
          const [moved] = entries.splice(fromIdx, 1);
          const idx = Math.max(0, Math.min(entries.length, dropInsertIdx));
          entries.splice(idx, 0, moved);
        }
      } else if (dropMode === "PROMOTE_TO_TOP" && dragSourceFolderId) {
        const folder = findEntry(dragSourceFolderId);
        if (folder) {
          folder.items = folder.items.filter((x) => x !== draggingId);
          const idx = Math.max(0, Math.min(entries.length, dropInsertIdx));
          entries.splice(idx, 0, { id: draggingId, kind: "TOOL", items: [draggingId] });
          // Keep tile flying smoothly from drop point into its new top-level slot!
          animRects.set(draggingId, [pointerX - grabOffX, pointerY - grabOffY, dragW, dragH]);
          if (folder.items.length === 1) {
            const last = folder.items[0];
            const fi = entries.indexOf(folder);
            entries[fi] = { id: last, kind: "TOOL", items: [last] };
            targetFolderOpen = false;
          } else if (folder.items.length === 0) {
            entries = entries.filter((e) => e !== folder);
            targetFolderOpen = false;
          }
        }
      } else if (dropMode === "MERGE_INTO_TOOL" && dropTargetId && dropTargetId !== draggingId) {
        if (dragSourceFolderId) {
          const srcF = findEntry(dragSourceFolderId);
          if (srcF) srcF.items = srcF.items.filter((x) => x !== draggingId);
        } else {
          entries = entries.filter((e) => e.id !== draggingId);
        }
        const ti = entries.findIndex((e) => e.id === dropTargetId);
        if (ti >= 0) {
          const fid = `folder:custom_${customFolderSeq++}`;
          const newFolder = { id: fid, kind: "FOLDER", label: `${t.customFolder} ${customFolderSeq - 1}`, items: [dropTargetId, draggingId] };
          entries[ti] = newFolder;
          const prevRect = animRects.get(dropTargetId);
          if (prevRect) animRects.set(fid, [...prevRect]);
          openFolderId = fid;
          targetFolderOpen = true;
          folderOpenProgress = 0.08;
          childAnimRects.clear();
        }
      } else if (dropMode === "DOCK_INTO_FOLDER" && dropTargetId) {
        const dst = findEntry(dropTargetId);
        if (dst && dst.kind === "FOLDER" && !dst.items.includes(draggingId)) {
          if (dragSourceFolderId) {
            const srcF = findEntry(dragSourceFolderId);
            if (srcF) srcF.items = srcF.items.filter((x) => x !== draggingId);
          } else {
            entries = entries.filter((e) => e.id !== draggingId);
          }
          dst.items.push(draggingId);
          lastUsedInFolder[dst.id] = draggingId;
        }
      } else if (dropMode === "REORDER_IN_FOLDER" && dragSourceFolderId) {
        const folder = findEntry(dragSourceFolderId);
        if (folder) {
          const fi = folder.items.indexOf(draggingId);
          if (fi >= 0) {
            folder.items.splice(fi, 1);
            const idx = Math.max(0, Math.min(folder.items.length, dropInsertIdx));
            folder.items.splice(idx, 0, draggingId);
          }
        }
      }

      // Clean any empty/singleton folders after move
      entries = entries.flatMap((e) => {
        if (e.kind === "FOLDER" && e.items.length === 0) return [];
        if (e.kind === "FOLDER" && e.items.length === 1) return [{ id: e.items[0], kind: "TOOL", items: [e.items[0]] }];
        return [e];
      });
    }

    function handleCleanClick() {
      if (draggingKind === "FOLDER" && !dragSourceFolderId) {
        if (openFolderId === draggingId && targetFolderOpen) {
          targetFolderOpen = false;
        } else {
          if (openFolderId !== draggingId) {
            childAnimRects.clear();
            folderOpenProgress = 0.08;
          }
          openFolderId = draggingId;
          targetFolderOpen = true;
        }
        return;
      }
      if (TOOL_CATALOG[draggingId]) {
        activeToolId = draggingId;
        if (dragSourceFolderId) {
          lastUsedInFolder[dragSourceFolderId] = draggingId;
          targetFolderOpen = false;
        }
        recordRecent(draggingId);
        renderOptionsAndPresets();
      }
    }

    function resetDrag() {
      draggingId = null;
      draggingKind = null;
      dragSourceFolderId = null;
      dragThresholdCrossed = false;
      dropMode = "NONE";
      dropTargetId = null;
      floatingEl.hidden = true;
      gestureBar.textContent = t.gestureIdle;
    }

    // 60fps animation & layout frame loop (exact port of ImGuiToolsetLauncher.draw)
    let lastTs = performance.now();
    let rafId = 0;

    function tick(now) {
      if (!document.body.contains(host)) return;
      const dt = Math.max(0.001, Math.min(0.08, (now - lastTs) / 1000));
      lastTs = now;

      const reduced = window.matchMedia && window.matchMedia("(prefers-reduced-motion: reduce)").matches;
      const expA = reduced ? 1 : animAlpha(18, dt);
      const rectA = reduced ? 1 : animAlpha(16, dt);
      const scaleA = reduced ? 1 : animAlpha(20, dt);

      accordionProgress += ((expanded ? 1 : 0) - accordionProgress) * expA;
      if (!expanded && accordionProgress < 0.015) accordionProgress = 0;
      if (expanded && accordionProgress > 0.985) accordionProgress = 1;

      const targetOpen = targetFolderOpen && openFolderId ? 1 : 0;
      folderOpenProgress += (targetOpen - folderOpenProgress) * expA;
      if (targetOpen === 0 && folderOpenProgress < 0.015) {
        folderOpenProgress = 0;
        openFolderId = null;
        childAnimRects.clear();
      }

      jiggleTime = draggingId && dragThresholdCrossed && !reduced ? jiggleTime + dt : 0;

      const safeW = Math.max(180, canvasEl.clientWidth || 244);
      const isList = density > 0;
      const showCmd = density === 2;
      const gap = isList ? 4 : 6;
      const cols = isList ? (showCmd ? 1 : 2) : 5;
      const cellW = isList ? (safeW - (cols - 1) * gap) / cols : Math.floor((safeW - (cols - 1) * gap) / cols);
      const cellH = isList ? 28 : cellW;

      const activeOpenFolder = openFolderId && folderOpenProgress > 0.01 ? findEntry(openFolderId) : null;
      const openFolderIdx = activeOpenFolder ? entries.indexOf(activeOpenFolder) : -1;
      const drawerCols = isList ? (showCmd ? 1 : 2) : 5;
      const drawerGap = 5;
      const drawerPadX = 8;
      const drawerCellW = isList
        ? (safeW - drawerPadX * 2 - (drawerCols - 1) * drawerGap) / drawerCols
        : Math.floor((safeW - drawerPadX * 2 - (drawerCols - 1) * drawerGap) / drawerCols);
      const drawerCellH = isList ? 26 : drawerCellW;
      const drawerHeaderH = 26;
      const drawerPadY = 6;
      const drawerOuterGap = 6;

      const drawerCount = activeOpenFolder ? activeOpenFolder.items.length : 0;
      const drawerRows = drawerCount === 0 ? 0 : Math.ceil(drawerCount / drawerCols);
      const fullDrawerH = drawerCount === 0 ? 0 : drawerHeaderH + drawerPadY * 2 + drawerRows * drawerCellH + Math.max(0, drawerRows - 1) * drawerGap;
      const animDrawerH = fullDrawerH * folderOpenProgress;

      const visibleTop = entries.filter((e) => !(dragThresholdCrossed && !dragSourceFolderId && e.id === draggingId));
      const totalSlots = Math.max(entries.length, visibleTop.length + (dragThresholdCrossed ? 1 : 0));
      const topRows = Math.max(1, Math.ceil(totalSlots / cols));
      const fullCanvasH = topRows * cellH + Math.max(0, topRows - 1) * gap + (animDrawerH > 1 ? animDrawerH + drawerOuterGap : 0);
      const animCanvasH = Math.max(0, fullCanvasH * accordionProgress);

      canvasClip.style.height = `${animCanvasH.toFixed(1)}px`;
      canvasEl.style.height = `${Math.max(1, fullCanvasH).toFixed(1)}px`;

      const openRow = openFolderIdx >= 0 ? Math.floor(openFolderIdx / cols) : -1;
      const drawerY = openRow >= 0 ? (openRow + 1) * cellH + openRow * gap + 5 : 0;

      // Evaluate drag target
      dropMode = "NONE";
      dropTargetId = null;
      dropInsertIdx = 0;

      if (draggingId && dragThresholdCrossed) {
        if (
          activeOpenFolder &&
          folderOpenProgress > 0.6 &&
          draggingKind === "TOOL" &&
          pointerY >= drawerY + drawerHeaderH - 4 &&
          pointerY <= drawerY + animDrawerH + 8 &&
          pointerX >= 0 &&
          pointerX <= safeW
        ) {
          if (dragSourceFolderId === activeOpenFolder.id) {
            dropMode = "REORDER_IN_FOLDER";
            dropTargetId = activeOpenFolder.id;
            dropInsertIdx = computeGridInsertIndex(
              activeOpenFolder.items.length - 1,
              pointerX,
              pointerY,
              drawerPadX,
              drawerY + drawerHeaderH + drawerPadY,
              drawerCellW,
              drawerCellH,
              drawerGap,
              drawerCols
            );
          } else {
            dropMode = "DOCK_INTO_FOLDER";
            dropTargetId = activeOpenFolder.id;
          }
        }

        if (dropMode === "NONE" && draggingKind === "TOOL") {
          for (const e of entries) {
            if (!dragSourceFolderId && e.id === draggingId) continue;
            if (dragSourceFolderId === e.id) continue;
            const r = animRects.get(e.id);
            if (!r) continue;
            if (e.kind === "TOOL" && containsCenter(r, pointerX, pointerY, 0.56)) {
              dropMode = "MERGE_INTO_TOOL";
              dropTargetId = e.id;
              break;
            }
            if (e.kind === "FOLDER" && containsCenter(r, pointerX, pointerY, 0.72)) {
              dropMode = "DOCK_INTO_FOLDER";
              dropTargetId = e.id;
              break;
            }
          }
        }

        if (dropMode === "NONE") {
          dropMode = dragSourceFolderId ? "PROMOTE_TO_TOP" : "REORDER_TOP";
          dropInsertIdx = computeTopInsertIndex(
            visibleTop.length,
            pointerX,
            pointerY,
            cellW,
            cellH,
            gap,
            cols,
            openRow,
            animDrawerH > 1 ? animDrawerH + drawerOuterGap : 0
          );
        }

        // Update gesture helper bar live
        const msg =
          dropMode === "MERGE_INTO_TOOL"
            ? t.gestureMerge
            : dropMode === "DOCK_INTO_FOLDER"
              ? t.gestureDock
              : dropMode === "PROMOTE_TO_TOP"
                ? t.gesturePromote
                : dropMode === "REORDER_IN_FOLDER"
                  ? t.gestureInFolder
                  : t.gestureReorder;
        if (gestureBar.textContent !== msg) gestureBar.textContent = msg;
      }

      // Animate top-level rectangles (smooth sibling parting!)
      const topTargets = computeTopTargets(
        visibleTop,
        cols,
        cellW,
        cellH,
        gap,
        openRow,
        animDrawerH > 1 ? animDrawerH + drawerOuterGap : 0,
        dropMode === "REORDER_TOP" || dropMode === "PROMOTE_TO_TOP" ? dropInsertIdx : -1
      );

      for (const [id, tgt] of topTargets.entries()) {
        const cur = animRects.get(id);
        if (!cur) {
          animRects.set(id, [...tgt]);
        } else {
          cur[0] += (tgt[0] - cur[0]) * rectA;
          cur[1] += (tgt[1] - cur[1]) * rectA;
          cur[2] += (tgt[2] - cur[2]) * rectA;
          cur[3] += (tgt[3] - cur[3]) * rectA;
        }
      }

      // Drop placeholder on main grid
      if (dropMode === "REORDER_TOP" || dropMode === "PROMOTE_TO_TOP") {
        const ph = computeTopPlaceholder(
          visibleTop.length,
          dropInsertIdx,
          cols,
          cellW,
          cellH,
          gap,
          openRow,
          animDrawerH > 1 ? animDrawerH + drawerOuterGap : 0
        );
        placeholderEl.hidden = false;
        placeholderEl.style.transform = `translate3d(${ph[0].toFixed(1)}px,${ph[1].toFixed(1)}px,0)`;
        placeholderEl.style.width = `${ph[2].toFixed(1)}px`;
        placeholderEl.style.height = `${ph[3].toFixed(1)}px`;
      } else {
        placeholderEl.hidden = true;
      }

      // Render top tiles with iOS drag jiggle + hover/press/merge squircle scale
      const liveTopIds = new Set(visibleTop.map((e) => e.id));
      for (const [id, node] of topNodes.entries()) {
        if (!liveTopIds.has(id)) {
          node.remove();
          topNodes.delete(id);
        }
      }

      let tipText = "";
      let tipX = 0;
      let tipY = 0;
      const inDrawerBounds = activeOpenFolder && folderOpenProgress > 0.7 && pointerY >= drawerY && pointerY <= drawerY + animDrawerH;

      visibleTop.forEach((e, idx) => {
        const r = animRects.get(e.id);
        if (!r) return;
        const node = ensureTileNode(topNodes, topLayer, e.id);
        const hovered = pointerInCanvas && !draggingId && !inDrawerBounds && contains(r, pointerX, pointerY);
        const pressed = draggingId === e.id && !dragThresholdCrossed && !dragSourceFolderId;
        const mergePulse = (dropMode === "MERGE_INTO_TOOL" || dropMode === "DOCK_INTO_FOLDER") && dropTargetId === e.id;
        const targetSc = mergePulse ? 1.12 : pressed ? 0.93 : hovered ? 1.06 : 1.0;
        const curSc = tileScales.get("t:" + e.id) ?? 1.0;
        const nextSc = curSc + (targetSc - curSc) * scaleA;
        tileScales.set("t:" + e.id, nextSc);

        const swayX = draggingId && dragThresholdCrossed && !reduced ? Math.sin(jiggleTime * 11.5 + idx * 1.45) * 1.15 : 0;
        const swayY = draggingId && dragThresholdCrossed && !reduced ? Math.cos(jiggleTime * 10.0 + idx * 1.85) * 0.7 : 0;

        const isActive = e.kind === "TOOL" ? e.id === activeToolId : isFolderActive(e);
        const isOpen = e.kind === "FOLDER" && openFolderId === e.id && folderOpenProgress > 0.05;
        updateTileContent(node, e, isList, showCmd, isActive, isOpen, false);
        node.classList.toggle("is-merge-target", mergePulse);
        node.style.width = `${r[2].toFixed(1)}px`;
        node.style.height = `${r[3].toFixed(1)}px`;
        node.style.transform = `translate3d(${(r[0] + swayX).toFixed(1)}px,${(r[1] + swayY).toFixed(1)}px,0) scale(${nextSc.toFixed(3)})`;

        if (hovered) {
          tipText =
            e.kind === "TOOL"
              ? `${toolName(e.id)} · ${TOOL_CATALOG[e.id].hint}`
              : `${folderLabel(e)} (${e.items.length}) · ${t.folderHint}`;
          tipX = r[0] + r[2] * 0.5;
          tipY = r[1];
        }
      });

      // Render animated inline folder drawer
      if (activeOpenFolder && animDrawerH > 2) {
        drawerEl.hidden = false;
        drawerEl.style.transform = `translate3d(0,${drawerY.toFixed(1)}px,0)`;
        drawerEl.style.height = `${animDrawerH.toFixed(1)}px`;
        drawerEl.classList.toggle("is-dock-hover", dropMode === "DOCK_INTO_FOLDER" && dropTargetId === activeOpenFolder.id);
        const fr = animRects.get(activeOpenFolder.id);
        const caretX = fr ? fr[0] + fr[2] * 0.5 : safeW * 0.5;
        drawerCaret.style.left = `${Math.max(14, Math.min(safeW - 14, caretX)).toFixed(1)}px`;
        drawerTitle.textContent = `${folderLabel(activeOpenFolder)} (${activeOpenFolder.items.length})`;

        const visChildren = activeOpenFolder.items.filter(
          (cid) => !(dragThresholdCrossed && dragSourceFolderId === activeOpenFolder.id && cid === draggingId)
        );
        const childSlots = visChildren.length + (dropMode === "REORDER_IN_FOLDER" ? 1 : 0);
        const phSlot = Math.max(0, Math.min(visChildren.length, dropInsertIdx));
        let cCursor = 0;
        let showChildPh = false;
        for (let s = 0; s < childSlots; s++) {
          const c = s % drawerCols;
          const r = Math.floor(s / drawerCols);
          const tx = drawerPadX + c * (drawerCellW + drawerGap);
          const ty = drawerHeaderH + drawerPadY + r * (drawerCellH + drawerGap);
          if (dropMode === "REORDER_IN_FOLDER" && s === phSlot) {
            showChildPh = true;
            drawerPlaceholder.hidden = false;
            drawerPlaceholder.style.transform = `translate3d(${tx.toFixed(1)}px,${ty.toFixed(1)}px,0)`;
            drawerPlaceholder.style.width = `${drawerCellW.toFixed(1)}px`;
            drawerPlaceholder.style.height = `${drawerCellH.toFixed(1)}px`;
            continue;
          }
          if (cCursor < visChildren.length) {
            const cid = visChildren[cCursor++];
            const cur = childAnimRects.get(cid);
            if (!cur) {
              childAnimRects.set(cid, [tx, ty, drawerCellW, drawerCellH]);
            } else {
              cur[0] += (tx - cur[0]) * rectA;
              cur[1] += (ty - cur[1]) * rectA;
              cur[2] += (drawerCellW - cur[2]) * rectA;
              cur[3] += (drawerCellH - cur[3]) * rectA;
            }
          }
        }
        if (!showChildPh) drawerPlaceholder.hidden = true;

        const liveChildIds = new Set(visChildren);
        for (const [cid, node] of childNodes.entries()) {
          if (!liveChildIds.has(cid)) {
            node.remove();
            childNodes.delete(cid);
          }
        }

        visChildren.forEach((cid) => {
          const cr = childAnimRects.get(cid);
          if (!cr) return;
          const node = ensureTileNode(childNodes, drawerLayer, cid);
          const absRect = [cr[0], drawerY + cr[1], cr[2], cr[3]];
          const hov = pointerInCanvas && !draggingId && folderOpenProgress > 0.7 && contains(absRect, pointerX, pointerY);
          const prs = draggingId === cid && !dragThresholdCrossed && dragSourceFolderId === activeOpenFolder.id;
          const curSc = tileScales.get("c:" + cid) ?? 1.0;
          const nextSc = curSc + ((prs ? 0.93 : hov ? 1.06 : 1.0) - curSc) * scaleA;
          tileScales.set("c:" + cid, nextSc);
          updateTileContent(node, cid, isList, showCmd, cid === activeToolId, false, true);
          node.style.width = `${cr[2].toFixed(1)}px`;
          node.style.height = `${cr[3].toFixed(1)}px`;
          node.style.transform = `translate3d(${cr[0].toFixed(1)}px,${cr[1].toFixed(1)}px,0) scale(${nextSc.toFixed(3)})`;
          if (hov) {
            tipText = `${toolName(cid)} · ${TOOL_CATALOG[cid].hint}`;
            tipX = cr[0] + cr[2] * 0.5;
            tipY = drawerY + cr[1];
          }
        });
      } else {
        drawerEl.hidden = true;
      }

      // Floating lifted dragged tile
      if (draggingId && dragThresholdCrossed) {
        floatingEl.hidden = false;
        const fx = pointerX - grabOffX;
        const fy = pointerY - grabOffY;
        floatingEl.style.width = `${dragW.toFixed(1)}px`;
        floatingEl.style.height = `${dragH.toFixed(1)}px`;
        floatingEl.style.transform = `translate3d(${fx.toFixed(1)}px,${fy.toFixed(1)}px,0) scale(1.08)`;
      } else {
        floatingEl.hidden = true;
      }

      // Hover tooltip
      if (tipText && !draggingId) {
        tooltipEl.hidden = false;
        tooltipEl.textContent = tipText;
        tooltipEl.style.left = `${Math.max(8, Math.min(safeW - 120, tipX - 60)).toFixed(0)}px`;
        tooltipEl.style.top = `${Math.max(2, tipY - 26).toFixed(0)}px`;
      } else {
        tooltipEl.hidden = true;
      }

      rafId = requestAnimationFrame(tick);
    }

    // Pointer interaction on the 60fps launcher canvas
    function updateCanvasPointer(e) {
      const rect = canvasEl.getBoundingClientRect();
      pointerX = e.clientX - rect.left;
      pointerY = e.clientY - rect.top;
      clientX = e.clientX;
      clientY = e.clientY;
    }

    canvasEl.addEventListener("pointerdown", (e) => {
      if (e.button !== 0 || e.target.closest("button")) return;
      updateCanvasPointer(e);
      pointerInCanvas = true;

      // Check open drawer children first
      const activeOpenFolder = openFolderId && folderOpenProgress > 0.7 ? findEntry(openFolderId) : null;
      if (activeOpenFolder) {
        const drawerRect = drawerEl.getBoundingClientRect();
        const canvasRect = canvasEl.getBoundingClientRect();
        const drawerY = drawerRect.top - canvasRect.top;
        for (const cid of activeOpenFolder.items) {
          const cr = childAnimRects.get(cid);
          if (cr && contains([cr[0], drawerY + cr[1], cr[2], cr[3]], pointerX, pointerY)) {
            draggingId = cid;
            draggingKind = "TOOL";
            dragSourceFolderId = activeOpenFolder.id;
            pressClientX = e.clientX;
            pressClientY = e.clientY;
            grabOffX = pointerX - cr[0];
            grabOffY = pointerY - (drawerY + cr[1]);
            dragW = cr[2];
            dragH = cr[3];
            updateTileContent(floatingEl, cid, density > 0, density === 2, true, false, true);
            canvasEl.setPointerCapture(e.pointerId);
            e.preventDefault();
            return;
          }
        }
      }

      // Check top-level entries
      for (const entry of entries) {
        const r = animRects.get(entry.id);
        if (r && contains(r, pointerX, pointerY)) {
          draggingId = entry.id;
          draggingKind = entry.kind;
          dragSourceFolderId = null;
          pressClientX = e.clientX;
          pressClientY = e.clientY;
          grabOffX = pointerX - r[0];
          grabOffY = pointerY - r[1];
          dragW = r[2];
          dragH = r[3];
          updateTileContent(floatingEl, entry, density > 0, density === 2, true, false, false);
          canvasEl.setPointerCapture(e.pointerId);
          e.preventDefault();
          return;
        }
      }
    });

    // Keyboard: Enter or Space does what a click does; Escape closes the open folder
    canvasEl.addEventListener("keydown", (e) => {
      const tile = e.target.closest(".bp-pg-tile");
      if (!tile || draggingId) return;
      const folderTile = topNodes.get(openFolderId);
      if (e.key === "Escape" && targetFolderOpen) {
        targetFolderOpen = false;
        folderTile?.focus();
        return;
      }
      if (e.key !== "Enter" && e.key !== " ") return;
      e.preventDefault();
      if (e.repeat) return;
      const keyOf = (map) => [...map].find(([, el]) => el === tile)?.[0];
      const childId = keyOf(childNodes);
      draggingId = childId ?? keyOf(topNodes);
      draggingKind = childId ? "TOOL" : findEntry(draggingId)?.kind;
      dragSourceFolderId = childId ? openFolderId : null;
      handleCleanClick();
      resetDrag();
      if (childId) folderTile?.focus();
    });

    canvasEl.addEventListener("pointermove", (e) => {
      updateCanvasPointer(e);
      pointerInCanvas = true;
      if (draggingId && !dragThresholdCrossed) {
        const dx = e.clientX - pressClientX;
        const dy = e.clientY - pressClientY;
        if (dx * dx + dy * dy >= DRAG_THRESHOLD_PX * DRAG_THRESHOLD_PX) {
          dragThresholdCrossed = true;
        }
      }
    });

    canvasEl.addEventListener("pointerup", (e) => {
      if (!draggingId) return;
      updateCanvasPointer(e);
      if (canvasEl.hasPointerCapture(e.pointerId)) canvasEl.releasePointerCapture(e.pointerId);
      if (!dragThresholdCrossed) {
        handleCleanClick();
      } else {
        applyDrop();
      }
      resetDrag();
    });

    canvasEl.addEventListener("pointercancel", () => {
      if (draggingId) resetDrag();
    });

    canvasEl.addEventListener("pointerleave", () => {
      if (!draggingId) pointerInCanvas = false;
    });

    // Click handlers for dock chrome, options, presets, copy
    host.addEventListener("click", (e) => {
      const btn = e.target.closest("button");
      if (!btn || !host.contains(btn)) return;

      if (btn.dataset.action === "fold") {
        dockFolded = !dockFolded;
        shellEl.classList.toggle("is-folded", dockFolded);
        dockEl.setAttribute("aria-hidden", String(dockFolded));
        const railBtn = host.querySelector('.bp-pg-rail [data-action="fold"]');
        if (railBtn) {
          railBtn.textContent = dockFolded ? "»" : "«";
          railBtn.setAttribute("aria-expanded", String(!dockFolded));
          railBtn.title = dockFolded ? t.unfoldDock : t.foldDock;
        }
        return;
      }

      if (btn.dataset.action === "focus-tools") {
        if (dockFolded) {
          dockFolded = false;
          shellEl.classList.remove("is-folded");
          dockEl.setAttribute("aria-hidden", "false");
          const railBtn = host.querySelector('.bp-pg-rail [data-action="fold"]');
          if (railBtn) {
            railBtn.textContent = "«";
            railBtn.setAttribute("aria-expanded", "true");
          }
        }
        return;
      }

      if (btn.dataset.action === "reset") {
        entries = defaultEntries();
        openFolderId = null;
        targetFolderOpen = false;
        folderOpenProgress = 0;
        animRects.clear();
        childAnimRects.clear();
        return;
      }

      if (btn.dataset.action === "density") {
        density = (density + 1) % 3;
        const icons = ["grid", "list_view", "code"];
        densityBtn.innerHTML = iconSpan(iconBase, icons[density], 14);
        densityBtn.title = t.densityTitles[density];
        return;
      }

      if (btn.dataset.action === "accordion") {
        expanded = !expanded;
        if (!expanded) targetFolderOpen = false;
        accBtn.classList.toggle("is-active", expanded);
        accBtn.setAttribute("aria-expanded", String(expanded));
        accBtn.innerHTML = iconSpan(iconBase, expanded ? "arrow_up" : "arrow_down", 14);
        return;
      }

      if (btn.dataset.action === "close-folder") {
        targetFolderOpen = false;
        return;
      }

      if (btn.dataset.action === "ungroup" && openFolderId) {
        const idx = entries.findIndex((x) => x.id === openFolderId);
        if (idx >= 0 && entries[idx].kind === "FOLDER") {
          const unwrapped = entries[idx].items.map((cid) => ({ id: cid, kind: "TOOL", items: [cid] }));
          entries.splice(idx, 1, ...unwrapped);
          targetFolderOpen = false;
        }
        return;
      }

      if (btn.dataset.recent) {
        activeToolId = btn.dataset.recent;
        recordRecent(activeToolId);
        renderOptionsAndPresets();
        return;
      }

      if (btn.dataset.action === "more") {
        moreOpen = !moreOpen;
        btn.setAttribute("aria-expanded", String(moreOpen));
        const adv = optionsEl.querySelector(".bp-pg-adv");
        const caret = btn.querySelector(".bp-pg-caret");
        if (adv) {
          adv.classList.toggle("is-open", moreOpen);
          if (moreOpen) adv.removeAttribute("aria-hidden");
          else adv.setAttribute("aria-hidden", "true");
        }
        if (caret) caret.classList.toggle("is-open", moreOpen);
        return;
      }

      if (btn.dataset.action === "seed") {
        optState.maze.seed = String(Math.floor(1 + Math.random() * 999999));
        renderOptionsAndPresets();
        renderCliOutput("seed");
        return;
      }

      if (btn.dataset.action === "seed-clear") {
        optState.maze.seed = "";
        renderOptionsAndPresets();
        renderCliOutput("seed");
        return;
      }

      if (btn.dataset.action === "copy") {
        const cmd = buildCommand("");
        if (navigator.clipboard && navigator.clipboard.writeText) {
          navigator.clipboard.writeText(cmd.plain).catch(() => {});
        }
        btn.textContent = t.copied;
        btn.classList.add("is-copied");
        setTimeout(() => {
          btn.textContent = t.copy;
          btn.classList.remove("is-copied");
        }, 1200);
        return;
      }

      if (btn.dataset.pill) {
        const g = btn.dataset.group;
        const field = btn.dataset.pill;
        optState[g][field] = btn.dataset.val;
        renderOptionsAndPresets();
        renderCliOutput(field);
        return;
      }

      if (btn.dataset.presetGroup) {
        const g = btn.dataset.presetGroup;
        const idx = Number(btn.dataset.presetIdx);
        const list = g === "maze" ? t.mazePresets : g === "sculpt" ? t.sculptPresets : t.shapePresets;
        if (list[idx]) {
          Object.assign(optState[g], list[idx].patch);
          moreOpen = true;
          renderOptionsAndPresets();
        }
      }
    });

    host.addEventListener("input", (e) => {
      const inp = e.target;
      if (inp.dataset && inp.dataset.seedInput === "maze") {
        const cleaned = inp.value.replace(/[^0-9-]/g, "").replace(/(?!^)-/g, "").slice(0, 18);
        if (cleaned !== inp.value) inp.value = cleaned;
        optState.maze.seed = cleaned;
        const clearBtn = optionsEl.querySelector('[data-action="seed-clear"]');
        if (clearBtn) clearBtn.disabled = !cleaned;
        renderCliOutput("seed");
        return;
      }
      if (!inp.dataset || !inp.dataset.field) return;
      const g = inp.dataset.group;
      const field = inp.dataset.field;
      optState[g][field] = Number(inp.value);
      const out = inp.closest(".bp-pg-field")?.querySelector(".bp-pg-val");
      if (out) out.textContent = String(optState[g][field]);
      syncSliders();
      renderCliOutput(field);
    });

    host.addEventListener("change", (e) => {
      const inp = e.target;
      if (!inp.dataset || !inp.dataset.toggle) return;
      const g = inp.dataset.group;
      const field = inp.dataset.toggle;
      optState[g][field] = Boolean(inp.checked);
      renderCliOutput(field);
    });

    renderOptionsAndPresets();
    rafId = requestAnimationFrame(tick);
  }

  function bootPlaygrounds() {
    document.querySelectorAll(".bp-playground").forEach(mountPlayground);
  }

  if (typeof document$ !== "undefined" && document$.subscribe) {
    document$.subscribe(bootPlaygrounds);
  } else if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", bootPlaygrounds);
  } else {
    bootPlaygrounds();
  }
})();
