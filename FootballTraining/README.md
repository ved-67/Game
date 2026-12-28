# Football Training — Free Training prototype

Original Android football game prototype inspired by the general style of mobile football games. No EA/FC branding, protected assets, player likenesses, or licensed audio are included.

## Included
- Runtime-generated full-size pitch, field markings, two goals
- 22 placeholder players: 11 blue and 11 red
- Switch between the 11 blue-team players
- Smooth follow camera
- Landscape-friendly Android touch HUD: joystick, sprint, pass, shoot, skill, switch
- Rigidbody football with kick impulses
- Unity Editor keyboard controls: WASD/arrows, Shift sprint, Space shoot, E pass, Tab switch

## Unity setup
1. Install Unity 2022.3 LTS or a compatible later LTS release.
2. Install Android Build Support, Android SDK & NDK Tools, and OpenJDK through Unity Hub.
3. Create a new 3D Core project.
4. Copy all C# files from Assets/Scripts into the project's Assets/Scripts folder.
5. Create an empty GameObject named TrainingGroundBootstrap in the first scene and attach the TrainingGroundBootstrap component.
6. Save the scene and add it to Build Settings / Build Profiles.
7. Switch platform to Android; set orientation to Landscape Left, package ID to com.vedant.footballtraining, and architecture to ARM64.
8. Build an APK in Unity, install it on a test phone, and test touch controls and performance.

## Controls
- Left virtual joystick: movement
- SPRINT: hold to run
- PASS: lower-power kick
- SHOOT: higher-power kick
- SKILL: angled touch
- SWITCH: next blue-team player

The red team is currently static opposition. This is a playable-foundation scaffold, not a finished commercial game: detailed player models, rigged animations, goalkeeper and teammate AI, advanced dribbling, stadium/crowd art, sound, settings, and device optimisation still need to be developed and tested.

## Build status
Source files are committed; no APK is included because Unity compilation and on-device testing have not been run in this environment.
