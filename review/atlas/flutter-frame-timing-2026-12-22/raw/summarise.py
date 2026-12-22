"""Summarise the *.frames.txt files beside this script.

A line is: FT frameNumber build_us raster_us totalSpan_us vsyncStart_us rasterFinish_us.
"""
import glob
import os

FRAME_60HZ = 16667  # microseconds
DISPLAY = 1000000 / 59.0  # the tablet reports 59 Hz


def percentile(values, p):
    values = sorted(values)
    k = (len(values) - 1) * p / 100
    low = int(k)
    high = min(low + 1, len(values) - 1)
    return values[low] + (values[high] - values[low]) * (k - low)


for path in sorted(glob.glob(os.path.join(os.path.dirname(os.path.abspath(__file__)), '*.frames.txt'))):
    with open(path) as f:
        rows = sorted([int(x) for x in line.split()[1:]] for line in f if line.startswith('FT '))
    # Gaps of 250 ms or more are the pauses between bursts of frames.
    steps = [b[4] - a[4] for a, b in zip(rows, rows[1:]) if b[4] - a[4] < 250000]
    print(os.path.basename(path), 'frames', len(rows), 'frame numbers skipped', rows[-1][0] - rows[0][0] + 1 - len(rows),
          'fps within bursts %.1f' % (1e6 * len(steps) / sum(steps)))
    for name, values in (('build', [r[1] for r in rows]), ('raster', [r[2] for r in rows]),
                         ('span', [r[3] for r in rows]), ('interval', steps)):
        print('  %-8s p50/p90/p99 %s ms, max %.1f, over 16.7 ms %.1f%%, over %.2f ms %.1f%%' % (
            name, ' / '.join('%.1f' % (percentile(values, p) / 1000) for p in (50, 90, 99)), max(values) / 1000,
            100 * sum(v > FRAME_60HZ for v in values) / len(values), DISPLAY / 1000,
            100 * sum(v > DISPLAY for v in values) / len(values)))
