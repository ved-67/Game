# Football Training — Android prototype

An original FC Mobile-inspired free-training prototype. This is a separate Unity project scaffold inside the repository; the existing BarSense Android app remains untouched.

## First playable milestone
- Landscape 3D training pitch
- 22 placeholder players (two teams)
- One controllable player with player switching
- Ball with Rigidbody-based kick response
- Basic follow camera
- Designed for later Android touch controls and APK packaging

## Requirements
- Unity 2022.3 LTS or newer (3D Core template)
- Android Build Support, Android SDK & NDK Tools, and OpenJDK modules installed through Unity Hub

## Setup
1. Create a new **3D Core** Unity project.
2. Copy the C# files from `Assets/Scripts` into the same folder in the Unity project.
3. Create an empty GameObject named `TrainingBootstrap` and attach `TrainingGroundBootstrap`.
4. Press Play. The bootstrap creates a pitch, goals, placeholder squads, ball, and camera at runtime.
5. Set Build Settings to Android, switch platform, set orientation to Landscape Left, and configure the package identifier before building.

## Current limitations
This is the first code scaffold, not a finished FC Mobile-scale game or a compiled APK. Player models, animations, stadium art, touch joystick UI, advanced AI, and polished ball control are follow-up milestones. The 22 players are simple runtime placeholders so the first scene can be tested without paid assets.

## Controls in this scaffold
- WASD / arrow keys: move the selected player
- Space: kick the ball when close
- Tab: switch to the next player

Android touch controls are planned for the next milestone.
