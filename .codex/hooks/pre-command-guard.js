// PreToolUse (Bash|PowerShell): refuses two things before they run.
//  1. Killing language_server.exe (AGENTS.md: IDE language servers must keep running).
//  2. A git commit that would carry a .jar other than gradle-wrapper.jar, or a secrets file.
//     The repo is public; a paid Axiom jar once got into the history (cut out 2026-09-12).
const { execFileSync } = require("child_process");

function deny(reason) {
  process.stdout.write(JSON.stringify({
    hookSpecificOutput: { hookEventName: "PreToolUse", permissionDecision: "deny", permissionDecisionReason: reason }
  }));
  process.exit(0);
}

let raw = "";
process.stdin.on("data", d => (raw += d));
process.stdin.on("end", () => {
  let input;
  try { input = JSON.parse(raw); } catch { process.exit(0); }
  const cmd = String((input.tool_input && input.tool_input.command) || "");
  const cwd = input.cwd || process.cwd();

  // 1. language server
  if (/language_server/i.test(cmd) &&
      /\b(taskkill|stop-process|spps|kill|pkill|killall)\b|\.kill\(\)|wmic\b.*\bdelete\b/i.test(cmd)) {
    deny("Blocked by hook: AGENTS.md forbids killing language_server.exe or IDE language servers. " +
         "For build/ file locks, stop Gradle daemons (gradlew --stop) and force-remove build dirs instead.");
  }

  // 2. commits
  if (!/\bgit\b[^\n|;&]*\bcommit\b/.test(cmd)) process.exit(0);
  const git = args => {
    try { return execFileSync("git", args, { cwd, encoding: "utf8", stdio: ["ignore", "pipe", "ignore"] }); }
    catch { return ""; }
  };
  const files = new Set(git(["diff", "--cached", "--name-only"]).split("\n").filter(Boolean));
  // `git commit -a` / `git add -A && git commit` / `git add . && ...` would also take working-tree changes
  const addsAll = /\bcommit\b[^\n|;&]*\s-(a|[a-z]*a[a-z]*)\b|--all\b|\bgit\s+add\s+(-A|--all|\.)(\s|$)/.test(cmd);
  if (addsAll) {
    git(["status", "--porcelain", "--untracked-files=all"]).split("\n").filter(Boolean)
      .forEach(l => files.add(l.slice(3).replace(/^.* -> /, "").replace(/^"|"$/g, "")));
  }
  // paths named in the command itself (git add foo.jar && git commit)
  (cmd.match(/[^\s"'`;&|]*(\.(jar|token)|\.env(\.[\w-]+)?|secrets\.properties)(?=[\s"'`;&|)]|$)/gi) || [])
    .forEach(p => files.add(p));

  const bad = [...files].filter(f => {
    const name = f.split(/[\\/]/).pop().toLowerCase();
    if (name.endsWith(".jar")) return name !== "gradle-wrapper.jar";
    return name === ".env" || name.startsWith(".env.") && !name.endsWith(".example") ||
           name.endsWith(".token") || name === "secrets.properties";
  });
  if (bad.length) {
    deny("Blocked by hook: this commit would include files that must not reach the public repo:\n  " +
         bad.join("\n  ") + "\nUnstage them (git restore --staged <file>) and commit again. " +
         "Only gradle-wrapper.jar may be committed; paid or third-party jars stay local.");
  }
  process.exit(0);
});
