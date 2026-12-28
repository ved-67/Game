# Football Training — Free Training prototype

Original Android football game prototype inspired by the general style of mobile football games. No EA/FC branding, protected assets, player likenesses, or licensed audio are included.

## Included
- Runtime-generated full-size pitch, field markings, and two goals
- 22 placeholder players: 11 blue and 11 red
- Switch between the 11 blue-team players
- Smooth follow camera
- Landscape-friendly Android touch HUD: joystick, sprint, pass, shoot, skill, switch
- Rigidbody football with kick impulses
- Unity Editor keyboard controls: WASD/arrows, Shift sprint, Space shoot, E pass, Tab switch
- Unity Editor menu command to create and configure the training scene automatically

## Build the Android APK
1. Install Unity 2022.3 LTS or a compatible later LTS release.
2. In Unity Hub, install Android Build Support, Android SDK & NDK Tools, and OpenJDK.
3. Create a new 3D Core project.
4. Copy the contents of this folder's Assets directory into the new Unity project's Assets directory.
5. Let Unity compile, then use **Football Training → Create Free Training Scene** from the top menu.
6. Open Build Profiles / Build Settings, select Android, and switch platform.
7. Confirm Landscape Left and ARM64 in Player Settings. The scene builder sets package ID to com.vedant.footballtraining.
8. Build an APK, install it on a test phone, and check touch controls and performance.

## Controls
- Left virtual joystick: movement
- SPRINT: hold to run
- PASS: lower-power kick
- SHOOT: higher-power kick
- SKILL: angled touch
- SWITCH: next blue-team player

The red team is currently static opposition. This is a foundation prototype, not a finished commercial game: detailed player models, rigged animations, goalkeeper and teammate AI, advanced dribbling, stadium/crowd art, sound, settings, and device optimisation still need development and testing.

## Build status
Source files are committed; no APK is included because Unity compilation and on-device testing have not been run in this environment.
