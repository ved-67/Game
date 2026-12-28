# FINAL WHISTLE — Unified Master Build Specification

**Project:** Final Whistle  
**Repository:** `ved-67/Game`  
**Working branch:** `football-training-prototype`  
**Primary goal:** A cinematic, realistic-feeling football game inspired by the readability and touch controls of mobile football games, with an original identity, original fictional teams, and no copied EA assets or branding.

This document merges the four-stage game brief with the existing project decision: **Free Training with a complete 11-v-11 pitch is the first playable milestone.** Penalties, five-a-side, tournaments, the football city, and story are added in that order. They are not allowed to delay the first playable training build.

## 1. Product decisions (resolved defaults)

- **One game, two delivery targets:** the same PlayCanvas TypeScript project runs in desktop/mobile browsers and is packaged as an Android APK using Capacitor. Do not maintain separate web and Android gameplay implementations.
- **Engine:** PlayCanvas Engine as an npm dependency, pinned to a tested stable release. Initial baseline: `playcanvas@2.25.0`; upgrade only after checking release notes and running the full test checklist.
- **Build tools:** Vite + TypeScript. Android shell: Capacitor 9. Pin exact package versions in the lockfile once the first successful build is made.
- **Rendering:** prefer WebGPU when available, otherwise use WebGL2. The game must remain playable on WebGL2-only phones.
- **First mode:** Free Training. Full-size pitch, two teams, 22 players visible, ball, goals, user-controlled player, player switching, responsive touch controls, and basic teammate/opponent behaviour.
- **Other modes:** penalty shootout, five-a-side match, local tournaments, city exploration, and five-mission story campaign.
- **Camera defaults:** follow/broadcast hybrid for training, broadcast for team matches, behind-the-shooter for penalties. Include manual camera switching.
- **Offline and accounts:** no login, no mandatory cloud account, no in-game purchases, and no ads. Training must work offline after installation. Optional streamed world assets may be cached locally; never block the core mode on a server.
- **Save data:** versioned local save in localStorage for small progression/settings, IndexedDB for larger cached assets or replays. Migrate save versions safely.
- **Art identity:** fictional clubs, fictional players, original UI, restrained cinematic colour. Do not use copyrighted club badges, player likenesses, broadcast graphics, music, or EA branding.
- **Existing prototype:** keep `FootballTraining/` and `FootballTrainingAndroid/` as historical proof-of-concept folders. Do not delete or overwrite them. The new unified project lives in `FinalWhistle/`.

## 2. Ten-line build plan

1. Create a Vite + TypeScript + PlayCanvas app and confirm it starts in a desktop browser.
2. Add a real-scale pitch, markings, goals, floodlights, night sky, and a camera with desktop and mobile controls.
3. Add a rigidbody football, spin, friction, drag, bounce, shooting, passing, and stable collision.
4. Add 22 placeholder players, player selection/switching, movement, sprint, simple teammate support, opposition pressure, and goalkeeper behaviour.
5. Add the title screen, Free Training HUD, pause/settings, control help, and persistent settings.
6. Add penalty shootouts with aim/power/curve, goalkeeper AI, result flow, and behind-the-shooter camera.
7. Add five-a-side matches, team tactics, match clock, score state, tournament brackets, and local progression.
8. Build the five-zone football city with streamed chunks, minimap, landmarks, checkpoints, and fast travel.
9. Add the five-mission story, dialogue/subtitles, short camera-rail scenes, chapter select, ending, and credits.
10. Profile, optimise, run browser/device QA, then build and verify the Capacitor Android APK from the exact tested web commit.

## 3. Initial asset list

Search and select assets in this order; do not download an asset until its licence and technical budget have been checked.

| Asset | Target | Initial budget | Preferred source / fallback |
|---|---:|---:|---|
| Humanoid footballer with rig and clips | 1 shared base rig, 40k faces maximum per hero model | 40k faces | Sketchfab CC0/CC-BY; otherwise procedural capsule placeholders |
| Floodlit football stadium | 1 modular environment | 200k faces maximum | Sketchfab CC0/CC-BY; procedural stands and lights until available |
| Football | 1 reusable ball | 2k faces | Sketchfab CC0/CC-BY; procedural sphere with panel material |
| Goal and net | 2+ reusable goals | 5k faces | Sketchfab CC0/CC-BY; procedural frame and net |
| Stadium floodlight | 4+ reusable light towers | 5k faces per asset | Sketchfab CC0/CC-BY; procedural poles and area/spot lights |
| Night HDRI / environment | 1 primary environment | compressed and sized for mobile | Poly Haven CC0; procedural sky fallback |
| Pitch grass, line paint, wet ground | tileable PBR textures | 1K props / 2K hero | CC0 material library or generated procedural textures |
| Crowd silhouettes / flags | instanced, low-detail crowd | keep draw calls bounded | procedural crowd cards/instances until a suitable licensed pack exists |
| City modular pieces | walls, fences, roads, trees, lamps | reusable modules with LODs | CC0 models or procedural mesh kit |
| Sound | ball, whistle, crowd, steps, UI, original score placeholder | compressed short effects | original recordings or CC0 with verified attribution |

**Asset access fallback:** if `SKETCHFAB_API_TOKEN` is not configured, do not stop the project and do not ask for credentials. Skip authenticated Sketchfab downloads, use procedural grey placeholders and eligible CC0 assets, and list the missing items in `ASSETS_NEEDED.md`. Never print or commit API tokens. Put local `.env` and any token-bearing files in `.gitignore`; use a repository Actions secret for automation. The 3DAI MCP source is optional and must not be claimed as used unless it is actually connected.

## 4. Gameplay foundations

### Free Training — milestone one

- Real-world units: 1 engine unit = 1 metre. Pitch baseline: 105 m x 68 m, with regulation-style markings and full-size goals.
- Display 22 players: 11 in the player-controlled team and 11 opponents. The first release may use low-detail placeholders, but all players must occupy the field and be individually represented.
- The player can control any teammate using a switch action. Teammate AI maintains formation and offers passing lanes; opponent AI closes space without teleporting or making impossible turns.
- Touch: left virtual joystick; right-side context buttons for pass, through pass, shoot, skill, sprint, and switch. Desktop: WASD/arrows, sprint modifier, pass, shoot, skill, and switch keys. Gamepad: left stick and configurable action mapping.
- HUD scales to phone safe areas and landscape first. Include left/right handedness option, button size/opacity, sensitivity, and remapping.
- Ball contact must be physics-driven, not a ball that teleports to a fixed point. Use PlayCanvas Ammo rigidbodies/collisions for the first implementation. Keep impulses, contact friction, rolling resistance, restitution, aerodynamic drag, spin decay, and Magnus curve stable under fixed-step simulation.
- Goalkeeper: position, track ball, react to shot direction, dive with bounded reaction time, recover, and return to position. A keeper must not be omniscient or unbeatable.
- Include reset-ball, reset-formation, and return-to-title controls. Training is endless and has no match timer.

### Penalties

- Aim by touch drag or mouse; separate power and curve input.
- Show a readable keeper and goal target. The player can change shot placement, height, power, and curve.
- Keeper decision-making is fair and seeded/reproducible for tests. Results include goal, save, miss, post/crossbar, and rebound.
- Behind-the-shooter camera is the default; add optional broadcast replay.

### Five-a-side and tournaments

- Five outfield players per side plus keepers, compact pitch, match clock, score, simple tactics, substitutions only if the UI stays manageable.
- Tournaments use local brackets and deterministic progression. Save results after each match.
- Training remains available from the main menu regardless of tournament progress.

### Story campaign

- A short 30–60 minute, five-mission campaign about a street footballer earning a city-club opportunity.
- Each mission should take 4–8 minutes, communicate its goal within five seconds, be completable without online services, and save after completion.
- Story missions are integrated into world venues, not separate disconnected levels.

## 5. Cinematic art and rendering rules

- Aim for photographic plausibility, not oversaturated arcade colours. Use physically based metal/roughness materials, real-world scale, sensible exposure, and a restrained grade.
- Main match setting: night stadium, visible floodlight beams where affordable, damp pitch variation, water/spray accents on hard shots, fabric response on kits, flags, and readable crowd movement.
- Use a suitable CC0 HDRI/environment where possible. The sky, environment lighting, and shadow direction must agree. Use a main shadow-casting directional source plus carefully budgeted local lights.
- Use current PlayCanvas render pipeline APIs from the pinned version. Evaluate ACES/AgX tone mapping, bloom, SSAO, TAA/SMAA, exposure, and depth of field individually. Do not assume an API exists because an older example used it.
- Gameplay camera: approximately 35–50 mm full-frame-equivalent field of view. Do not use depth of field during normal play. Use it only for short cutscenes/photo mode.
- Weathered/wet materials need roughness breakup and non-uniform reflections. Avoid making every surface glossy.
- Procedural placeholder models are acceptable during the first milestones; replace them only when a licensed, optimised, correctly rigged asset is available.

## 6. Audio, UI, accessibility, and saving

- Audio events: ball strikes by surface/contact type, kicks, net, whistle, footsteps, crowd layers, menu feedback, and goal reactions. Use distance-aware mix and duck score music beneath key events.
- Score: original procedural placeholder until a compatible CC0 score is found. Keep user-track slots under `public/assets/audio/music/`; list all used recordings and music in `CREDITS.md`.
- UI: title screen, mode select, in-game HUD, pause, Settings, Controls, Credits, chapter select, minimap, and results. Consistent font/spacing/accent. Avoid clutter over the play area.
- Accessibility: subtitles toggle and size, reduced camera shake, optional aim assistance, colour-safe team identifiers (colour plus shape/number), remappable controls, audio sliders, and quality presets.
- Settings: Low / Medium / High / Ultra, master/music/SFX volume, controls, camera choice, HUD scale, subtitles, vibration, and performance overlay.
- Save schema includes version, settings, unlocked venues, story mission, tournament state, collectibles, and discovered fast-travel points. Invalid or old saves must fall back safely instead of crashing.

## 7. World and narrative

The authoritative world layout is in `WORLD.md`; the mission details are in `STORY.md`. The five venues are Street Cage, School Pitch, Training Ground, City Stadium, and National Stadium. Each needs a skyline-readable landmark, distinct lighting/weather mood, and a reason to revisit.

- Points of interest should appear every 20–40 seconds of normal travel.
- Gate story progress softly: let players see the next venue/landmark before the route opens.
- Load nearby zone chunks and their GLBs asynchronously; unload distant chunks only when safe. Use LODs, frustum culling, instancing, and distance-based density.
- Keep core Training Ground and the current match scene loaded locally. World streaming must not break offline training.
- Minimap/map includes discovered landmarks, player marker, objective marker, checkpoints, and unlocked fast travel.

## 8. Performance and QA targets

Targets are budgets to measure, not claims to make:

| Target device class | Quality | Resolution / frame target |
|---|---|---|
| Apple M1 / RTX 3050-class laptop | High | 1080p, target 60 fps |
| Integrated laptop graphics | Low | target 30+ fps |
| Recent Android phone | Low/Medium | dynamic 720p–900p, target 30 fps |
| Higher-end Android phone | High | dynamic resolution, target 60 fps where thermals allow |

- High preset scene budget: fewer than 400 draw calls, fewer than 2 million visible triangles, hero textures up to 2K, props generally 1K, initial download below 80 MB before optional streaming.
- Use instancing for repeated players/props where animation technique permits. Use LODs above 20k triangles, frustum culling, texture compression, and no shadow maps for tiny props.
- Benchmark for three seconds on first launch and choose a conservative preset. The user can override it in Settings. Re-check after scene/mode changes.
- Performance overlay reports average fps, 1% low, draw calls, visible triangles, texture memory if exposed, device/backend, and resolution scale.
- Test fixed 1600x900 browser captures and phone landscape. Capture camera bookmarks `?shot=1..6`; freeze simulation for stills. A bot replay should drive the same input layer as a player.
- Browser QA: build, typecheck, Playwright run, screenshot capture, console-error check, and 20-second scripted play. Android QA: APK installs, launches, runs training, handles pause/resume, rotation lock, safe areas, and saves progress.
- If a browser, GPU, or physical device is unavailable, report the check as **not measured**. Never invent FPS, screenshot scores, successful installs, or realism scores. Continue with the tests that are available and log the limitation.

### Self-improvement loop

Run no more than five rounds per stage. Score lighting, materials, scale/grounding, composition, image quality, photographic plausibility, controls, physics, keeper fairness, camera, visual response, and console health. Fix the three weakest measured issues each round; avoid feature creep while polishing. Record actual before/after evidence and performance in `LOOP_LOG.md`. A stage may be marked complete only when the acceptance checks are measured or the unverified items are explicitly listed.

## 9. Build order and acceptance gates

**Stage A — playable training (first priority):** title screen → full 11-v-11 training → physics ball → player control/switch → basic AI → camera → touch/keyboard/gamepad → pause/settings. No other mode is allowed to delay this gate.

**Stage B — football modes:** penalties, goalkeeper tuning, five-a-side, match flow, and tournaments.

**Stage C — cinematic polish:** improved licensed player models/animations, cloth, stadium crowd/flags, wet-pitch response, replay, net ripple, sound mix, photo mode, and effects.

**Stage D — football city:** five venues, map, streaming, collectibles, fast travel, checkpoints, weather/time variation, and performance tests.

**Stage E — story:** five missions, subtitle dialogue, short camera-rail cinematics, chapter select, ending, and complete credits.

**Stage F — release:** production web build, Capacitor Android project, signed release configuration when a private signing key is supplied by the owner, debug APK for test installs, device tests, versioned changelog, and asset licence audit.

## 10. Security, licence, and release rules

- `.env`, keystores, signing passwords, Sketchfab tokens, and private credentials must never be committed or printed.
- Only CC0 and CC-BY assets are approved by default. Record source URL, creator, licence, changes made, and local filename. Ask before ShareAlike; do not use NonCommercial or NoDerivatives assets in the default build.
- If no permitted asset exists, retain a clearly listed placeholder rather than silently using a questionable model.
- Pin dependency versions and commit the lockfile. Use npm scripts as the documented source of truth.
- Build web first; package that exact build into Capacitor for Android. Never maintain a second gameplay codebase.
- Every release states engine/version, build commit, supported Android API level, known issues, and whether the APK is debug or release-signed.
- Keep the existing proof-of-concept APK available until the new Final Whistle APK has built and passed the minimum install/run checks.
