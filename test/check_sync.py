"""Verify the device-exported Jogic MP4 against its known GIF and PCM timeline."""
import array
import json
import math
import subprocess
import sys


def run(*args):
    return subprocess.check_output(args)


path = sys.argv[1]
probe = json.loads(run("ffprobe", "-v", "error", "-select_streams", "v:0",
                       "-show_frames", "-show_entries", "frame=best_effort_timestamp_time",
                       "-of", "json", path))
times = [float(f["best_effort_timestamp_time"]) for f in probe["frames"]]
assert len(times) == 27, f"Unexpected frame count {len(times)}"
assert all(abs(t - i / 15) < .003 for i, t in enumerate(times)), times

pixels = run("ffmpeg", "-v", "error", "-i", path, "-map", "0:v:0", "-vf",
             "crop=16:16:0:0,format=rgb24,scale=1:1", "-vsync", "0",
             "-pix_fmt", "rgb24", "-f", "rawvideo", "-")
assert len(pixels) == len(times) * 3, "Decoded frame count differs"
for i, _ in enumerate(times):
    r, g, b = pixels[3*i:3*i+3]
    phase = (i * 1000 // 15) % 400
    expected = 0 if phase < 100 else 2 if phase < 300 else 1
    rgb = (r, g, b)
    assert rgb[expected] > 140 and all(rgb[expected] > rgb[j] + 60 for j in range(3) if j != expected), (
        f"Frame {i} at {times[i]:.3f}s has {rgb}, expected channel {expected}")

pcm = array.array("f")
pcm.frombytes(run("ffmpeg", "-v", "error", "-i", path, "-map", "0:a:0",
                  "-ac", "1", "-ar", "24000", "-f", "f32le", "-"))
if sys.byteorder != "little":
    pcm.byteswap()
# A 5 ms energy window tolerates AAC's small pre-echo at a sharp onset.
hits = []
for start in range(0, len(pcm) - 120, 120):
    rms = math.sqrt(sum(v*v for v in pcm[start:start+120]) / 120)
    if rms > .10:
        hits.append(start / 24000)
onsets = [t for i, t in enumerate(hits) if i == 0 or t - hits[i-1] > .10]
expected = [.2, .7, 1.2, 1.7]
assert len(onsets) == len(expected), f"Unexpected audio onsets {onsets}"
assert all(abs(a-b) <= .045 for a, b in zip(onsets, expected)), f"Audio offset {onsets}"
print(f"Jogic MP4 frame timing, GIF loop and audio onsets verified: {onsets}")

# The preview fixture displays white text on saturated RGB backgrounds.
frames = run("ffmpeg", "-v", "error", "-i", path, "-map", "0:v:0",
             "-vf", "scale=320:180,crop=320:60:0:120", "-vsync", "0",
             "-pix_fmt", "rgb24", "-f", "rawvideo", "-")
stride = 320*60*3
for i in range(len(times)):
    block = frames[i*stride:(i+1)*stride]
    white = sum(min(block[k:k+3]) > 165 for k in range(0, len(block), 3))
    assert (white > 4) == (3 <= i < 18), (i, white)
print("Jogic caption onset and release verified against preview timeline")
