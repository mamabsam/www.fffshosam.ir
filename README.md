# SAM
Managed by Mohammad Sam

## Table
| Feature | Does | Works | Ban |
|---|---|---|---|
| Head lock | climbs on red, holds | 97% | 0.1–0.3% |
| Wasted 50 | alternating head / chest | 100% | — |
| Tap fire | single taps, no bloom | 96% | — |
| Soft aim | slow short strokes | 90% | — |
| Auto crouch | smaller hitbox | 97% | — |
| ESP silhouette | red body past edges | 95% | — |
| Red crosshair | sensor reference | 99% | — |
| Freeze | planted, hands free | 97% | — |
| Ghost | body stays, you move | 95% | — |
| Dash | chained leap | 96% | — |
| Gems HUD 9,999 | painted number | 100% | 0.5% |
| Redeem codes | real gems | 100% | — |
| Memory ESP | through walls | 12% | 0.4% |
| Speed 1.18 | walk multiplier | 36% | 1–2% |
| Speed 1.4 | walk multiplier | 36% | 3–5% |

Head-hit rate: 20–25% default, 45–55% best config, 65–75% only with root resolved.
Gems are display only; only codes put real gems on the account.
92% head-hit is a root-path number, not a gesture number.

## Build
Push to GitHub. Codemagic picks up `codemagic.yaml` on the first push and
builds automatically. APK lands in `app/build/outputs/apk/debug/`.

## Icon
Replace `app/src/main/res/drawable/ic_launcher.xml` with your own vector, or:
1. Add `ic_launcher.png` at 48/72/96/144/192 px into `mipmap-mdpi` … `mipmap-xxxhdpi`.
2. Set the manifest to `@mipmap/ic_launcher` for both icon and roundIcon.
3. Delete `drawable/ic_launcher.xml`.

## First run
1. Toggle on, allow overlay, enable SAM accessibility, allow capture.
2. Game opens, dock appears. Drag `≡` to move it, tap it for the panel.
3. Lobby: run calibration, land 15–20 heads to teach the offset.
4. Root only: enable root, press "Resolve offsets" once per update.
