# Final Whistle

An original, cinematic-feeling football game built with PlayCanvas Engine, Vite, and TypeScript. The same web game is intended to run on desktop browsers, mobile browsers, and Android through Capacitor.

## First milestone

The first playable target is **Free Training on a full-size pitch with 22 players (11 vs 11)**. Move, sprint, pass, shoot, perform skills, and switch between teammates. Penalties and five-a-side are later modes; the city and story follow after the football core is stable.

## Current status

- [x] Unified project decisions and staged roadmap documented.
- [x] World layout and story missions specified.
- [ ] New PlayCanvas source project scaffold and browser boot.
- [ ] Playable 11-v-11 training.
- [ ] Penalty mode, five-a-side, and tournaments.
- [ ] Five-zone world and story campaign.
- [ ] Cinematic polish, verified web build, and Capacitor APK.
- [ ] Physical-device performance/install verification.

The earlier `FootballTraining/` and `FootballTrainingAndroid/` folders are retained as proof-of-concept work. They are not the final 3D game.

## Technical baseline

- PlayCanvas Engine: `2.25.0` (pinned initial baseline; upgrade only after compatibility tests).
- Vite + TypeScript.
- Capacitor 9 for Android packaging.
- PlayCanvas Ammo.js physics integration.
- glTF 2.0 assets, optimised with glTF-Transform; Meshopt geometry compression and WebP/KTX2 textures where supported.

## Planned source layout

```
FinalWhistle/
  src/
    core/       # app lifecycle, device selection, save/settings, input
    game/       # player, ball, team AI, goalkeeper, match state
    modes/      # training, penalties, five-a-side, tournaments
    render/     # camera, lighting, post-processing, quality presets
    world/      # zones, streaming, minimap, checkpoints, fast travel
    story/      # missions, dialogue, subtitles, cutscene rails
    ui/         # HTML overlay, menus, HUD, accessibility
    assets/     # manifest and asset loading helpers
  public/
    assets/
      models/
      textures/
      hdri/
      audio/
  tests/        # Playwright/browser smoke tests and scripted play
  scripts/      # asset optimisation and QA helpers
  android/      # generated Capacitor Android project
  README.md
  MASTER_SPEC.md
  WORLD.md
  STORY.md
  CREDITS.md
  ASSETS_NEEDED.md
  LOOP_LOG.md
```

## Developer commands (once the source scaffold is in place)

```bash
npm install
npm run dev
npm run typecheck
npm run test
npm run build
npx cap sync android
```

The exact commands are to be added to `package.json` and verified before the project is marked runnable. Do not claim they work before the scripts and Android project exist.

## Android delivery

The Android app will wrap the production Vite build using Capacitor, so browser and APK builds share gameplay code. A debug APK is suitable for installation/testing; a signed release APK requires an owner-controlled signing key stored as a GitHub Actions secret, never in the repository.

## Asset and credential policy

Only CC0 and CC-BY assets are approved by default. Keep tokens and local secrets in `.env` (ignored by Git) or Actions secrets. If Sketchfab credentials are unavailable, use procedural/CC0 placeholders and document them; do not block development.

See [MASTER_SPEC.md](MASTER_SPEC.md), [WORLD.md](WORLD.md), and [STORY.md](STORY.md) for the complete plan.
