import re, json, sys, os
root = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
java_root = os.path.join(root, 'core', 'mod-fabric-1_21_1', 'src', 'main', 'java')
lang_file = os.path.join(root, 'core', 'mod-fabric-1_21_1', 'src', 'main', 'resources', 'assets', 'buildpali-core', 'lang', 'en_us.json')
out_file = os.path.join(os.path.dirname(__file__), 'missing_keys.json')

if not os.path.isdir(java_root):
    print('JAVA_SRC_MISSING', java_root); sys.exit(1)
if not os.path.isfile(lang_file):
    print('LANG_FILE_MISSING', lang_file); sys.exit(1)

msg_re = re.compile(r'msg\(\s*\"([^\"]+)\"')
used = set()
for dirpath, dirs, files in os.walk(java_root):
    for f in files:
        if f.endswith('.java'):
            p = os.path.join(dirpath, f)
            try:
                s = open(p, 'r', encoding='utf-8').read()
            except:
                try:
                    s = open(p, 'r', encoding='latin-1').read()
                except:
                    continue
            for m in msg_re.finditer(s):
                used.add(m.group(1))

lang_text = open(lang_file, 'r', encoding='utf-8').read()
key_re = re.compile(r'"([^"\\]+)"\s*:')
defined = set(k.group(1) for k in key_re.finditer(lang_text))
missing = sorted(k for k in used if k not in defined)

out = {'used_count': len(used), 'defined_count': len(defined), 'missing_count': len(missing), 'missing': missing}
open(out_file, 'w', encoding='utf-8').write(json.dumps(out, indent=2, ensure_ascii=False))
print('WROTE', out_file)
print(json.dumps(out, ensure_ascii=False))

