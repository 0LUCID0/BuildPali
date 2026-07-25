import json
import os

log_path = r"C:\Users\kjm28\.gemini\antigravity\brain\fbd7da08-f291-4b5a-afc8-203804883c65\.system_generated\logs\transcript_full.jsonl"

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
                    print(f"=== [Step {step_idx}] USER_INPUT ===")
                    print(content[:500])
                    print()
            except Exception as e:
                pass
