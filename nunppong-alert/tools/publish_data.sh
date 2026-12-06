#!/usr/bin/env bash
# 최신 카메라 데이터를 GitHub 릴리스(data-latest)에 올린다. 앱이 여기서 받아 간다 (DataUpdater).
# 올리는 것: cameras.grid.txt.gz (약 3MB), version.json (지문·개수·날짜)
# 사용: GH_TOKEN 이 있는 곳(워크플로)에서  bash tools/publish_data.sh
set -euo pipefail
cd "$(dirname "$0")/.."
GRID=app/src/main/assets/cameras.grid.txt
OUT=$(mktemp -d)
gzip -9 -n -c "$GRID" > "$OUT/cameras.grid.txt.gz"
SHA=$(sha256sum "$GRID" | cut -d' ' -f1)
COUNT=$(grep -c '^C ' "$GRID")
DATE=$(TZ=Asia/Seoul date +%Y-%m-%d)
printf '{"sha256":"%s","count":%s,"updated":"%s"}\n' "$SHA" "$COUNT" "$DATE" > "$OUT/version.json"
cat "$OUT/version.json"
if ! gh release view data-latest >/dev/null 2>&1; then
  gh release create data-latest --prerelease --title "camera data (auto)" \
    --notes "앱이 자동으로 받아 가는 최신 단속카메라 데이터입니다. 직접 받을 필요 없습니다."
fi
gh release upload data-latest "$OUT/cameras.grid.txt.gz" "$OUT/version.json" --clobber
