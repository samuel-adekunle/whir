#!/usr/bin/env bun
// Deterministic procedural audio generator for Whir's CC0-1.0 / Apache-2.0 OGG Vorbis assets.
import { spawnSync } from "node:child_process";
import { mkdirSync } from "node:fs";
import { join, resolve } from "node:path";

const REPO_ROOT = resolve(import.meta.dir, "..");
const OUT_DIR = join(REPO_ROOT, "app/src/main/res/raw");
const SAMPLE_RATE = 48_000;

function encodeWav(samples: Float32Array): Uint8Array {
  const numSamples = samples.length;
  const buffer = new ArrayBuffer(44 + numSamples * 2);
  const view = new DataView(buffer);
  const writeStr = (offset: number, value: string) => {
    for (let i = 0; i < value.length; i++) view.setUint8(offset + i, value.charCodeAt(i));
  };
  writeStr(0, "RIFF");
  view.setUint32(4, 36 + numSamples * 2, true);
  writeStr(8, "WAVE");
  writeStr(12, "fmt ");
  view.setUint32(16, 16, true);
  view.setUint16(20, 1, true); // PCM
  view.setUint16(22, 1, true); // mono
  view.setUint32(24, SAMPLE_RATE, true);
  view.setUint32(28, SAMPLE_RATE * 2, true);
  view.setUint16(32, 2, true);
  view.setUint16(34, 16, true);
  writeStr(36, "data");
  view.setUint32(40, numSamples * 2, true);
  for (let i = 0; i < numSamples; i++) {
    const clamped = Math.max(-1, Math.min(1, samples[i] ?? 0));
    view.setInt16(44 + i * 2, Math.round(clamped * 32767), true);
  }
  return new Uint8Array(buffer);
}

function normalizePeak(samples: Float32Array, targetLinear: number): Float32Array {
  let maxAbs = 0;
  for (const s of samples) {
    const a = Math.abs(s);
    if (a > maxAbs) maxAbs = a;
  }
  if (maxAbs > 0) {
    const gain = targetLinear / maxAbs;
    for (let i = 0; i < samples.length; i++) samples[i] = (samples[i] ?? 0) * gain;
  }
  return samples;
}

function renderDialClick(): Float32Array {
  // ~22 ms crisp mechanical watch-crown tick.
  const durationSec = 0.022;
  const count = Math.floor(SAMPLE_RATE * durationSec);
  const out = new Float32Array(count);
  for (let i = 0; i < count; i++) {
    const t = i / SAMPLE_RATE;
    const attack = Math.min(1, t / 0.0005);
    const body =
      Math.sin(2 * Math.PI * 2400 * t) * Math.exp(-t * 360) +
      0.55 * Math.sin(2 * Math.PI * 4150 * t) * Math.exp(-t * 520) +
      0.3 * Math.sin(2 * Math.PI * 980 * t) * Math.exp(-t * 280);
    out[i] = attack * body;
  }
  return normalizePeak(out, 10 ** (-6 / 20));
}

function renderDialRatchet(): Float32Array {
  // ~32 ms deeper tactile pawl clack for Heavy Ratchet & center click-cap.
  const durationSec = 0.032;
  const count = Math.floor(SAMPLE_RATE * durationSec);
  const out = new Float32Array(count);
  for (let i = 0; i < count; i++) {
    const t = i / SAMPLE_RATE;
    const attack = Math.min(1, t / 0.0006);
    const primary =
      Math.sin(2 * Math.PI * 620 * t) * Math.exp(-t * 170) +
      0.65 * Math.sin(2 * Math.PI * 1480 * t) * Math.exp(-t * 290) +
      0.28 * Math.sin(2 * Math.PI * 3100 * t) * Math.exp(-t * 480);
    // Tiny secondary pawl rebound at 9 ms.
    const t2 = t - 0.009;
    const rebound =
      t2 > 0
        ? 0.22 * Math.sin(2 * Math.PI * 1950 * t2) * Math.exp(-t2 * 410) * Math.min(1, t2 / 0.0005)
        : 0;
    out[i] = attack * primary + rebound;
  }
  return normalizePeak(out, 10 ** (-5 / 20));
}

function renderCompletionChime(): Float32Array {
  // ~650 ms gentle warm bell tone (E5 + fifth overtone, smooth decay).
  const durationSec = 0.65;
  const count = Math.floor(SAMPLE_RATE * durationSec);
  const out = new Float32Array(count);
  for (let i = 0; i < count; i++) {
    const t = i / SAMPLE_RATE;
    const attack = Math.min(1, t / 0.008);
    const fundamental = Math.sin(2 * Math.PI * 659.25 * t) * Math.exp(-t * 4.4);
    const fifth = 0.3 * Math.sin(2 * Math.PI * 987.77 * t) * Math.exp(-t * 6.8);
    const shimmer = 0.14 * Math.sin(2 * Math.PI * 1975.53 * t) * Math.exp(-t * 10.5);
    const fadeOut = Math.min(1, (durationSec - t) / 0.04);
    out[i] = attack * fadeOut * (fundamental + fifth + shimmer);
  }
  return normalizePeak(out, 10 ** (-6 / 20));
}

function encodeOgg(fileName: string, samples: Float32Array): void {
  const wav = encodeWav(samples);
  const outPath = join(OUT_DIR, fileName);
  const result = spawnSync(
    "/usr/bin/ffmpeg",
    [
      "-hide_banner",
      "-loglevel",
      "error",
      "-y",
      "-f",
      "wav",
      "-i",
      "pipe:0",
      "-c:a",
      "libvorbis",
      "-q:a",
      "3",
      "-map_metadata",
      "-1",
      "-fflags",
      "+bitexact",
      "-flags:a",
      "+bitexact",
      outPath,
    ],
    { input: wav },
  );
  if (result.error || result.status !== 0) {
    throw new Error(`ffmpeg failed for ${fileName}: ${result.stderr?.toString() || result.error}`);
  }
  console.log(`wrote ${outPath}`);
}

mkdirSync(OUT_DIR, { recursive: true });
encodeOgg("dial_click.ogg", renderDialClick());
encodeOgg("dial_ratchet.ogg", renderDialRatchet());
encodeOgg("completion_chime.ogg", renderCompletionChime());
