#!/usr/bin/env python3
"""카메라 데이터의 지문(sha256)을 assets/data_version.txt 에 쓴다.

앱은 이 값으로 '지금 내가 가진 데이터'가 최신인지 판단한다(DataUpdater).
cameras.grid.txt 를 바꿀 때마다 이 스크립트를 돌려야 한다 (월 자동 갱신 워크플로가 한다).
테스트(DataVersionTest)가 둘이 맞는지 검사한다.

사용법: python3 tools/stamp_data.py [격자파일=app/src/main/assets/cameras.grid.txt]
"""
import hashlib
import os
import sys


def main(argv):
    grid = argv[1] if len(argv) > 1 else "app/src/main/assets/cameras.grid.txt"
    h = hashlib.sha256()
    with open(grid, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    out = os.path.join(os.path.dirname(grid), "data_version.txt")
    with open(out, "w", encoding="utf-8", newline="") as f:
        f.write(h.hexdigest() + "\n")
    print(h.hexdigest())
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
