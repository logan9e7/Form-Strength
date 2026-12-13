#!/usr/bin/env python3
"""Package the frozen iOS interface independently of Android release changes."""
from pathlib import Path
import shutil
import hashlib
import json
root = Path(__file__).resolve().parent.parent
baseline = json.loads((root / 'tests/ios-baseline.json').read_text())
expected_web = {name for name in baseline['sha256'] if name.startswith('ios/frozen-web/')}
actual_web = {p.relative_to(root).as_posix() for p in (root / 'ios/frozen-web').rglob('*') if p.is_file()}
if actual_web != expected_web:
    raise SystemExit('Frozen iOS asset inventory changed')
for name, expected in baseline['sha256'].items():
    if hashlib.sha256((root / name).read_bytes()).hexdigest() != expected:
        raise SystemExit('Frozen iOS baseline changed: ' + name)
out = root / 'ios/FormStrength/Web'
if out.exists():
    shutil.rmtree(out)
shutil.copytree(root / 'ios/frozen-web', out)
print('Prepared frozen iOS bundled Web resources')
