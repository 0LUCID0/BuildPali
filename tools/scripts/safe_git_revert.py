"""
Safe Git Revert Script
======================
Safely revert workspace changes to a target commit or HEAD without risking loss of
uncommitted changes or untracked files.

How it works:
1. Creates a backup stash and lightweight backup branch (backup-revert-<timestamp>)
   including ALL uncommitted changes and untracked files.
2. Performs the revert/checkout operation to target.
3. Prints instructions on how to restore from the backup if needed.

Usage:
    python tools/scripts/safe_git_revert.py [--target <commit_hash_or_HEAD>] [--hard]
"""
import argparse
import os
import subprocess
import sys
from datetime import datetime

def run_cmd(cmd, cwd=None, check=True):
    res = subprocess.run(cmd, shell=True, capture_output=True, text=True, cwd=cwd)
    if check and res.returncode != 0:
        print(f"[FAIL] Command failed: {cmd}\n{res.stderr.strip()}")
        sys.exit(res.returncode)
    return res.stdout.strip(), res.returncode

def main():
    parser = argparse.ArgumentParser(description="Safely revert git working directory changes with backup.")
    parser.add_argument("--target", default="HEAD", help="Target commit or branch to revert to (default: HEAD)")
    parser.add_argument("--path", default=".", help="Path scope to revert (default: entire repo '.')")
    parser.add_argument("--dry-run", action="store_true", help="Show what would be backed up without executing revert")
    args = parser.parse_args()

    repo_root, _ = run_cmd("git rev-parse --show-toplevel")
    os.chdir(repo_root)

    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    backup_branch = f"backup-revert-{timestamp}"

    print("=" * 80)
    print("SAFE GIT REVERT UTILITY")
    print("=" * 80)
    print(f"Repo Root: {repo_root}")
    print(f"Target:    {args.target}")
    print(f"Path:      {args.path}")

    # Check for uncommitted / untracked changes
    status_out, _ = run_cmd("git status --porcelain")
    if not status_out:
        print("\n[OK] Working tree is clean. No uncommitted changes to back up.")
        if args.target != "HEAD":
            print(f"\nChecking out target: {args.target}")
            if not args.dry_run:
                run_cmd(f"git checkout {args.target} -- {args.path}")
            print("[OK] Checkout complete.")
        return

    print(f"\n[INFO] Uncommitted/untracked changes detected ({len(status_out.splitlines())} files).")
    print(f"[INFO] Creating backup branch: {backup_branch}")

    if not args.dry_run:
        # 1. Stage all untracked and modified files into a temporary stash
        run_cmd("git add -A")
        stash_sha, _ = run_cmd(f"git stash create \"Backup before revert at {timestamp}\"")
        
        if stash_sha:
            # Create backup branch pointing to stash commit
            run_cmd(f"git branch {backup_branch} {stash_sha}")
            print(f"[OK] Backup branch created successfully: {backup_branch} (commit: {stash_sha[:8]})")
        else:
            # Fallback branch creation from HEAD
            run_cmd(f"git stash push --include-untracked -m \"Backup before revert at {timestamp}\"")
            run_cmd(f"git branch {backup_branch}")
            print(f"[OK] Backup branch created via stash: {backup_branch}")
        
        # Unstage files to leave clean state before revert
        run_cmd("git reset")

        # Perform safe revert
        print(f"\n[INFO] Reverting path '{args.path}' to target '{args.target}'...")
        run_cmd(f"git checkout {args.target} -- {args.path}")
        run_cmd(f"git clean -fd {args.path}")

        print("\n" + "=" * 80)
        print("[OK] SAFE REVERT COMPLETE!")
        print("=" * 80)
        print(f"If you ever need to restore your pre-revert changes, run:")
        print(f"  git checkout {backup_branch}")
        print(f"  -- OR --")
        print(f"  git cherry-pick {backup_branch}")
        print("=" * 80)
    else:
        print(f"\n[DRY-RUN] Would create backup branch '{backup_branch}' and revert '{args.path}' to '{args.target}'.")

if __name__ == "__main__":
    main()
