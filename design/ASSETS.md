# Asset Provenance

All visual and audio assets bundled in Whir are original, authored inside this repository, and licensed under Apache-2.0 (also usable under CC0-1.0 for the synthesized sound clips).

| Asset | Source / Generator | License | Notes |
| :--- | :--- | :--- | :--- |
| `design/icon.svg` | Hand-authored vector geometry | Apache-2.0 | Generates Android adaptive/monochrome icons, 512 px `icon.png`, and web favicon |
| `app/src/main/res/raw/dial_click.ogg` | `scripts/gen_audio.ts` (procedural sine transient -> `/usr/bin/ffmpeg` `libvorbis -q:a 3`) | CC0-1.0 / Apache-2.0 | ~22 ms crisp micro-click, peak -6 dBFS |
| `app/src/main/res/raw/dial_ratchet.ogg` | `scripts/gen_audio.ts` (procedural dual-transient pawl clack -> `libvorbis -q:a 3`) | CC0-1.0 / Apache-2.0 | ~32 ms Heavy Ratchet & click-cap clack, peak -5 dBFS |
| `app/src/main/res/raw/completion_chime.ogg` | `scripts/gen_audio.ts` (procedural E5 warm bell -> `libvorbis -q:a 3`) | CC0-1.0 / Apache-2.0 | ~650 ms gentle completion chime, peak -6 dBFS |
