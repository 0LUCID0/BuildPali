#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
venv_root="$repo_root/.venv"
python_exe="$venv_root/bin/python"

if [[ ! -x "$python_exe" ]]; then
  python3 -m venv "$venv_root"
fi

"$python_exe" -m pip install --upgrade pip
"$python_exe" -m pip install -r "$repo_root/ml/requirements.txt"
"$python_exe" -m pip install -e "$repo_root/ml"

echo "ML environment ready at $venv_root"
echo "Next: source .venv/bin/activate and run python -m buildpali_ml.preprocess"
