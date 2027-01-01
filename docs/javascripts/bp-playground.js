// Interactive animated BuildPali Left Dock and 1:1 /bp CLI mirror playground for the MkDocs Material documentation site.
(function () {
  const COPY = {
    ko: {
      dockTitle: "Tools Workspace",
      entitiesTitle: "Entities",
      foldDock: "좌측 도크 접기",
      unfoldDock: "좌측 도크 펼치기",
      railTools: "도구",
      railEntities: "엔티티",
      toolOptions: "도구 옵션",
      more: "고급",
      copy: "명령어 복사",
      copied: "복사됨",
      presetsLabel: "역방향 프리셋 (CLI → GUI)",
      cliTitle: "실시간 1:1 대응 /bp 명령어",
      cliHint: "좌측 도크를 조작하면 명령어 토큰이 즉시 강조되고, 프리셋을 누르면 좌측 슬라이더와 토글이 반대로 움직입니다.",
      statusPrefix: "하단 상태바 미리보기",
      newSeed: "새 시드",
      tools: {
        maze: "Maze",
        sculpt: "Sculpt",
        entity: "Entities",
        select: "Select",
      },
      maze: {
        shape: "모양",
        size: "크기 (W × D)",
        levels: "층 수 (Levels)",
        corridor: "통로 너비",
        wallThick: "벽 두께",
        wallHeight: "벽 높이",
        loops: "순환 비율 (Loops)",
        seed: "시드 (Seed)",
        symmetry: "X축 대칭",
        shapes: [
          { v: "rect", l: "Square" },
          { v: "circle", l: "Round" },
          { v: "half", l: "Half" },
          { v: "quarter", l: "Quarter" },
        ],
        presets: [
          { label: "원형 25×25 미로", state: { shape: "circle", size: 25, levels: 1, corridor: 3, wallThick: 1, wallHeight: 4, loops: 0.15, seed: 42, symX: false, more: true } },
          { label: "3층 다층 사각 미로", state: { shape: "rect", size: 21, levels: 3, corridor: 2, wallThick: 1, wallHeight: 4, loops: 0.25, seed: 77, symX: false, more: true } },
          { label: "동쪽 반원 대칭", state: { shape: "half", size: 23, levels: 1, corridor: 3, wallThick: 1, wallHeight: 3, loops: 0.1, seed: 108, symX: true, more: true } },
        ],
      },
      sculpt: {
        mode: "조형 모드",
        radius: "반경 (Radius)",
        strength: "세기 (Strength)",
        falloff: "감쇠 곡선",
        maskAir: "!air 마스크",
        aim: "시선 기준 (at=aim)",
        symmetry: "X축 대칭",
        modes: [
          { v: "raise", l: "Raise" },
          { v: "lower", l: "Lower" },
          { v: "smooth", l: "Smooth" },
          { v: "flatten", l: "Flatten" },
          { v: "inflate", l: "Inflate" },
        ],
        falloffs: [
          { v: "cosine", l: "Cosine" },
          { v: "linear", l: "Linear" },
          { v: "smooth", l: "Smooth" },
        ],
        presets: [
          { label: "완만한 언덕 올리기", state: { mode: "raise", radius: 16, strength: 9, falloff: "cosine", maskAir: false, aim: true, symX: false, more: true } },
          { label: "대칭 능선 다듬기", state: { mode: "smooth", radius: 14, strength: 3, falloff: "smooth", maskAir: true, aim: true, symX: true, more: true } },
          { label: "동굴 바위 부풀리기", state: { mode: "inflate", radius: 10, strength: 6, falloff: "linear", maskAir: false, aim: false, symX: false, more: true } },
        ],
      },
      entity: {
        kind: "생성 종류",
        scale: "크기 (Scale)",
        yaw: "회전 각도 (Yaw)",
        arms: "팔 표시 (Show Arms)",
        headYaw: "머리 Y 회전",
        rightArmX: "오른팔 X 각도",
        kinds: [
          { v: "armorstand", l: "Armor stand" },
          { v: "block", l: "Block" },
          { v: "item", l: "Item" },
          { v: "text", l: "Text" },
        ],
        presets: [
          { label: "인사하는 갑옷 거치대", state: { kind: "armorstand", scale: 1.0, yaw: 15, arms: true, headYaw: -25, rightArmX: -45, more: true } },
          { label: "기울어진 금 블록 전시", state: { kind: "block", scale: 1.5, yaw: 35, arms: true, headYaw: 0, rightArmX: -15, more: false } },
          { label: "3D 안내 표지판", state: { kind: "text", scale: 1.6, yaw: 0, arms: false, headYaw: 0, rightArmX: 0, more: false } },
        ],
      },
      select: {
        shape: "선택 형태",
        action: "선택 영역 작업",
        radius: "크기 / 반경",
        height: "높이",
        material: "재질 (Material)",
        shapes: [
          { v: "cuboid", l: "Cuboid" },
          { v: "sphere", l: "Sphere" },
          { v: "cylinder", l: "Cylinder" },
        ],
        actions: [
          { v: "set", l: "Fill (set)" },
          { v: "walls", l: "Walls" },
          { v: "hollow", l: "Hollow" },
        ],
        materials: [
          { v: "stone_bricks", l: "stone_bricks" },
          { v: "quartz_block", l: "quartz_block" },
          { v: "oak_planks", l: "oak_planks" },
          { v: "glass", l: "glass" },
        ],
        presets: [
          { label: "성벽 외곽 세우기", state: { shape: "cuboid", action: "walls", radius: 10, height: 12, material: "stone_bricks", more: true } },
          { label: "속 빈 유리 구", state: { shape: "sphere", action: "hollow", radius: 12, height: 12, material: "glass", more: true } },
          { label: "석영 원기둥 채우기", state: { shape: "cylinder", action: "set", radius: 8, height: 16, material: "quartz_block", more: true } },
        ],
      },
    },
    en: {
      dockTitle: "Tools Workspace",
      entitiesTitle: "Entities",
      foldDock: "Collapse Left Dock",
      unfoldDock: "Expand Left Dock",
      railTools: "Tools",
      railEntities: "Entities",
      toolOptions: "Tool Options",
      more: "More",
      copy: "Copy command",
      copied: "Copied",
      presetsLabel: "Reverse presets (CLI → GUI)",
      cliTitle: "Live 1:1 Canonical /bp Command",
      cliHint: "Drag any Left Dock control to highlight its exact CLI token, or click a preset to animate the dock controls in reverse.",
      statusPrefix: "Bottom status bar preview",
      newSeed: "New seed",
      tools: {
        maze: "Maze",
        sculpt: "Sculpt",
        entity: "Entities",
        select: "Select",
      },
      maze: {
        shape: "Shape",
        size: "Size (W × D)",
        levels: "Levels",
        corridor: "Corridor Width",
        wallThick: "Wall thickness",
        wallHeight: "Wall height",
        loops: "Loops ratio",
        seed: "Seed",
        symmetry: "X Symmetry",
        shapes: [
          { v: "rect", l: "Square" },
          { v: "circle", l: "Round" },
          { v: "half", l: "Half" },
          { v: "quarter", l: "Quarter" },
        ],
        presets: [
          { label: "25×25 Round Maze", state: { shape: "circle", size: 25, levels: 1, corridor: 3, wallThick: 1, wallHeight: 4, loops: 0.15, seed: 42, symX: false, more: true } },
          { label: "3-Level Square Maze", state: { shape: "rect", size: 21, levels: 3, corridor: 2, wallThick: 1, wallHeight: 4, loops: 0.25, seed: 77, symX: false, more: true } },
          { label: "Mirrored Half Maze", state: { shape: "half", size: 23, levels: 1, corridor: 3, wallThick: 1, wallHeight: 3, loops: 0.1, seed: 108, symX: true, more: true } },
        ],
      },
      sculpt: {
        mode: "Sculpt Mode",
        radius: "Radius",
        strength: "Strength",
        falloff: "Falloff",
        maskAir: "!air mask",
        aim: "Crosshair (at=aim)",
        symmetry: "X Symmetry",
        modes: [
          { v: "raise", l: "Raise" },
          { v: "lower", l: "Lower" },
          { v: "smooth", l: "Smooth" },
          { v: "flatten", l: "Flatten" },
          { v: "inflate", l: "Inflate" },
        ],
        falloffs: [
          { v: "cosine", l: "Cosine" },
          { v: "linear", l: "Linear" },
          { v: "smooth", l: "Smooth" },
        ],
        presets: [
          { label: "Raise Smooth Hill", state: { mode: "raise", radius: 16, strength: 9, falloff: "cosine", maskAir: false, aim: true, symX: false, more: true } },
          { label: "Mirrored Ridge Smooth", state: { mode: "smooth", radius: 14, strength: 3, falloff: "smooth", maskAir: true, aim: true, symX: true, more: true } },
          { label: "Inflate Rock Outcrop", state: { mode: "inflate", radius: 10, strength: 6, falloff: "linear", maskAir: false, aim: false, symX: false, more: true } },
        ],
      },
      entity: {
        kind: "Spawn Kind",
        scale: "Scale",
        yaw: "Turn (Yaw)",
        arms: "Show Arms",
        headYaw: "Head Y Turn",
        rightArmX: "Right Arm X",
        kinds: [
          { v: "armorstand", l: "Armor stand" },
          { v: "block", l: "Block" },
          { v: "item", l: "Item" },
          { v: "text", l: "Text" },
        ],
        presets: [
          { label: "Waving Armor Stand", state: { kind: "armorstand", scale: 1.0, yaw: 15, arms: true, headYaw: -25, rightArmX: -45, more: true } },
          { label: "Tilted Gold Block", state: { kind: "block", scale: 1.5, yaw: 35, arms: true, headYaw: 0, rightArmX: -15, more: false } },
          { label: "3D Text Sign", state: { kind: "text", scale: 1.6, yaw: 0, arms: false, headYaw: 0, rightArmX: 0, more: false } },
        ],
      },
      select: {
        shape: "Drag Shape",
        action: "With Selection",
        radius: "Size / Radius",
        height: "Height",
        material: "Material",
        shapes: [
          { v: "cuboid", l: "Cuboid" },
          { v: "sphere", l: "Sphere" },
          { v: "cylinder", l: "Cylinder" },
        ],
        actions: [
          { v: "set", l: "Fill (set)" },
          { v: "walls", l: "Walls" },
          { v: "hollow", l: "Hollow" },
        ],
        materials: [
          { v: "stone_bricks", l: "stone_bricks" },
          { v: "quartz_block", l: "quartz_block" },
          { v: "oak_planks", l: "oak_planks" },
          { v: "glass", l: "glass" },
        ],
        presets: [
          { label: "Stone Brick Walls", state: { shape: "cuboid", action: "walls", radius: 10, height: 12, material: "stone_bricks", more: true } },
          { label: "Hollow Glass Sphere", state: { shape: "sphere", action: "hollow", radius: 12, height: 12, material: "glass", more: true } },
          { label: "Quartz Cylinder Fill", state: { shape: "cylinder", action: "set", radius: 8, height: 16, material: "quartz_block", more: true } },
        ],
      },
    },
  };

  function escHtml(s) {
    return String(s).replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
  }

  function token(key, text, activeKey) {
    const cls = key && key === activeKey ? "bp-pg-tok is-active" : "bp-pg-tok";
    return `<span class="${cls}" data-tok="${escHtml(key || "")}">${escHtml(text)}</span>`;
  }

  function buildCommand(tool, st, activeKey) {
    const lines = [];
    const plain = [];
    let status = "";

    if (tool === "maze") {
      const toks = [
        token("cmd", "/bp generate maze", activeKey),
        token("mat", "stone_bricks", activeKey),
        token("size", `${st.size} ${st.size}`, activeKey),
        token("corridor", String(st.corridor), activeKey),
        token("wallThick", String(st.wallThick), activeKey),
      ];
      const p = [`/bp generate maze stone_bricks ${st.size} ${st.size} ${st.corridor} ${st.wallThick}`];
      if (st.shape !== "rect") {
        toks.push(token("shape", `shape=${st.shape}`, activeKey));
        p.push(`shape=${st.shape}`);
      }
      if (st.levels > 1) {
        toks.push(token("levels", `levels=${st.levels}`, activeKey));
        p.push(`levels=${st.levels}`);
      }
      if (st.wallHeight !== 4) {
        toks.push(token("wallHeight", `height=${st.wallHeight}`, activeKey));
        p.push(`height=${st.wallHeight}`);
      }
      if (st.loops > 0) {
        toks.push(token("loops", `loops=${st.loops.toFixed(2)}`, activeKey));
        p.push(`loops=${st.loops.toFixed(2)}`);
      }
      toks.push(token("seed", `seed=${st.seed}`, activeKey));
      p.push(`seed=${st.seed}`);
      lines.push(toks.join(" "));
      plain.push(p.join(" "));
      if (st.symX) {
        lines.push(token("symX", "/bp tool symmetry x", activeKey));
        plain.push("/bp tool symmetry x");
      }
      status = `Generate > Maze · ${st.size}×${st.size} · ${st.symX ? "/bp tool symmetry x" : "/bp tool symmetry off"}`;
    } else if (tool === "sculpt") {
      const toks = [
        token("cmd", "/bp near sculpt", activeKey),
        token("mode", st.mode, activeKey),
        token("radius", String(st.radius), activeKey),
        token("strength", `${st.strength}.0`, activeKey),
        token("falloff", st.falloff, activeKey),
        token("mat", "stone", activeKey),
      ];
      const p = [`/bp near sculpt ${st.mode} ${st.radius} ${st.strength}.0 ${st.falloff} stone`];
      if (st.aim) {
        toks.push(token("aim", "at=aim", activeKey));
        p.push("at=aim");
      }
      if (st.maskAir) {
        toks.push(token("maskAir", "mask=!air", activeKey));
        p.push("mask=!air");
      }
      lines.push(toks.join(" "));
      plain.push(p.join(" "));
      if (st.symX) {
        lines.push(token("symX", "/bp tool symmetry x", activeKey));
        plain.push("/bp tool symmetry x");
      }
      status = `Sculpt > ${st.mode[0].toUpperCase() + st.mode.slice(1)} > ${st.radius} · ${st.symX ? "/bp tool symmetry x" : "/bp tool symmetry off"}`;
    } else if (tool === "entity") {
      if (st.kind === "armorstand") {
        const toks = [
          token("cmd", "/bp entity place", activeKey),
          token("kind", "armorstand", activeKey),
        ];
        const p = ["/bp entity place armorstand"];
        if (st.arms) {
          toks.push(token("arms", "arms=true", activeKey));
          p.push("arms=true");
        }
        if (st.yaw !== 0) {
          toks.push(token("yaw", `yaw=${st.yaw}`, activeKey));
          p.push(`yaw=${st.yaw}`);
        }
        toks.push(token("headYaw", `head=0,${st.headYaw},0`, activeKey));
        p.push(`head=0,${st.headYaw},0`);
        toks.push(token("rightArmX", `right_arm=${st.rightArmX},0,10`, activeKey));
        p.push(`right_arm=${st.rightArmX},0,10`);
        lines.push(toks.join(" "));
        plain.push(p.join(" "));
        status = `Entities > Armor Stand · yaw ${st.yaw}° · head 0/${st.headYaw}/0`;
      } else {
        const payload = st.kind === "block" ? "gold_block" : st.kind === "item" ? "diamond_sword" : '"BuildPali 3D"';
        const toks = [
          token("cmd", "/bp entity place", activeKey),
          token("kind", `${st.kind} ${payload}`, activeKey),
          token("scale", `scale=${st.scale.toFixed(1)}`, activeKey),
          token("yaw", `yaw=${st.yaw}`, activeKey),
        ];
        lines.push(toks.join(" "));
        plain.push(`/bp entity place ${st.kind} ${payload} scale=${st.scale.toFixed(1)} yaw=${st.yaw}`);
        status = `Entities > ${st.kind} display · scale ${st.scale.toFixed(1)} · yaw ${st.yaw}°`;
      }
    } else {
      if (st.shape === "cuboid") {
        const r = st.radius;
        lines.push(
          `${token("shape", "/bp selection pos1", activeKey)} ${token("radius", `~-${r} ~ ~-${r}`, activeKey)}`
        );
        lines.push(
          `${token("shape", "/bp selection pos2", activeKey)} ${token("height", `~${r} ~${st.height} ~${r}`, activeKey)}`
        );
        plain.push(`/bp selection pos1 ~-${r} ~ ~-${r}`);
        plain.push(`/bp selection pos2 ~${r} ~${st.height} ~${r}`);
      } else if (st.shape === "sphere") {
        lines.push(
          `${token("shape", "/bp selection sphere", activeKey)} ${token("radius", String(st.radius), activeKey)} at=aim`
        );
        plain.push(`/bp selection sphere ${st.radius} at=aim`);
      } else {
        lines.push(
          `${token("shape", "/bp selection cylinder", activeKey)} ${token("radius", String(st.radius), activeKey)} ${token("height", String(st.height), activeKey)} at=aim`
        );
        plain.push(`/bp selection cylinder ${st.radius} ${st.height} at=aim`);
      }
      const editLine =
        st.action === "hollow"
          ? `${token("action", "/bp edit hollow", activeKey)}`
          : `${token("action", `/bp edit ${st.action}`, activeKey)} ${token("material", st.material, activeKey)}`;
      const editPlain = st.action === "hollow" ? "/bp edit hollow" : `/bp edit ${st.action} ${st.material}`;
      lines.push(editLine);
      plain.push(editPlain);
      status = `Select > ${st.shape} · ${st.action} · ${st.material}`;
    }

    return { html: lines.join("\n"), plain: plain.join("\n"), status };
  }

  function renderVisualSvg(tool, st) {
    if (tool === "maze") {
      const rings = Math.max(2, Math.min(5, Math.round(st.size / 6)));
      const stroke = Math.max(1.5, Math.min(4, st.wallThick * 1.4));
      let inner = "";
      if (st.shape === "rect") {
        for (let i = 0; i < rings; i++) {
          const pad = 16 + i * 13;
          const w = 160 - pad * 2;
          if (w > 12) {
            const dash = st.loops > 0.12 ? `stroke-dasharray="${Math.round(w * 0.72)} 10"` : `stroke-dasharray="${Math.round(w * 0.88)} 8"`;
            inner += `<rect x="${pad}" y="${pad * 0.68}" width="${w}" height="${w * 0.68}" rx="2" fill="none" stroke="currentColor" stroke-width="${stroke}" ${dash} opacity="${0.35 + i * 0.14}"/>`;
          }
        }
      } else {
        const startA = st.shape === "half" ? 180 : st.shape === "quarter" ? 180 : 0;
        const sweep = st.shape === "half" ? 180 : st.shape === "quarter" ? 90 : 350;
        for (let i = 0; i < rings; i++) {
          const r = 16 + i * 11;
          const cx = 80;
          const cy = st.shape === "rect" ? 56 : st.shape === "circle" ? 56 : 84;
          if (st.shape === "circle") {
            inner += `<circle cx="${cx}" cy="${cy}" r="${r}" fill="none" stroke="currentColor" stroke-width="${stroke}" stroke-dasharray="${Math.round(r * 4.5)} ${8 + Math.round(st.loops * 18)}" transform="rotate(${(st.seed + i * 53) % 360} ${cx} ${cy})" opacity="${0.38 + i * 0.14}"/>`;
          } else {
            const a1 = (startA * Math.PI) / 180;
            const a2 = ((startA + sweep) * Math.PI) / 180;
            const x1 = cx + r * Math.cos(a1);
            const y1 = cy + r * Math.sin(a1);
            const x2 = cx + r * Math.cos(a2);
            const y2 = cy + r * Math.sin(a2);
            inner += `<path d="M ${x1.toFixed(1)} ${y1.toFixed(1)} A ${r} ${r} 0 0 1 ${x2.toFixed(1)} ${y2.toFixed(1)}" fill="none" stroke="currentColor" stroke-width="${stroke}" stroke-dasharray="${Math.round(r * 2.1)} 7" opacity="${0.4 + i * 0.14}"/>`;
          }
        }
      }
      const lvlBadge = st.levels > 1 ? `<text x="148" y="18" text-anchor="end" font-size="10" fill="var(--bp-accent)" font-family="var(--md-code-font-family)">${st.levels}F</text>` : "";
      const symLine = st.symX ? `<line x1="80" y1="8" x2="80" y2="104" stroke="var(--bp-accent)" stroke-width="1" stroke-dasharray="3 3"/>` : "";
      return `<svg viewBox="0 0 160 112" class="bp-pg-svg" aria-hidden="true">${symLine}${inner}${lvlBadge}</svg>`;
    }

    if (tool === "sculpt") {
      const sign = st.mode === "lower" ? -1 : 1;
      const amp = st.mode === "flatten" ? 14 : st.mode === "smooth" ? 18 : Math.min(44, st.strength * 3.8);
      const spread = Math.max(22, Math.min(62, st.radius * 2.6));
      const pts = [];
      for (let x = 8; x <= 152; x += 6) {
        const d = Math.abs(x - 80) / spread;
        let h = 0;
        if (d < 1) {
          if (st.falloff === "linear") h = 1 - d;
          else if (st.falloff === "smooth") h = (1 - d * d) * (1 - d * d);
          else h = 0.5 * (1 + Math.cos(Math.PI * d));
        }
        const y = 78 - sign * h * amp;
        pts.push(`${x},${y.toFixed(1)}`);
      }
      const poly = `8,96 ${pts.join(" ")} 152,96`;
      const symLine = st.symX ? `<line x1="80" y1="10" x2="80" y2="98" stroke="var(--bp-accent)" stroke-width="1" stroke-dasharray="3 3"/>` : "";
      return `<svg viewBox="0 0 160 112" class="bp-pg-svg" aria-hidden="true">${symLine}<line x1="8" y1="78" x2="152" y2="78" stroke="currentColor" stroke-opacity="0.2" stroke-dasharray="3 3"/><polygon points="${poly}" fill="var(--bp-accent)" fill-opacity="0.16"/><polyline points="${pts.join(" ")}" fill="none" stroke="var(--bp-accent)" stroke-width="2" stroke-linejoin="round"/><circle cx="80" cy="78" r="${Math.min(34, st.radius * 1.4)}" fill="none" stroke="currentColor" stroke-opacity="0.25" stroke-dasharray="2 3"/></svg>`;
    }

    if (tool === "entity") {
      if (st.kind === "armorstand") {
        const armAngle = Math.max(-90, Math.min(45, st.rightArmX));
        const headShift = (st.headYaw / 60) * 6;
        const arms = st.arms
          ? `<line x1="80" y1="42" x2="58" y2="62" stroke="currentColor" stroke-width="3" stroke-linecap="round"/><g transform="translate(80,42) rotate(${armAngle})"><line x1="0" y1="0" x2="24" y2="12" stroke="var(--bp-accent)" stroke-width="3" stroke-linecap="round"/></g>`
          : "";
        return `<svg viewBox="0 0 160 112" class="bp-pg-svg" aria-hidden="true"><ellipse cx="80" cy="94" rx="34" ry="8" fill="none" stroke="#22c55e" stroke-width="1.5" stroke-opacity="0.7"/><rect x="${72 + headShift}" y="18" width="16" height="16" rx="2" fill="none" stroke="var(--bp-accent)" stroke-width="2"/><line x1="80" y1="34" x2="80" y2="70" stroke="currentColor" stroke-width="3" stroke-linecap="round"/>${arms}<line x1="80" y1="70" x2="72" y2="92" stroke="currentColor" stroke-width="3" stroke-linecap="round"/><line x1="80" y1="70" x2="88" y2="92" stroke="currentColor" stroke-width="3" stroke-linecap="round"/></svg>`;
      }
      const sz = Math.round(22 * Math.min(2.2, st.scale));
      return `<svg viewBox="0 0 160 112" class="bp-pg-svg" aria-hidden="true"><ellipse cx="80" cy="86" rx="40" ry="10" fill="none" stroke="#22c55e" stroke-width="1.5" stroke-opacity="0.65"/><g transform="translate(80,54) rotate(${st.yaw})"><rect x="${-sz / 2}" y="${-sz / 2}" width="${sz}" height="${sz}" rx="3" fill="var(--bp-accent)" fill-opacity="0.18" stroke="var(--bp-accent)" stroke-width="2"/></g></svg>`;
    }

    // select
    const r = Math.max(14, Math.min(40, st.radius * 2.2));
    const h = Math.max(18, Math.min(54, st.height * 2.2));
    const fillOp = st.action === "set" ? "0.2" : "0.05";
    const dash = st.action === "hollow" ? 'stroke-dasharray="4 3"' : "";
    let geom = "";
    if (st.shape === "sphere") {
      geom = `<circle cx="80" cy="56" r="${r}" fill="var(--bp-accent)" fill-opacity="${fillOp}" stroke="var(--bp-accent)" stroke-width="2" ${dash}/><ellipse cx="80" cy="56" rx="${r}" ry="${Math.round(r * 0.35)}" fill="none" stroke="var(--bp-accent)" stroke-width="1" stroke-opacity="0.55"/>`;
    } else if (st.shape === "cylinder") {
      const topY = 56 - h / 2;
      geom = `<rect x="${80 - r}" y="${topY}" width="${r * 2}" height="${h}" fill="var(--bp-accent)" fill-opacity="${fillOp}" stroke="none"/><line x1="${80 - r}" y1="${topY}" x2="${80 - r}" y2="${topY + h}" stroke="var(--bp-accent)" stroke-width="2" ${dash}/><line x1="${80 + r}" y1="${topY}" x2="${80 + r}" y2="${topY + h}" stroke="var(--bp-accent)" stroke-width="2" ${dash}/><ellipse cx="80" cy="${topY}" rx="${r}" ry="9" fill="none" stroke="var(--bp-accent)" stroke-width="2" ${dash}/><ellipse cx="80" cy="${topY + h}" rx="${r}" ry="9" fill="none" stroke="var(--bp-accent)" stroke-width="2" ${dash}/>`;
    } else {
      const topY = 56 - h / 2;
      geom = `<rect x="${80 - r}" y="${topY}" width="${r * 2}" height="${h}" rx="2" fill="var(--bp-accent)" fill-opacity="${fillOp}" stroke="var(--bp-accent)" stroke-width="2" ${dash}/><line x1="80" y1="56" x2="${80 + r + 14}" y2="56" stroke="#ef4444" stroke-width="2"/><line x1="80" y1="56" x2="80" y2="${topY - 12}" stroke="#22c55e" stroke-width="2"/>`;
    }
    return `<svg viewBox="0 0 160 112" class="bp-pg-svg" aria-hidden="true">${geom}</svg>`;
  }

  function syncSliders(root) {
    root.querySelectorAll('input[type="range"]').forEach((sl) => {
      sl.style.setProperty("--attr-min", sl.min || "0");
      sl.style.setProperty("--attr-max", sl.max || "100");
      sl.style.setProperty("--control-value", sl.value);
    });
  }

  function mountPlayground(host) {
    if (host.dataset.bpMounted) return;
    host.dataset.bpMounted = "1";

    const lang = host.dataset.lang === "en" ? "en" : "ko";
    const t = COPY[lang];

    const state = {
      tool: host.dataset.defaultTool || "maze",
      dockFolded: false,
      activeKey: "",
      maze: { shape: "circle", size: 25, levels: 1, corridor: 3, wallThick: 1, wallHeight: 4, loops: 0.15, seed: 42, symX: false, more: false },
      sculpt: { mode: "raise", radius: 16, strength: 9, falloff: "cosine", maskAir: false, aim: true, symX: false, more: false },
      entity: { kind: "armorstand", scale: 1.5, yaw: 15, arms: true, headYaw: -25, rightArmX: -45, more: false },
      select: { shape: "cuboid", action: "walls", radius: 10, height: 12, material: "stone_bricks", more: false },
    };

    let highlightTimer = null;

    function sliderHtml(field, label, val, min, max, step, unit) {
      const display = unit ? `${val}${unit}` : String(val);
      return `
        <div class="bp-pg-field">
          <div class="bp-pg-field-row">
            <label for="bp-pg-${field}-${host._uid}">${escHtml(label)}</label>
            <output class="bp-pg-val">${escHtml(display)}</output>
          </div>
          <input id="bp-pg-${field}-${host._uid}" type="range" data-field="${field}" min="${min}" max="${max}" step="${step}" value="${val}" />
        </div>`;
    }

    function pillsHtml(field, label, items, current) {
      const btns = items
        .map(
          (it) =>
            `<button type="button" class="bp-pg-pill${it.v === current ? " is-active" : ""}" data-pill="${field}" data-val="${escHtml(it.v)}" aria-pressed="${it.v === current}">${escHtml(it.l)}</button>`
        )
        .join("");
      return `<div class="bp-pg-field"><span class="bp-pg-label">${escHtml(label)}</span><div class="bp-pg-pills">${btns}</div></div>`;
    }

    function toggleHtml(field, label, checked) {
      return `
        <label class="bp-pg-toggle">
          <span>${escHtml(label)}</span>
          <input type="checkbox" switch data-toggle="${field}" ${checked ? "checked" : ""} />
        </label>`;
    }

    function renderDockBody() {
      const tool = state.tool;
      const st = state[tool];
      const ct = t[tool];
      let core = "";
      let adv = "";

      if (tool === "maze") {
        core =
          pillsHtml("shape", ct.shape, ct.shapes, st.shape) +
          sliderHtml("size", ct.size, st.size, 9, 45, 2, "") +
          sliderHtml("levels", ct.levels, st.levels, 1, 5, 1, "");
        adv =
          sliderHtml("corridor", ct.corridor, st.corridor, 1, 6, 1, "") +
          sliderHtml("wallThick", ct.wallThick, st.wallThick, 1, 3, 1, "") +
          sliderHtml("wallHeight", ct.wallHeight, st.wallHeight, 2, 10, 1, "") +
          sliderHtml("loops", ct.loops, st.loops, 0, 0.6, 0.05, "") +
          `<div class="bp-pg-seed-row">
             <span class="bp-pg-label">${escHtml(ct.seed)}: <code>${st.seed}</code></span>
             <button type="button" class="bp-pg-mini-btn" data-action="seed">${escHtml(t.newSeed)}</button>
           </div>` +
          toggleHtml("symX", ct.symmetry, st.symX);
      } else if (tool === "sculpt") {
        core =
          pillsHtml("mode", ct.mode, ct.modes, st.mode) +
          sliderHtml("radius", ct.radius, st.radius, 3, 32, 1, "") +
          sliderHtml("strength", ct.strength, st.strength, 1, 15, 1, "");
        adv =
          pillsHtml("falloff", ct.falloff, ct.falloffs, st.falloff) +
          toggleHtml("aim", ct.aim, st.aim) +
          toggleHtml("maskAir", ct.maskAir, st.maskAir) +
          toggleHtml("symX", ct.symmetry, st.symX);
      } else if (tool === "entity") {
        core =
          pillsHtml("kind", ct.kind, ct.kinds, st.kind) +
          (st.kind === "armorstand"
            ? toggleHtml("arms", ct.arms, st.arms) + sliderHtml("yaw", ct.yaw, st.yaw, -180, 180, 15, "°")
            : sliderHtml("scale", ct.scale, st.scale, 0.2, 3.0, 0.1, "×") + sliderHtml("yaw", ct.yaw, st.yaw, -180, 180, 15, "°"));
        adv =
          st.kind === "armorstand"
            ? sliderHtml("headYaw", ct.headYaw, st.headYaw, -60, 60, 5, "°") +
              sliderHtml("rightArmX", ct.rightArmX, st.rightArmX, -90, 45, 5, "°")
            : toggleHtml("arms", ct.arms, st.arms);
      } else {
        core =
          pillsHtml("shape", ct.shape, ct.shapes, st.shape) +
          pillsHtml("action", ct.action, ct.actions, st.action) +
          sliderHtml("radius", ct.radius, st.radius, 4, 24, 1, "");
        adv =
          (st.shape !== "sphere" ? sliderHtml("height", ct.height, st.height, 4, 24, 1, "") : "") +
          pillsHtml("material", ct.material, ct.materials, st.material);
      }

      const moreOpen = Boolean(st.more);
      return `
        <div class="bp-pg-opt-head">
          <span>${escHtml(t.toolOptions)} · <strong>${escHtml(t.tools[tool])}</strong></span>
          <button type="button" class="bp-pg-more-btn" data-action="more" aria-expanded="${moreOpen}">
            <span class="bp-pg-caret${moreOpen ? " is-open" : ""}" aria-hidden="true">▸</span> ${escHtml(t.more)}
          </button>
        </div>
        <div class="bp-pg-core">${core}</div>
        <div class="bp-pg-adv${moreOpen ? " is-open" : ""}" ${moreOpen ? "" : 'aria-hidden="true"'}>
          <div class="bp-pg-adv-inner">${adv}</div>
        </div>`;
    }

    host._uid = Math.random().toString(36).slice(2, 7);

    function renderAll(preserveFocusField) {
      const tool = state.tool;
      const st = state[tool];
      const cmd = buildCommand(tool, st, state.activeKey);
      const isEnt = tool === "entity";
      const presets = t[tool].presets
        .map((p, idx) => `<button type="button" class="bp-pg-preset" data-preset="${idx}">${escHtml(p.label)}</button>`)
        .join("");

      host.innerHTML = `
        <div class="bp-pg-shell${state.dockFolded ? " is-folded" : ""}">
          <div class="bp-pg-dock-wrap">
            <div class="bp-pg-rail" role="tablist" aria-label="Workspace">
              <button type="button" class="bp-pg-rail-btn" data-action="fold" title="${escHtml(state.dockFolded ? t.unfoldDock : t.foldDock)}" aria-expanded="${!state.dockFolded}">
                ${state.dockFolded ? "»" : "«"}
              </button>
              <button type="button" role="tab" class="bp-pg-rail-btn${!isEnt ? " is-active" : ""}" data-tool="maze" aria-selected="${!isEnt}" title="${escHtml(t.railTools)}">
                <span aria-hidden="true">▤</span>
              </button>
              <button type="button" role="tab" class="bp-pg-rail-btn${isEnt ? " is-active" : ""}" data-tool="entity" aria-selected="${isEnt}" title="${escHtml(t.railEntities)}">
                <span aria-hidden="true">◈</span>
              </button>
            </div>
            <aside class="bp-pg-dock" ${state.dockFolded ? 'aria-hidden="true"' : ""}>
              <div class="bp-pg-dock-head">
                <span>${escHtml(isEnt ? t.entitiesTitle : t.dockTitle)}</span>
                <button type="button" class="bp-pg-dock-close" data-action="fold" aria-label="${escHtml(t.foldDock)}">«</button>
              </div>
              <div class="bp-pg-tool-grid" role="tablist" aria-label="Tools">
                ${["maze", "sculpt", "select", "entity"]
                  .map(
                    (k) =>
                      `<button type="button" role="tab" class="bp-pg-tool-btn${tool === k ? " is-active" : ""}" data-tool="${k}" aria-selected="${tool === k}">${escHtml(t.tools[k])}</button>`
                  )
                  .join("")}
              </div>
              <div class="bp-pg-dock-body">${renderDockBody()}</div>
            </aside>
          </div>

          <div class="bp-pg-cli">
            <div class="bp-pg-cli-head">
              <span class="bp-sym-badge bp-sym-badge--cli">${escHtml(t.cliTitle)}</span>
              <button type="button" class="bp-pg-copy" data-action="copy">${escHtml(t.copy)}</button>
            </div>
            <p class="bp-pg-cli-hint">${escHtml(t.cliHint)}</p>
            <div class="bp-pg-preview-row">
              <pre class="bp-pg-code"><code>${cmd.html}</code></pre>
              <div class="bp-pg-visual">${renderVisualSvg(tool, st)}</div>
            </div>
            <div class="bp-pg-presets">
              <span class="bp-pg-presets-label">${escHtml(t.presetsLabel)}</span>
              <div class="bp-pg-presets-list">${presets}</div>
            </div>
            <div class="bp-pg-statusbar">
              <span class="bp-pg-status-dot" aria-hidden="true"></span>
              <span class="bp-pg-status-label">${escHtml(t.statusPrefix)}:</span>
              <code>${escHtml(cmd.status)}</code>
            </div>
          </div>
        </div>`;

      syncSliders(host);
      if (preserveFocusField) {
        const el = host.querySelector(`[data-field="${preserveFocusField}"]`);
        if (el) el.focus({ preventScroll: true });
      }
    }

    function updateOutputsOnly(activeKey) {
      state.activeKey = activeKey || "";
      const cmd = buildCommand(state.tool, state[state.tool], state.activeKey);
      const codeEl = host.querySelector(".bp-pg-code code");
      if (codeEl) codeEl.innerHTML = cmd.html;
      const visEl = host.querySelector(".bp-pg-visual");
      if (visEl) visEl.innerHTML = renderVisualSvg(state.tool, state[state.tool]);
      const stEl = host.querySelector(".bp-pg-statusbar code");
      if (stEl) stEl.textContent = cmd.status;
      syncSliders(host);

      clearTimeout(highlightTimer);
      if (activeKey) {
        highlightTimer = setTimeout(() => {
          state.activeKey = "";
          const fresh = buildCommand(state.tool, state[state.tool], "");
          const c = host.querySelector(".bp-pg-code code");
          if (c) c.innerHTML = fresh.html;
        }, 900);
      }
    }

    host.addEventListener("click", (e) => {
      const btn = e.target.closest("button");
      if (!btn || !host.contains(btn)) return;

      if (btn.dataset.action === "fold") {
        state.dockFolded = !state.dockFolded;
        const shell = host.querySelector(".bp-pg-shell");
        if (shell) shell.classList.toggle("is-folded", state.dockFolded);
        const dock = host.querySelector(".bp-pg-dock");
        if (dock) dock.setAttribute("aria-hidden", String(state.dockFolded));
        const railFold = host.querySelector('.bp-pg-rail [data-action="fold"]');
        if (railFold) {
          railFold.textContent = state.dockFolded ? "»" : "«";
          railFold.setAttribute("aria-expanded", String(!state.dockFolded));
          railFold.title = state.dockFolded ? t.unfoldDock : t.foldDock;
        }
        return;
      }

      if (btn.dataset.action === "more") {
        const st = state[state.tool];
        st.more = !st.more;
        const adv = host.querySelector(".bp-pg-adv");
        const caret = btn.querySelector(".bp-pg-caret");
        btn.setAttribute("aria-expanded", String(st.more));
        if (adv) {
          adv.classList.toggle("is-open", st.more);
          if (st.more) adv.removeAttribute("aria-hidden");
          else adv.setAttribute("aria-hidden", "true");
        }
        if (caret) caret.classList.toggle("is-open", st.more);
        return;
      }

      if (btn.dataset.action === "seed") {
        state.maze.seed = Math.floor(10 + Math.random() * 899);
        const seedCode = host.querySelector(".bp-pg-seed-row code");
        if (seedCode) seedCode.textContent = String(state.maze.seed);
        updateOutputsOnly("seed");
        return;
      }

      if (btn.dataset.action === "copy") {
        const cmd = buildCommand(state.tool, state[state.tool], "");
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

      if (btn.dataset.tool) {
        state.tool = btn.dataset.tool;
        state.dockFolded = false;
        state.activeKey = "cmd";
        renderAll();
        return;
      }

      if (btn.dataset.pill) {
        const field = btn.dataset.pill;
        state[state.tool][field] = btn.dataset.val;
        state.activeKey = field;
        renderAll();
        return;
      }

      if (btn.dataset.preset !== undefined) {
        const preset = t[state.tool].presets[Number(btn.dataset.preset)];
        if (preset) {
          Object.assign(state[state.tool], preset.state);
          state.dockFolded = false;
          state.activeKey = "";
          renderAll();
        }
      }
    });

    host.addEventListener("input", (e) => {
      const inp = e.target;
      if (!inp.dataset || !inp.dataset.field) return;
      const field = inp.dataset.field;
      const raw = Number(inp.value);
      state[state.tool][field] = raw;
      const out = inp.closest(".bp-pg-field")?.querySelector(".bp-pg-val");
      if (out) {
        const unit = field === "yaw" || field === "headYaw" || field === "rightArmX" ? "°" : field === "scale" ? "×" : "";
        out.textContent = `${raw}${unit}`;
      }
      updateOutputsOnly(field);
    });

    host.addEventListener("change", (e) => {
      const inp = e.target;
      if (!inp.dataset || !inp.dataset.toggle) return;
      const field = inp.dataset.toggle;
      state[state.tool][field] = Boolean(inp.checked);
      updateOutputsOnly(field);
    });

    renderAll();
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
