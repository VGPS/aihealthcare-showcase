/**
 * Builds a narrated MP4 with light motion from a written post: a JSON spec lists slides,
 * each either a text "card" or a "page" (screenshot of a public app URL with a caption bar),
 * plus the narration spoken over it. Offline apart from loading the public pages; no paid
 * API is called. Voice is Windows SAPI (Zira by default).
 *
 * Motion (all ffmpeg, no extra dependencies):
 *   - slow zoom on every slide
 *   - card bullets and page caption bars fade in one after another, spread across the narration
 *   - crossfade between slides (video and audio)
 *
 * Usage (from repo root):
 *   node tools/postvideo/make_post_video.js tools/postvideo/specs/<spec>.json [--voice david]
 *
 * Spec shape:
 *   { "name": "slug", "outDir": "C:/.../videos", "slides": [
 *       { "type": "card", "kicker": "STORY ONE", "stat": "83%", "title": "...", "points": ["..."], "narration": "..." },
 *       { "type": "page", "url": "https://app.bigskylabs.ai/liability", "caption": "...", "narration": "..." } ] }
 *
 * Writes <outDir>/<name>/{frames/, <name>-motion.mp4, narration.txt}. Does not upload anything.
 *
 * @author  Bill Blackmon
 * @since   2026-12-25
 * @updated 2026-12-26 — added zoom, staggered fade-in overlays and crossfades
 */
const { chromium } = require('playwright');
const { execFileSync } = require('child_process');
const fs = require('fs');
const os = require('os');
const path = require('path');

const MIN_SECONDS = 4;
const FPS = 30;
const XFADE = 0.5;          // crossfade seconds between slides
const FIRST_REVEAL = 0.8;   // seconds before the first overlay appears
const ZOOM = 0.05;          // total zoom over one slide (5%)
const SAPI = { zira: 'Microsoft Zira Desktop', david: 'Microsoft David Desktop' };
// Piper neural voices (offline), same install add_voice.py uses.
const PIPER_DIR = process.env.PIPER_DIR || 'C:/workspaces/piper';
const PIPER_PY = path.join(PIPER_DIR, 'venv/Scripts/python.exe');
const PIPER = {
    'piper-lessac': 'en_US-lessac-medium', 'piper-amy': 'en_US-amy-medium',
    'piper-ryan': 'en_US-ryan-high', 'piper-alan': 'en_GB-alan-medium',
};

const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

function cardHtml(s, n, total) {
    const points = (s.points || []).map((p) => `<li>${esc(p)}</li>`).join('');
    const stat = s.stat ? `<div class="stat">${esc(s.stat)}</div>` : '';
    return `<html><body style="margin:0;width:1920px;height:1080px;background:#0f172a;color:#fff;
        font-family:-apple-system,'Segoe UI',sans-serif;display:flex;flex-direction:column;justify-content:center;padding:0 140px;box-sizing:border-box">
      <style>.k{color:#7dd3fc;font-size:34px;font-weight:700;letter-spacing:4px;margin-bottom:24px}
      h1{font-size:${s.title.length > 60 ? 76 : 96}px;line-height:1.1;margin:0 0 36px;font-weight:800}
      .stat{font-size:200px;font-weight:800;color:#7dd3fc;line-height:1;margin-bottom:24px}
      ul{font-size:46px;line-height:1.4;margin:0;padding-left:44px;color:#e2e8f0}li{margin-bottom:14px}
      .f{position:absolute;left:140px;right:140px;bottom:50px;display:flex;justify-content:space-between;font-size:28px;color:#94a3b8}</style>
      ${s.kicker ? `<div class="k">${esc(s.kicker)}</div>` : ''}${stat}<h1>${esc(s.title)}</h1>
      ${points ? `<ul>${points}</ul>` : ''}
      <div class="f"><span>${esc(s.footer || 'app.bigskylabs.ai')}</span><span>${n} / ${total}</span></div></body></html>`;
}

function captionHtml(caption) {
    return `<html><body style="margin:0;width:1920px;height:1080px;background:transparent">
      <div style="position:fixed;left:0;right:0;bottom:0;background:rgba(15,23,42,0.92);color:#fff;padding:18px 40px 20px;
      font:600 32px -apple-system,'Segoe UI',sans-serif;line-height:1.35">${esc(caption)}</div></body></html>`;
}

/** Renders each slide to a base PNG plus transparent overlay PNGs (bullets or caption bar). */
async function renderFrames(spec, framesDir) {
    fs.rmSync(framesDir, { recursive: true, force: true });
    fs.mkdirSync(framesDir, { recursive: true });
    const browser = await chromium.launch();
    const page = await browser.newPage({ viewport: { width: 1920, height: 1080 } });
    const out = [];
    for (let i = 0; i < spec.slides.length; i++) {
        const s = spec.slides[i];
        const id = String(i + 1).padStart(3, '0');
        const base = path.join(framesDir, `${id}.png`);
        const overlays = [];
        if (s.type === 'page') {
            await page.goto(s.url, { waitUntil: 'networkidle' });
            await page.screenshot({ path: base });
            await page.setContent(captionHtml(s.caption));
            const f = path.join(framesDir, `${id}-o1.png`);
            await page.screenshot({ path: f, omitBackground: true });
            overlays.push(f);
        } else {
            await page.setContent(cardHtml(s, i + 1, spec.slides.length));
            const n = (s.points || []).length;
            await page.evaluate(() => document.querySelectorAll('li').forEach((li) => { li.style.visibility = 'hidden'; }));
            await page.screenshot({ path: base });
            await page.evaluate(() => {
                document.body.style.background = 'transparent';
                document.querySelectorAll('.k,.stat,h1,.f').forEach((e) => { e.style.visibility = 'hidden'; });
            });
            for (let k = 0; k < n; k++) {
                await page.evaluate((idx) => document.querySelectorAll('li').forEach((li, j) => {
                    li.style.visibility = j === idx ? 'visible' : 'hidden';
                }), k);
                const f = path.join(framesDir, `${id}-o${k + 1}.png`);
                await page.screenshot({ path: f, omitBackground: true });
                overlays.push(f);
            }
        }
        out.push({ base, overlays });
        console.log('frame', i + 1, s.type, `+${overlays.length} overlay(s)`);
    }
    await browser.close();
    return out;
}

function speak(voice, text, wav, tmp) {
    const txt = path.join(tmp, 'say.txt');
    fs.writeFileSync(txt, text, 'utf8');
    if (PIPER[voice]) {
        execFileSync(PIPER_PY, ['-m', 'piper', '-m', path.join(PIPER_DIR, 'voices', PIPER[voice] + '.onnx'),
            '-i', txt, '-f', wav], { stdio: ['ignore', 'ignore', 'ignore'] });
        return;
    }
    const ps = 'Add-Type -AssemblyName System.Speech;$s=New-Object System.Speech.Synthesis.SpeechSynthesizer;' +
        `$s.SelectVoice('${SAPI[voice]}');$s.Rate=0;$s.SetOutputToWaveFile('${wav.replace(/\\/g, '/')}');` +
        `$s.Speak([IO.File]::ReadAllText('${txt.replace(/\\/g, '/')}'));$s.Dispose()`;
    execFileSync('powershell', ['-NoProfile', '-Command', ps]);
}

/** One slide: base image + fading overlays + slow zoom + narration audio. */
function buildSegment(frame, wav, d, seg) {
    const n = frame.overlays.length;
    const frames = Math.round(d * FPS);
    const step = n > 0 ? Math.max(1.5, (d - FIRST_REVEAL - 2.0) / n) : 0;
    const inputs = ['-loop', '1', '-framerate', String(FPS), '-t', d.toFixed(2), '-i', frame.base];
    frame.overlays.forEach((o) => inputs.push('-loop', '1', '-framerate', String(FPS), '-t', d.toFixed(2), '-i', o));
    // No wav = silent mode: a silent stereo track keeps the crossfade audio chain valid.
    if (wav) inputs.push('-i', wav);
    else inputs.push('-f', 'lavfi', '-t', d.toFixed(2), '-i', 'anullsrc=r=44100:cl=stereo');

    const parts = ['[0:v]format=rgba[v0]'];
    for (let k = 1; k <= n; k++) {
        const t = (FIRST_REVEAL + (k - 1) * step).toFixed(2);
        parts.push(`[${k}:v]format=rgba,fade=t=in:st=${t}:d=0.5:alpha=1[o${k}]`);
        parts.push(`[v${k - 1}][o${k}]overlay=format=auto[v${k}]`);
    }
    parts.push(`[v${n}]scale=3840:2160,zoompan=z='1+${ZOOM}*on/${frames}':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=1:s=1920x1080:fps=${FPS},format=yuv420p[v]`);
    parts.push(wav ? `[${n + 1}:a]adelay=500|500,apad[a]` : `[${n + 1}:a]anull[a]`);

    execFileSync('ffmpeg', ['-y', '-loglevel', 'error', ...inputs, '-filter_complex', parts.join(';'),
        '-map', '[v]', '-map', '[a]', '-t', d.toFixed(2), '-r', String(FPS),
        '-c:v', 'libx264', '-preset', 'medium', '-crf', '23', '-c:a', 'aac', '-b:a', '128k', '-ar', '44100', '-ac', '2', seg]);
}

/** Joins segments with video xfade + audio acrossfade. */
function joinWithCrossfades(segs, durs, out) {
    if (segs.length === 1) { fs.copyFileSync(segs[0], out); return; }
    const args = ['-y', '-loglevel', 'error'];
    segs.forEach((s) => args.push('-i', s));
    const f = [];
    let acc = durs[0];
    let vPrev = '[0:v]';
    let aPrev = '[0:a]';
    for (let i = 1; i < segs.length; i++) {
        const offset = (acc - XFADE).toFixed(2);
        f.push(`${vPrev}[${i}:v]xfade=transition=fade:duration=${XFADE}:offset=${offset}[x${i}]`);
        f.push(`${aPrev}[${i}:a]acrossfade=d=${XFADE}[a${i}]`);
        vPrev = `[x${i}]`;
        aPrev = `[a${i}]`;
        acc += durs[i] - XFADE;
    }
    execFileSync('ffmpeg', [...args, '-filter_complex', f.join(';'), '-map', vPrev, '-map', aPrev,
        '-c:v', 'libx264', '-preset', 'medium', '-crf', '23', '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '128k', out]);
}

(async () => {
    const args = process.argv.slice(2);
    const specPath = args.find((a) => !a.startsWith('--'));
    const vi = args.indexOf('--voice');
    const voice = vi >= 0 ? args[vi + 1] : 'zira';
    const silent = args.includes('--silent');   // timed visuals only; each slide uses its "seconds" field
    if (!specPath || !(SAPI[voice] || PIPER[voice])) {
        throw new Error('usage: node make_post_video.js <spec.json> [--voice zira|david|piper-lessac|piper-amy|piper-ryan|piper-alan] [--silent]');
    }

    const spec = JSON.parse(fs.readFileSync(specPath, 'utf8'));
    const outDir = path.join(spec.outDir, spec.name);
    const framesDir = path.join(outDir, 'frames');
    fs.mkdirSync(outDir, { recursive: true });
    const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'postvideo_'));

    const frames = await renderFrames(spec, framesDir);
    const segs = [];
    const durs = [];
    for (let i = 0; i < spec.slides.length; i++) {
        const seg = path.join(tmp, `${i}.mp4`);
        let wav = null;
        let d;
        if (silent) {
            d = spec.slides[i].seconds + XFADE;   // the crossfade overlaps XFADE, so the slide stays visible "seconds"
        } else {
            wav = path.join(tmp, `${i}.wav`);
            speak(voice, spec.slides[i].narration, wav, tmp);
            const dur = parseFloat(execFileSync('ffprobe', ['-v', 'error', '-show_entries', 'format=duration',
                '-of', 'default=nw=1:nk=1', wav]).toString());
            d = Math.max(MIN_SECONDS, dur + 1.0 + XFADE);   // extra tail so the crossfade doesn't clip speech
        }
        buildSegment(frames[i], wav, d, seg);
        segs.push(seg);
        durs.push(d);
        console.log('slide', i + 1, d.toFixed(1) + 's');
    }
    const out = path.join(outDir, `${spec.name}-${silent ? 'silent' : 'motion'}.mp4`);
    joinWithCrossfades(segs, durs, out);
    let clock = 0;
    const lines = spec.slides.map((s, i) => {
        const mm = (t) => `${Math.floor(t / 60)}:${String(Math.round(t % 60)).padStart(2, '0')}`;
        const line = `[${mm(clock)}] ${s.narration}`;
        clock += silent ? s.seconds : durs[i] - XFADE;
        return line;
    });
    fs.writeFileSync(path.join(outDir, silent ? 'script-to-read.txt' : 'narration.txt'), lines.join('\n\n'));
    const total = durs.reduce((a, b) => a + b, 0) - XFADE * (durs.length - 1);
    console.log(`WROTE ${out}  (${Math.floor(total / 60)}m ${Math.round(total % 60)}s)`);
})().catch((e) => { console.error(e.message); process.exit(1); });
