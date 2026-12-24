"""Is the soundtrack of a finished video AAC, as long as its picture, and in time with its voice?

    python work/device/check_soundtrack.py out.mp4 [voice.wav] [--start SECONDS]

The shift is measured by cross-correlation against the voice file from --start on (the voice
trim). Positive: the sound in the video is LATE. An encoder's run-in shows up here and nowhere
else: 1024 samples are 21 ms at 48 kHz and 64 ms at 16 kHz. Needs ffmpeg and numpy.
Exit code 0 only when all of it holds.
"""
import argparse
import json
import subprocess
import sys

import numpy as np

RATE = 16000
MAX_SHIFT_MS = 40.0     # one frame at 25 fps
MAX_LENGTH_MS = 100.0


def pcm(path, start=0.0):
    # aresample=async fills a late start with silence, so a track's own offset counts.
    raw = subprocess.run(["ffmpeg", "-v", "error", "-ss", str(start), "-i", path, "-vn", "-af",
                          "aresample=async=1:first_pts=0", "-ac", "1", "-ar", str(RATE), "-f", "f32le", "-"],
                         capture_output=True, check=True).stdout
    return np.frombuffer(raw, np.float32)


def shift_ms(out, ref):
    n = 1 << int(np.ceil(np.log2(len(out) + len(ref))))
    c = np.fft.irfft(np.fft.rfft(out, n) * np.conj(np.fft.rfft(ref, n)), n)
    k = int(np.argmax(np.abs(c)))
    score = abs(c[k]) / (np.linalg.norm(out) * np.linalg.norm(ref) + 1e-9)
    return (k if k < n // 2 else k - n) * 1000.0 / RATE, float(score)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("video")
    ap.add_argument("voice", nargs="?")
    ap.add_argument("--start", type=float, default=0.0)
    a = ap.parse_args()
    st = json.loads(subprocess.run(["ffprobe", "-v", "error", "-show_streams", "-of", "json", a.video],
                                   capture_output=True, check=True).stdout)["streams"]
    v = next(s for s in st if s["codec_type"] == "video")
    s = next((s for s in st if s["codec_type"] == "audio"), None)
    if s is None:
        print("NOT OK: no sound track")
        return 1
    print("sound:", s.get("codec_name"), s.get("sample_rate"), "Hz", s.get("channels"), "ch",
          "start", s.get("start_time"), "length", s.get("duration"), "| picture length", v["duration"])
    if s.get("codec_name") != "aac":
        print("NOT OK: the sound is not AAC")
        return 1
    ok = True
    late = (float(s["duration"]) - float(v["duration"])) * 1000
    if late > MAX_LENGTH_MS:
        print("NOT OK: the sound runs %.0f ms past the picture" % late)
        ok = False
    if a.voice:
        out = pcm(a.video)
        ref = pcm(a.voice, a.start)[:len(out)]
        ms, score = shift_ms(out, ref)
        print("shift %.1f ms, match %.2f" % (ms, score))
        if score < 0.5 or abs(ms) > MAX_SHIFT_MS:
            print("NOT OK: out of time with the voice, or not the same sound")
            ok = False
    print("OK" if ok else "NOT OK")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
