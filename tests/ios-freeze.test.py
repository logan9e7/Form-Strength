"""Prove frozen iOS sources and packaged interface retain their baseline bytes."""
from pathlib import Path
import hashlib
import json
import subprocess
root = Path(__file__).resolve().parent.parent
baseline = json.loads((root / 'tests/ios-baseline.json').read_text())
tracked_ios = set(subprocess.check_output(['git', 'ls-files', 'ios'], cwd=root, text=True).splitlines())
expected_ios = set(baseline['sha256'])
assert tracked_ios == expected_ios, 'Tracked iOS source or asset inventory changed'
for name, expected in baseline['sha256'].items():
    assert hashlib.sha256((root / name).read_bytes()).hexdigest() == expected, name
subprocess.run(['python3', 'scripts/prepare-ios.py'], cwd=root, check=True)
frozen = root / 'ios/frozen-web'
output = root / 'ios/FormStrength/Web'
def contents(folder):
    return {str(p.relative_to(folder)): p.read_bytes() for p in folder.rglob('*') if p.is_file()}
assert contents(frozen) == contents(output), 'Packaged iOS interface changed'
print('iOS source and packaged Web baseline equivalence passed')
