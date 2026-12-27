"""Summarize one NetGT Camera2 export locally, without printing device or file metadata."""

import argparse
import json
from collections import Counter, defaultdict
from pathlib import Path
from statistics import median


def elapsed(row, end, start=None):
    a, b = row.get(end), row.get(start) if start else 0
    if type(a) is int and type(b) is int and a >= b:
        return a - b
    return None


def timing(rows, end, start=None):
    values = [elapsed(row, end, start) for row in rows]
    values = [v for v in values if v is not None]
    if not values:
        return "—"
    return f"{median(values):g}/{max(values)} ({len(values)})"


def summarize(report):
    taps = defaultdict(list)
    shots = defaultdict(list)
    for tap in report.get("focusTiming", []):
        taps[tap.get("physicalId", "?"), tap.get("profile", "?")].append(tap)
    for shot in report.get("captureTiming", []):
        # A preview ID can differ from the camera used for the actual still.
        shots[shot.get("physicalId", "?"), shot.get("mode", "?")].append(shot)
    if not taps and not shots:
        yield "Chưa có dữ liệu chạm hoặc chụp từ bản 0.13.0 trở lên."
        return
    yield "Thời gian trung vị/lớn nhất theo ms (số mẫu). ID ? khi ROM thiếu dữ liệu."
    for (lens, profile), rows in taps.items():
        counts = Counter(row.get("outcome", "pending") for row in rows)
        locked = [r for r in rows if r.get("outcome") == "locked"]
        totals = ", ".join(f"{k}={v}" for k, v in sorted(counts.items()))
        yield f"ID {lens} · {profile} · {totals} · Khóa nét {timing(locked, 'endMs')}"
    for (lens, mode), rows in shots.items():
        errors = sum("error" in r for r in rows)
        yield f"ID {lens} · {mode} · {len(rows)} lần bấm · {errors} lỗi đã ghi"
        for label, end, start in (
            ("Chờ nét sau hẹn giờ", "gateMs", "readyMs"),
            ("Chuẩn bị yêu cầu", "submittedMs", "gateMs"),
            ("Gửi đến nhận ảnh", "imageReadyMs", "submittedMs"),
            ("Nhận ảnh đến lưu xong", "savedMs", "imageReadyMs"),
            ("Tổng tới khi nhận ảnh, trừ hẹn giờ", "imageReadyMs", "readyMs"),
        ):
            yield f"  {label}  {timing(rows, end, start)}"


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("report", type=Path)
    args = parser.parse_args()
    try:
        data = json.loads(args.report.read_text(encoding="utf-8-sig"))
        for line in summarize(data):
            print(line)
    except (OSError, ValueError, TypeError, AttributeError) as exc:
        parser.error(f"Không đọc được báo cáo ({type(exc).__name__}).")
