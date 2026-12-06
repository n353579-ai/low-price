#!/usr/bin/env python3
"""새 카메라 데이터를 옛 데이터와 비교해서, 한꺼번에 너무 많이 바뀌었으면 실패(종료코드 1)한다.

월/주간 자동 갱신이 '개수는 비슷하지만 좌표가 통째로 밀린' 나쁜 데이터를 앱에 퍼뜨리지 않게 하는 문 지기.
- 없어진 카메라: 옛 데이터의 카메라 중 새 데이터에 30m 안에 짝이 없는 것
- 새로 생긴 카메라: 새 데이터의 카메라 중 옛 데이터에 30m 안에 짝이 없는 것
- 제한속도가 바뀐 카메라: 짝이 있는데 제한속도(0이 아닌 값)가 다른 것
어느 하나가 한도를 넘으면 실패한다 (사람이 확인한 뒤 --force 로 통과시킨다).

사용법: python3 tools/compare_grids.py <옛파일> <새파일> [--force]
"""
import math
import sys
from collections import defaultdict

MAX_REMOVED = 0.08
MAX_ADDED = 0.08
MAX_LIMIT_CHANGED = 0.10
MATCH_M = 30.0


def load(path):
    out = []
    with open(path, encoding="utf-8") as f:
        for ln in f:
            if ln.startswith("C "):
                p = ln.split()
                out.append((float(p[1]), float(p[2]), int(p[3])))
    return out


def dist_m(a, b, c, d):
    return math.hypot((a - c) * 111320.0, (b - d) * 111320.0 * math.cos(math.radians(a)))


def index(cams):
    cell = defaultdict(list)
    for i, (a, b, _) in enumerate(cams):
        cell[(int(a / 0.01), int(b / 0.01))].append(i)
    return cell


def nearest(cams, cell, a, b):
    best, bi = 1e18, -1
    ka, kb = int(a / 0.01), int(b / 0.01)
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            for i in cell.get((ka + dx, kb + dy), ()):
                d = dist_m(a, b, cams[i][0], cams[i][1])
                if d < best:
                    best, bi = d, i
    return best, bi


def main(argv):
    args = [a for a in argv[1:] if not a.startswith("--")]
    if len(args) < 2:
        print(__doc__)
        return 2
    old, new = load(args[0]), load(args[1])
    cell_new, cell_old = index(new), index(old)
    removed = changed = 0
    for a, b, lim in old:
        d, i = nearest(new, cell_new, a, b)
        if d > MATCH_M:
            removed += 1
        elif lim > 0 and new[i][2] > 0 and new[i][2] != lim:
            changed += 1
    added = sum(1 for a, b, _ in new if nearest(old, cell_old, a, b)[0] > MATCH_M)
    n_old, n_new = max(len(old), 1), max(len(new), 1)
    r, ad, ch = removed / n_old, added / n_new, changed / n_old
    print(f"옛 {len(old)}개 → 새 {len(new)}개 | 없어짐 {removed} ({r:.1%}) 새로 생김 {added} ({ad:.1%}) 제한속도 바뀜 {changed} ({ch:.1%})")
    bad = []
    if r > MAX_REMOVED:
        bad.append(f"없어진 카메라 {r:.1%} > {MAX_REMOVED:.0%}")
    if ad > MAX_ADDED:
        bad.append(f"새로 생긴 카메라 {ad:.1%} > {MAX_ADDED:.0%}")
    if ch > MAX_LIMIT_CHANGED:
        bad.append(f"제한속도 바뀜 {ch:.1%} > {MAX_LIMIT_CHANGED:.0%}")
    if bad and "--force" not in argv:
        print("한꺼번에 너무 많이 바뀌어서 올리지 않습니다: " + "; ".join(bad))
        return 1
    print("변화량 정상" if not bad else "한도를 넘었지만 --force 로 통과")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
