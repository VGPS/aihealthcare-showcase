# Slideshow Narration — How To Edit and Re-Merge

Everything lives in `C:\workspaces\MiscFiles\slideshow\slideshow\`
(outside the repo; these notes live here so they are not lost). A reference copy of the
scripts is committed at `tools/slideshow/`. The scripts find their own folder, so they work
from any location; only `package.json` scripts and the commands below hold the path.

```
slideshow\
  slideshow.js              captures production pages, burns captions into frames, makes the SILENT mp4
  frames\                   001..044 PNG frames (captions already burned in)
  tools\add_voice.py        speaks the narration text (Windows Zira voice, offline) over the frames
  output\
    app-walkthrough.mp4              silent video
    app-walkthrough-narrated.mp4     video with the spoken voiceover
    narration.txt                    EDIT THIS — text that gets spoken
    narration.generated.txt          machine-written copy, refreshed on every capture (do not edit)
    voice-demo-*.mp3                 15-second voice samples (David, Zira, Piper-*)
```

## Two separate things, two separate edits

| I want to change... | Edit | Then run |
|---|---|---|
| What the voice **says** | `output\narration.txt` | `add_voice.py` (step A) |
| The **caption text on screen** | `CAPTIONS` map in `slideshow.js` | capture (step B), then `add_voice.py` |

Editing `narration.txt` never changes the on-screen captions; captions are pixels in the PNG frames.

## A. Re-merge an edited narration (no re-capture, a few minutes)

From the repo root:

```bash
cp "C:/workspaces/MiscFiles/slideshow/slideshow/output/app-walkthrough-narrated.mp4" \
   "C:/workspaces/MiscFiles/slideshow/slideshow/output/app-walkthrough-narrated.previous.mp4"   # optional backup
python C:/workspaces/MiscFiles/slideshow/slideshow/tools/add_voice.py   # add --voice NAME to change voice
```

- Output: `output\app-walkthrough-narrated.mp4` (overwritten).
- To use a narration file from somewhere else: `python add_voice.py --narration path\to\other-narration.txt`.

### Rules for `narration.txt`
- One block per slide, blocks separated by **one blank line**.
- Line 1 of a block is the header: `Slide 3 - Content: Frontier Claim Tracker  (/dashboard/claims)`.
  Only the **title** (text after the colon, before the parenthesis) is spoken. The group name and the path are not.
- Every line after the header is the explanation, spoken as written.
- There must be exactly as many blocks as frames (currently **44**). The script stops with an assertion error otherwise.
- Each slide stays on screen for its speech length + about 1 second, minimum 6 seconds. Longer text means a longer slide automatically.
- Use plain punctuation. If Zira mispronounces something, respell it ("A I", "H one B").

## B. Re-capture from production (new screens or caption changes)

```bash
cd C:/workspaces/SpringAIClaude/AIHealthcare
set -a && source .env && set +a
OUTPUT_DIR="C:/workspaces/MiscFiles/slideshow/slideshow/output" \
NODE_PATH="C:/workspaces/SpringAIClaude/AIHealthcare/node_modules" \
BASE_URL=https://app.bigskylabs.ai SLIDE_SECONDS=7 \
node C:/workspaces/MiscFiles/slideshow/slideshow/slideshow.js
python C:/workspaces/MiscFiles/slideshow/slideshow/tools/add_voice.py
```

- A capture **does not overwrite `narration.txt`** (it is only created if missing). It rewrites `narration.generated.txt`.
- If you added or removed slides, the block count in `narration.txt` no longer matches the frames. Compare with `narration.generated.txt`, copy the new/changed blocks into `narration.txt`, and keep the order identical to the frames.
- A capture also re-encodes the silent `app-walkthrough.mp4`.
- Needs the Playwright demo accounts in `.env` and ffmpeg on PATH.

## Voices

Choose with `--voice` (default `zira`). All run offline; nothing leaves the machine.

| `--voice` | Engine |
|---|---|
| `zira`, `david` | Windows SAPI |
| `piper-lessac`, `piper-amy`, `piper-ryan`, `piper-alan` | Piper neural (installed at `C:\workspaces\piper\`, models in `voices\`) |

```bash
python C:/workspaces/MiscFiles/slideshow/slideshow/tools/add_voice.py --voice piper-ryan
```

- `zira` writes `outputpp-walkthrough-narrated.mp4`; any other voice writes `outputpp-walkthrough-narrated-<voice>.mp4`, so voices never overwrite each other. Use `--out FILE` to choose a path.
- Options combine: `--voice piper-amy --narration other.txt --out C:/tmp/x.mp4`.
- Listen to the `voice-demo-*.mp3` files in `output\` to compare. Piper models are downloaded from `huggingface.co/rhasspy/piper-voices` (add more the same way, then add them to `PIPER_MODELS` in `add_voice.py`).
- Only the speech step was tested for each voice; a full Piper video build has not been run yet.

## Known caveats
- The Oracle Health profile slide's caption mentions the H-1B panel, which is below the fold in the frame.
- The wiki page slide shows the subscriber paywall block (non-full-access view).
- Narration is not proofread by listening; play the MP4 once before sharing.
