#!/usr/bin/env python3
import re
from pathlib import Path

root = Path(__file__).resolve().parents[2]


def normalize_project_name(name: str) -> str:
    name = name.strip().replace('\\', ':').replace('/', ':')
    if name in {'.', ':.', ''}:
        return ':'
    if not name.startswith(':'):
        name = ':' + name
    while '::' in name:
        name = name.replace('::', ':')
    return name

# collect project includes from settings.gradle.kts
settings = root / 'settings.gradle.kts'
projects = set()
if settings.exists():
    text = settings.read_text(encoding='utf-8')
    for m in re.finditer(r"include\(([^)]+)\)", text):
        inside = m.group(1)
        # include can be multiple, split by comma
        for part in inside.split(','):
            part = part.strip().strip('"').strip("'")
            if part:
                projects.add(normalize_project_name(part))

# fallback: find folders with build.gradle(.kts)
if not projects:
    for p in root.rglob('build.gradle*'):
        rel = p.parent.relative_to(root)
        projects.add(normalize_project_name(str(rel)))

# parse dependencies
edges = []
pattern = re.compile(r'(api|implementation|compileOnly|compile|runtimeOnly|modImplementation|modRuntimeOnly|testImplementation)\s*\(\s*project\(([\'\"])(:[^)"\']+)\2\)\s*\)')
for p in root.rglob('build.gradle*'):
    try:
        txt = p.read_text(encoding='utf-8')
    except Exception:
        continue
    for i, line in enumerate(txt.splitlines(), start=1):
        for m in pattern.finditer(line):
            cfg, _, dep = m.groups()
            from_proj = normalize_project_name(str(p.parent.relative_to(root)))
            dep = normalize_project_name(dep)
            edges.append((from_proj, dep, cfg, str(p), i))

# build graph
nodes = set([e[0] for e in edges] + [e[1] for e in edges])
# include projects from settings
nodes |= projects
adj = {n: [] for n in nodes}
for a,b,c,f,i in edges:
    adj.setdefault(a, []).append((b,c,f,i))

# detect cycles using DFS
visited = {}
cycles = []
seen_cycles = set()


def canonical_cycle(cycle):
    # cycle form: [a, b, c, a]
    base = cycle[:-1]
    if not base:
        return tuple(cycle)
    rotations = []
    for i in range(len(base)):
        rotated = base[i:] + base[:i]
        rotations.append(tuple(rotated + [rotated[0]]))
    return min(rotations)

def dfs(u, path):
    visited[u] = 1
    path.append(u)
    for v, _, _, _ in adj.get(u, []):
        if visited.get(v,0) == 0:
            dfs(v, path)
        elif visited.get(v,0) == 1:
            # found cycle
            try:
                idx = path.index(v)
                cyc = path[idx:] + [v]
            except ValueError:
                cyc = [v, u, v]
            key = canonical_cycle(cyc)
            if key not in seen_cycles:
                seen_cycles.add(key)
                cycles.append(cyc)
    path.pop()
    visited[u] = 2

for n in list(nodes):
    if visited.get(n,0) == 0:
        dfs(n, [])

# print report
print('Root:', root)
print('\nProjects from settings (detected):')
for p in sorted(projects):
    print(' ', p)
print('\nAll nodes seen:')
for n in sorted(nodes):
    print(' ', n)

print('\nEdges:')
for a,b,c,f,i in edges:
    print(f' {a} -[{c}]-> {b}    ({f}:{i})')

if cycles:
    print('\nCycles detected:')
    for cyc in cycles:
        print('  -> '.join(cyc))
else:
    print('\nNo cycles detected')

# exit code non-zero if cycles
if cycles:
    exit(2)
else:
    exit(0)

