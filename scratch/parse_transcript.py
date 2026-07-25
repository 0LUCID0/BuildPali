import json
import os

log_path = r"C:\Users\kjm28\.gemini\antigravity\brain\fbd7da08-f291-4b5a-afc8-203804883c65\.system_generated\logs\transcript.jsonl"

if os.path.exists(log_path):
    with open(log_path, "r", encoding="utf-8") as f:
        step_idx = 0
        for line in f:
            try:
                data = json.loads(line)
                step_idx = data.get("step_index", step_idx + 1)
                stype = data.get("type", "")
                if stype == "USER_INPUT":
                    content = data.get("content", "")
                    print(f"--- [Step {step_idx}] USER_INPUT ---")
                    print(content[:300])
                elif stype == "PLANNER_RESPONSE":
                    tool_calls = data.get("tool_calls", [])
                    for tc in tool_calls:
                        name = tc.get("name", "")
                        args = tc.get("args", {})
                        if name in ["replace_file_content", "multi_replace_file_content", "write_to_file"]:
                            target = args.get("TargetFile", "")
                            desc = args.get("Description", "")
                            print(f"[Step {step_idx}] EDIT: {target} | {desc}")
            except Exception as e:
                pass
