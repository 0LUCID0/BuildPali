// PostToolUse (Write|Edit): fast single-file versions of the repo's guards, so a slip shows up at once
// instead of at `./gradlew check`. Reports to Claude; never undoes the edit.
//  - checkLogging   : System.out/err, printStackTrace, java.util.logging in main/client sources
//  - checkUiSymbols : unicode-font symbols/emoji in GUI string literals and gui en/ko lang values
//  - lang files     : JSON must parse, en_us and ko_kr must hold the same keys
// The gradle tasks in build.gradle.kts stay the source of truth; keep these regexes in step with them.
const fs = require("fs");
const path = require("path");

let raw = "";
process.stdin.on("data", d => (raw += d));
process.stdin.on("end", () => {
  let input;
  try { input = JSON.parse(raw); } catch { process.exit(0); }
  const file = (input.tool_input && input.tool_input.file_path) || (input.tool_response && input.tool_response.filePath);
  if (!file || !fs.existsSync(file)) process.exit(0);
  const p = file.replace(/\\/g, "/");
  const root = (process.env.CLAUDE_PROJECT_DIR || input.cwd || "").replace(/\\/g, "/");
  const rel = root && p.toLowerCase().startsWith(root.toLowerCase() + "/") ? p.slice(root.length + 1) : p;
  const problems = [];

  const guiDir = "gui/mod-fabric-1_21_1/";
  const isJava = p.endsWith(".java") && /\/src\/(main|client)\/java\//.test(p);
  const langMatch = p.match(/\/assets\/(buildpali(?:-core)?)\/lang\/(en_us|ko_kr)\.json$/);

  // --- UI symbol check (mirrors checkUiSymbols) ---
  let allowed = null;
  const loadAllowed = () => {
    if (allowed) return allowed;
    try {
      const t = fs.readFileSync(path.join(root, guiDir, "src/main/resources/assets/buildpali/bench/latin_font_symbols.txt"), "utf8").trim();
      allowed = new Set([...t].map(c => c.codePointAt(0)));
    } catch { allowed = new Set(); }
    return allowed;
  };
  const hangul = c => (c >= 0xac00 && c <= 0xd7a3) || (c >= 0x3130 && c <= 0x318f) || (c >= 0x1100 && c <= 0x11ff);
  const okBmp = new Set([0x2605, 0x2606, 0x270e]);
  const emoji = c => (c >= 0x1f000 && c <= 0x1faff) || c === 0xfe0f || c === 0x20e3 || c === 0x200d ||
    (c >= 0x231a && c <= 0x231b) || c === 0x2328 || c === 0x23cf || (c >= 0x23e9 && c <= 0x23fa) ||
    [0x24c2, 0x2b50, 0x2b55, 0x3030, 0x303d, 0x3297, 0x3299, 0x2139].includes(c) ||
    (c >= 0x2600 && c <= 0x27bf && !okBmp.has(c));
  const badChars = s => [...s].filter(ch => {
    const c = ch.codePointAt(0);
    return emoji(c) || (c >= 0x250 && !hangul(c) && !loadAllowed().has(c) && c !== 0xfeff);
  }).join("");

  if (isJava) {
    const lines = fs.readFileSync(file, "utf8").split(/\r?\n/);
    const isComment = l => { const t = l.trim(); return t.startsWith("*") || t.startsWith("//") || t.startsWith("/*"); };
    // logging
    if (!p.endsWith("/LauncherWrapper.java")) {
      const bad = /System\.(out|err)\.print|\.printStackTrace\(|java\.util\.logging/;
      lines.forEach((l, i) => { if (!isComment(l) && bad.test(l)) problems.push(`${rel}:${i + 1}: log through SLF4J (checkLogging): ${l.trim()}`); });
    }
    // UI symbols in GUI Java
    if (rel.startsWith(guiDir) && !p.includes("/client/util/testing/") && !p.endsWith("/OmniChatManager.java")) {
      const lit = /"((?:[^"\\]|\\.)*)"/g;
      lines.forEach((l, i) => {
        if (isComment(l)) return;
        for (const m of l.matchAll(lit)) {
          const b = badChars(m[1]);
          if (b) problems.push(`${rel}:${i + 1}: unicode-font symbols in GUI text (checkUiSymbols): ${b}`);
        }
      });
    }
  }

  if (langMatch) {
    const read = f => JSON.parse(fs.readFileSync(f, "utf8").replace(/^﻿/, ""));
    let data;
    try { data = read(file); } catch (e) { problems.push(`${rel}: invalid JSON: ${e.message}`); }
    if (data) {
      const otherName = langMatch[2] === "en_us" ? "ko_kr" : "en_us";
      const other = path.join(path.dirname(file), otherName + ".json");
      if (fs.existsSync(other)) {
        try {
          const o = read(other);
          const onlyHere = Object.keys(data).filter(k => !(k in o));
          const onlyThere = Object.keys(o).filter(k => !(k in data));
          const fmt = a => a.slice(0, 15).join(", ") + (a.length > 15 ? ` ... (+${a.length - 15})` : "");
          if (onlyHere.length) problems.push(`${rel}: ${onlyHere.length} key(s) missing from ${otherName}.json: ${fmt(onlyHere)}`);
          if (onlyThere.length) problems.push(`${rel}: ${onlyThere.length} key(s) in ${otherName}.json missing here: ${fmt(onlyThere)}`);
        } catch (e) { problems.push(`${otherName}.json: invalid JSON: ${e.message}`); }
      }
      if (langMatch[1] === "buildpali") {
        for (const [k, v] of Object.entries(data)) {
          const b = typeof v === "string" ? badChars(v) : "";
          if (b) problems.push(`${rel} ${k}: unicode-font symbols in GUI text (checkUiSymbols): ${b}`);
        }
      }
    }
  }

  if (problems.length) {
    const shown = problems.slice(0, 30);
    if (problems.length > 30) shown.push(`... and ${problems.length - 30} more`);
    process.stdout.write(JSON.stringify({
      hookSpecificOutput: {
        hookEventName: "PostToolUse",
        additionalContext: "Repo guard (post-edit hook) found problems in the file just edited:\n" + shown.join("\n")
      }
    }));
  }
  process.exit(0);
});
