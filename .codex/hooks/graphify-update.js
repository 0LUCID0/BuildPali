// PostToolUse (Write|Edit), async: keeps graphify-out/ current after code edits (.agents/rules/graphify.md).
// One run at a time: a run in progress takes a "dirty" mark and runs once more when it ends.
const fs = require("fs");
const os = require("os");
const path = require("path");
const { spawnSync } = require("child_process");

const CODE = /\.(java|kts|kt|py|js|ts)$/i;

let raw = "";
process.stdin.on("data", d => (raw += d));
process.stdin.on("end", () => {
  let input;
  try { input = JSON.parse(raw); } catch { process.exit(0); }
  const file = (input.tool_input && input.tool_input.file_path) || "";
  const root = process.env.CLAUDE_PROJECT_DIR || input.cwd || process.cwd();
  if (!CODE.test(file) || /[\\/](build|\.claude|graphify-out)[\\/]/.test(file)) process.exit(0);
  const exe = path.join(os.homedir(), ".gemini", "tools", "graphify-venv", "Scripts", "graphify.exe");
  if (!fs.existsSync(exe) || !fs.existsSync(path.join(root, "graphify-out"))) process.exit(0);

  const lock = path.join(os.tmpdir(), "buildpali-graphify.lock");
  const dirty = lock + ".dirty";
  try { fs.mkdirSync(lock); } catch {
    // someone is running; a lock older than 10 minutes is stale
    try { if (Date.now() - fs.statSync(lock).mtimeMs < 600000) { fs.writeFileSync(dirty, ""); process.exit(0); } } catch {}
    try { fs.rmdirSync(lock); fs.mkdirSync(lock); } catch { process.exit(0); }
  }
  try {
    do {
      try { fs.unlinkSync(dirty); } catch {}
      spawnSync(exe, ["update", "."], { cwd: root, env: { ...process.env, PYTHONUTF8: "1" }, stdio: "ignore", timeout: 300000 });
    } while (fs.existsSync(dirty));
  } finally {
    try { fs.rmdirSync(lock); } catch {}
  }
  process.exit(0);
});
