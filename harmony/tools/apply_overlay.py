#!/usr/bin/env python3
"""Merge into an official empty DevEco ArkTS Stage project; reject conflicts.

Default dry run. Writes only with --apply. A JSON5 parser is optional; ordinary
JSON also accepted. If the template uses other JSON5 syntax, install json5 via
your normal approved Python environment or perform the documented manual merge.
"""
import argparse, json, shutil
from pathlib import Path

BASE = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('project', type=Path)
parser.add_argument('--apply', action='store_true')
args = parser.parse_args()
project = args.project.resolve()
module_path = project / 'entry/src/main/module.json5'
pages_path = project / 'entry/src/main/resources/base/profile/main_pages.json'
if not (project / 'AppScope/app.json5').is_file() or not module_path.is_file() or not pages_path.is_file():
    raise SystemExit('Create an Empty Ability ArkTS Stage project first (entry module).')
def load(path):
    try:
        return json.loads(path.read_text())
    except json.JSONDecodeError:
        try:
            import json5
        except ImportError:
            raise SystemExit(f'{path} is not strict JSON: use python json5 or the manual merge in README.')
        return json5.loads(path.read_text())
module_doc = load(module_path)
pages_doc = load(pages_path)
module = module_doc['module']
extensions = module.setdefault('extensionAbilities', [])
fragment = json.loads((BASE / 'extension-fragment.json').read_text())
for existing in extensions:
    if existing.get('name') == fragment['name'] and existing != fragment:
        raise SystemExit('Input-method extension name conflict. No changes made.')
if fragment not in extensions:
    extensions.append(fragment)
page = 'pages/LumiaKeyboard'
if page not in pages_doc['src']:
    pages_doc['src'].append(page)
pairs = [(p, project / p.relative_to(BASE / 'overlay')) for p in (BASE/'overlay').rglob('*') if p.is_file()]
conflicts = [str(dst) for src,dst in pairs if dst.exists() and src.read_bytes() != dst.read_bytes()]
if conflicts:
    raise SystemExit('Overlay conflicts; no changes made:\n' + '\n'.join(conflicts))
print(f'{len(pairs)} files; merge entry module extension and page profile; no signing changes.')
if not args.apply:
    print('Dry run only. Rerun with --apply after review.')
else:
    for src,dst in pairs:
        if not dst.exists():
            dst.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(src,dst)
    for file, data in [(module_path,module_doc),(pages_path,pages_doc)]:
        backup = file.with_name(file.name + '.lumia-before')
        if not backup.exists():
            shutil.copyfile(file,backup)
        file.write_text(json.dumps(data, indent=2, ensure_ascii=False)+'\n')
    print('Overlay applied. Original template configs backed up locally; now use DevEco Build.')
