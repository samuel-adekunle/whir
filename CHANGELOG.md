# Changelog

All notable changes to Whir are recorded here. Versions follow `MAJOR.MINOR.PATCH`;
`versionCode = MAJOR * 10000 + MINOR * 100 + PATCH`.

## 0.2.0

Milestone 2: hybrid tactile dial, physics kernel, PWLE haptics, micro-clicks, and Fidget mode.

- Machined tactile dial for Focus (idle wind-up preview), Click Dial, and Heavy Ratchet, plus a 3-lobe weighted rotor for Freewheel.
- Event-driven rotary physics with detent hysteresis, brake-on-touch, and pressable mechanical center click-cap.
- 3-tier haptics engine (API 36+ PWLE envelopes, Tier A LRA primitives, Tier B ERM fallback) with Off / Soft / Medium / Strong levels and Test feel.
- Optional dial micro-click audio and completion chime preview using procedurally generated OGG Vorbis assets.
- Eyes-Free OLED Dim overlay with center-independent scrubbing, low-luminance press-and-hold exit pill, pixel shifting, and 5-minute inactivity timeout.
- Pure-black AMOLED dark toggle, adaptive two-pane landscape layout, split backup-safe DataStore, and static launcher shortcuts.

## 0.1.1

No functional changes. Exercises the in-place update path through Droid-ify and drops the unused APK Signature Scheme v4 sidecar from the release pipeline.

## 0.1.0

Initial scaffold release. Placeholder screen only; the dial and timer arrive in later releases.
