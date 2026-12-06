#!/usr/bin/env python3
"""공공데이터포털 '전국무인교통단속카메라표준데이터' CSV -> 앱 assets 격자 파일 변환.

사용법:  python3 tools/convert_cameras.py <입력.csv> [출력=app/src/main/assets/cameras.grid.txt] [--all]

- 좌표 없는/범위 밖(한국 밖) 행 제거, 같은 위치 중복 제거
- 기본은 '과속 단속' 행만 사용 (--all 이면 모든 단속 유형)
- 위경도 0.01도 격자로 묶어 저장 (앱은 주변 3x3칸만 조회)
- 컬럼명은 부분 일치로 찾는다: 위도 / 경도 / 제한속도 / 단속구분 / (선택) 방향각
출력 형식:
    # nunppong cameras v1 cell=0.01
    G <latIdx> <lonIdx>
    C <lat> <lon> <제한속도 없으면 0> <방향각 없으면 -1>
"""
import csv
import math
import os
import re
import sys


def read_rows(path):
    last = None
    for enc in ("utf-8-sig", "cp949", "euc-kr"):
        try:
            with open(path, newline="", encoding=enc) as f:
                return list(csv.reader(f))
        except UnicodeDecodeError as e:
            last = e
    raise last


def find_col(header, *needles, exclude=()):
    """needles 는 앞쪽일수록 우선. 같은 needle 안에서는 먼저 나온 컬럼."""
    norm = [h.strip().replace(" ", "").lower() for h in header]
    for n in needles:
        for i, h in enumerate(norm):
            if n in h and not any(x in h for x in exclude):
                return i
    return None


def to_float(s):
    try:
        return float(str(s).strip())
    except ValueError:
        return None


def first_int(s, default):
    m = re.search(r"\d+", str(s))
    return int(m.group()) if m else default


def kind_parts(text):
    """'01+02' -> ['1','2'], '4' -> ['4'] (앞자리 0 제거)"""
    return [p.strip().lstrip("0") or "0" for p in re.split(r"[+,/]", text) if p.strip()]


def is_speed_row(kind, limit):
    """실제 표준데이터 분석 결과(단속구분 코드가 1/01/1+2 처럼 섞여 있음):
    - 제한속도가 있는 행은 과속 단속으로 본다. 단, 주정차 전용(4)은 제외.
    - 제한속도가 없는 행은 단속구분이 '1'(과속)이거나 글자로 과속/속도일 때만."""
    parts = kind_parts(kind)
    if limit > 0:
        return parts != ["4"]
    return "1" in parts or "과속" in kind or "속도" in kind


def main(argv):
    args = [a for a in argv[1:] if not a.startswith("--")]
    keep_all = "--all" in argv
    if not args:
        print(__doc__)
        return 2
    src = args[0]
    dst = args[1] if len(args) > 1 else "app/src/main/assets/cameras.grid.txt"

    rows = read_rows(src)
    header = rows[0]
    c_lat = find_col(header, "위도", "latitude")
    c_lon = find_col(header, "경도", "longitude")
    c_lim = find_col(header, "제한속도", "limit", "lmtt")
    c_kind = find_col(header, "단속구분", "단속유형", "단속종류", "regltse")
    c_brg = find_col(header, "방향각", "bearing", "azimuth")
    if c_lat is None or c_lon is None:
        print("위도/경도 컬럼을 찾지 못했습니다. 헤더:", header)
        return 1

    seen = {}
    stats = dict(rows=0, no_coord=0, out_of_range=0, not_speed=0, dup=0)
    for r in rows[1:]:
        stats["rows"] += 1
        if len(r) <= max(x for x in (c_lat, c_lon) if x is not None):
            stats["no_coord"] += 1
            continue
        lat, lon = to_float(r[c_lat]), to_float(r[c_lon])
        if lat is None or lon is None or lat == 0 or lon == 0:
            stats["no_coord"] += 1
            continue
        if lat > 90 or lon < 0:  # 위경도가 뒤바뀐 행 보정
            pass
        if not (32.5 <= lat <= 39.5 and 123.5 <= lon <= 132.5):
            if 32.5 <= lon <= 39.5 and 123.5 <= lat <= 132.5:
                lat, lon = lon, lat
            else:
                stats["out_of_range"] += 1
                continue
        limit = first_int(r[c_lim], 0) if c_lim is not None and c_lim < len(r) else 0
        kind = r[c_kind] if c_kind is not None and c_kind < len(r) else ""
        if not keep_all and not is_speed_row(kind, limit):
            stats["not_speed"] += 1
            continue
        brg = -1
        if c_brg is not None and c_brg < len(r):
            b = to_float(r[c_brg])
            if b is not None and 0 <= b < 360:
                brg = int(round(b)) % 360
        key = (round(lat, 5), round(lon, 5))
        if key in seen:
            stats["dup"] += 1
            old = seen[key]
            if old[2] == 0 and limit:  # 제한속도가 있는 쪽을 남긴다
                seen[key] = (lat, lon, limit, brg)
            continue
        seen[key] = (lat, lon, limit, brg)

    # 사람이 확인해서 추가한 카메라 (data/camera_additions.txt: lat,lon,limit,note)
    # 공공데이터에 없던 카메라를 거리뷰 등으로 직접 확인했을 때만 적는다. 이미 30m 안에 있으면 건너뛴다.
    added = 0
    add_path = next((p for p in ("data/camera_additions.txt", os.path.join(os.path.dirname(src), "camera_additions.txt")) if os.path.exists(p)), None)
    if add_path:
        with open(add_path, encoding="utf-8") as f:
            for ln in f:
                ln = ln.strip()
                if not ln or ln.startswith("#"):
                    continue
                parts = [x.strip() for x in ln.split(",")]
                try:
                    alat, alon, alim = float(parts[0]), float(parts[1]), int(parts[2] or 0)
                except (ValueError, IndexError):
                    print("추가 목록 줄을 읽지 못했어요:", ln)
                    continue
                near = any(abs(k[0] - alat) < 0.0003 and abs(k[1] - alon) < 0.0003 for k in seen)
                if near:
                    continue
                seen[(round(alat, 5), round(alon, 5))] = (alat, alon, alim, -1)
                added += 1
        print(f"직접 확인해 추가한 카메라: {added}개")

    cells = {}
    for lat, lon, limit, brg in seen.values():
        k = (math.floor(lat * 100), math.floor(lon * 100))  # 앱(Kotlin)과 동일한 식
        cells.setdefault(k, []).append((lat, lon, limit, brg))

    with open(dst, "w", encoding="utf-8") as f:
        f.write("# nunppong cameras v1 cell=0.01\n")
        for (la, lo) in sorted(cells):
            f.write(f"G {la} {lo}\n")
            for lat, lon, limit, brg in cells[(la, lo)]:
                f.write(f"C {lat:.6f} {lon:.6f} {limit} {brg}\n")

    print(f"입력 {stats['rows']}행 -> 카메라 {len(seen)}개, 격자 {len(cells)}칸")
    print("제외:", {k: v for k, v in stats.items() if k != "rows"})
    print("방향각 컬럼:", "있음" if c_brg is not None else "없음(방향 필터는 내 진행방향 기준만 적용)")
    print("저장:", dst)
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
