import os
import shutil
import time

repo_root = r"c:\Users\kjm28\아무거나\Workspace\projects\buildpali"
timestamp = int(time.time())

for root, dirs, files in os.walk(repo_root):
    if "build" in dirs and not root.endswith(".gradle"):
        build_dir = os.path.join(root, "build")
        old_dir = os.path.join(root, f"build_old_{timestamp}")
        try:
            os.rename(build_dir, old_dir)
            os.makedirs(build_dir, exist_ok=True)
            print(f"✅ Renamed {build_dir} -> {old_dir}")
        except Exception as e:
            print(f"⚠️ Could not rename {build_dir}: {e}")
