import os
import shutil
import time

repo_root = r"c:\Users\kjm28\아무거나\Workspace\projects\buildpali"

for root, dirs, files in os.walk(repo_root):
    for d in list(dirs):
        if d.startswith("build_old_"):
            full_path = os.path.join(root, d)
            try:
                shutil.rmtree(full_path, ignore_errors=True)
                print(f"Cleaned temporary build dir: {full_path}")
            except Exception:
                pass
