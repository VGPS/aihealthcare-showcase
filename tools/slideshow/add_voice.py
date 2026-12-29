"""Builds a narrated MP4: speaks each slide's text over its frame. Offline, nothing leaves the machine.

Usage:
  python add_voice.py [--voice VOICE] [--narration FILE] [--out FILE]

Voices (default: zira):
  zira, david                      Windows SAPI voices
  piper-lessac, piper-amy,         Piper neural voices (models in C:/workspaces/piper/voices)
  piper-ryan, piper-alan

Default narration: ../output/narration.txt
Default output:    ../output/app-walkthrough-narrated.mp4  (zira)
                   ../output/app-walkthrough-narrated-<voice>.mp4  (any other voice)
"""
import argparse, re, subprocess, pathlib, tempfile

import os
ROOT = pathlib.Path(__file__).resolve().parent.parent   # the slideshow folder (parent of tools/)
OUT = pathlib.Path(os.environ.get("OUTPUT_DIR", ROOT / "output"))
PIPER_DIR = pathlib.Path(os.environ.get("PIPER_DIR", "C:/workspaces/piper"))
PIPER_PY = PIPER_DIR / "venv/Scripts/python.exe"
PIPER_MODELS = {
    "piper-lessac": "en_US-lessac-medium",
    "piper-amy": "en_US-amy-medium",
    "piper-ryan": "en_US-ryan-high",
    "piper-alan": "en_GB-alan-medium",
}
SAPI = {"zira": "Microsoft Zira Desktop", "david": "Microsoft David Desktop"}
MIN_SECONDS = 6.0


def speak(voice: str, txt: pathlib.Path, wav: pathlib.Path) -> None:
    if voice in SAPI:
        ps = ("Add-Type -AssemblyName System.Speech;$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;"
              f"$s.SelectVoice('{SAPI[voice]}');$s.Rate=0;"
              f"$s.SetOutputToWaveFile('{wav}');$s.Speak([IO.File]::ReadAllText('{txt}'));$s.Dispose()")
        subprocess.run(["powershell", "-NoProfile", "-Command", ps], check=True)
    else:
        model = PIPER_DIR / "voices" / (PIPER_MODELS[voice] + ".onnx")
        subprocess.run([str(PIPER_PY), "-m", "piper", "-m", str(model), "-i", str(txt), "-f", str(wav)],
                       check=True, stderr=subprocess.DEVNULL)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--voice", default="zira", choices=sorted(list(SAPI) + list(PIPER_MODELS)))
    ap.add_argument("--narration", default=str(OUT / "narration.txt"))
    ap.add_argument("--out", default=None)
    ap.add_argument("--frames", default=None, help="frames folder (default: <slideshow>/frames)")
    a = ap.parse_args()

    frames = sorted((pathlib.Path(a.frames) if a.frames else ROOT / "frames").glob("*.png"))
    blocks = [b for b in pathlib.Path(a.narration).read_text(encoding="utf-8").split("\n\n") if b.strip()]
    assert len(blocks) == len(frames), f"{len(blocks)} narration blocks vs {len(frames)} frames"
    final = pathlib.Path(a.out) if a.out else OUT / (
        "app-walkthrough-narrated.mp4" if a.voice == "zira" else f"app-walkthrough-narrated-{a.voice}.mp4")

    tmp = pathlib.Path(tempfile.mkdtemp(prefix="narr_"))
    segs = []
    for i, (b, png) in enumerate(zip(blocks, frames), 1):
        head, _, detail = b.partition("\n")
        title = re.sub(r"^Slide \d+ - [^:]*:\s*", "", head)
        title = re.sub(r"\s*\(/[^)]*\)\s*$", "", title).strip()
        txt, wav, seg = tmp / f"{i:03}.txt", tmp / f"{i:03}.wav", tmp / f"{i:03}.mp4"
        txt.write_text(f"{title}. {detail.strip()}", encoding="utf-8")
        speak(a.voice, txt, wav)
        dur = float(subprocess.check_output(
            ["ffprobe", "-v", "error", "-show_entries", "format=duration", "-of", "default=nw=1:nk=1", str(wav)]))
        d = max(MIN_SECONDS, dur + 1.0)
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-loop", "1", "-framerate", "30", "-i", str(png),
                        "-i", str(wav), "-vf", "scale=1920:1080,format=yuv420p", "-af", "adelay=500|500,apad",
                        "-t", f"{d:.2f}", "-c:v", "libx264", "-preset", "medium", "-crf", "23",
                        "-c:a", "aac", "-b:a", "128k", "-ar", "44100", "-ac", "2", str(seg)], check=True)
        segs.append(seg)
        print(i, f"{d:.1f}s", flush=True)

    lst = tmp / "list.txt"
    lst.write_text("".join(f"file '{s.as_posix()}'\n" for s in segs))
    subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-f", "concat", "-safe", "0", "-i", str(lst),
                    "-c", "copy", str(final)], check=True)
    print("WROTE", final)


if __name__ == "__main__":
    main()
