#!/usr/bin/env bash
set -euo pipefail
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
ENV_FILE="${ENV_FILE:-/etc/wedding-platform/wedding-platform.env}"
export JAVA_HOME="${WEDDING_JAVA_HOME:-/opt/java/jdk17}"
export PATH="$JAVA_HOME/bin:$PATH"
cd "$ROOT_DIR/wedding-server"
# Parse values without executing shell substitutions or printing secrets.
exec python3 - "$ENV_FILE" "$@" <<'PY'
import os
from pathlib import Path
import shlex
import sys

env = os.environ.copy()
for line in Path(sys.argv[1]).read_text(encoding="utf-8").splitlines():
    if not line.strip() or line.lstrip().startswith('#') or '=' not in line:
        continue
    key, value = line.split('=', 1)
    # Restrict the migration process to storage configuration from this file.
    if key.startswith('COS_') or key == 'STORAGE_ROOT':
        parsed = shlex.split(value, comments=True)
        env[key] = parsed[0] if parsed else ''
args = ['./gradlew', 'migrateMediaToCos',
        '-PstorageRoot=' + env.get('STORAGE_ROOT', '/home/apps/wedding-platform/storage'), '--console=plain']
if sys.argv[2:] == ['--verify']:
    args.append('-PverifyOnly')
elif sys.argv[2:] == ['--brand-assets']:
    args = ['./gradlew', 'syncBrandAssetsToCos', '--console=plain']
elif sys.argv[2:]:
    raise SystemExit('Usage: migrate-media-to-cos.sh [--verify|--brand-assets]')
os.execvpe(args[0], args, env)
PY
