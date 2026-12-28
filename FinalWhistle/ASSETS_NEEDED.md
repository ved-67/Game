# Final Whistle — Asset Register

This file tracks placeholders and the assets needed to replace them. Nothing listed as pending may be presented as an already downloaded or licensed asset.

| Priority | Needed asset | Technical budget | Intended use | Approved source/licence | Status |
|---|---|---:|---|---|---|
| P0 | Humanoid footballer rig + locomotion/shoot clips | 40k faces per hero model | Shared player base and team animation | Sketchfab CC0/CC-BY or original | Placeholder required |
| P0 | Football model/material | 2k faces | Ball and close-ups | Sketchfab CC0/CC-BY or procedural | Procedural placeholder |
| P0 | Goal frame and net | 5k faces | Training and stadiums | Sketchfab CC0/CC-BY or procedural | Procedural placeholder |
| P0 | Floodlight tower | 5k faces | Training Ground and stadium lighting | Sketchfab CC0/CC-BY or procedural | Procedural placeholder |
| P1 | Floodlit football stadium modules | 200k faces total target | Stands, roof, concourse | Sketchfab CC0/CC-BY or original | Placeholder required |
| P1 | CC0 night HDRI | Mobile-sized compressed maps | Image-based lighting and sky | Poly Haven CC0 preferred | Pending |
| P1 | Grass, wet turf, painted lines | 1K–2K textures | Pitch materials | CC0 or original | Pending |
| P2 | Crowd and flags | Instanced/low-detail | Match atmosphere | CC0/original | Procedural placeholder |
| P2 | City modular kit | LOD-ready shared meshes | Five football-city zones | CC0/original | Procedural placeholder |
| P2 | Ball, whistle, crowd, footstep SFX | Compressed | Gameplay sound | Original/CC0 | Procedural placeholders |
| P2 | Cinematic score | Layered stems | Story and menus | Original/verified CC0 | Procedural placeholder |

## Download and optimisation gate

For every candidate model, record UID, title, creator, source URL, licence label, face count, GLB size, texture resolution, animation count, and local destination before importing. Reject unknown, NonCommercial, or NoDerivatives licences. Ask the owner before ShareAlike. Credit CC-BY assets exactly as required.

Optimise approved GLBs with glTF-Transform. Use Meshopt for geometry and WebP or KTX2/Basis textures where the target-device support and visual tests justify them. Normalise units to metres, ground the pivot, and align the model consistently before adding it to the asset manifest.

If Sketchfab credentials are unavailable, skip authenticated downloads without blocking development. Use procedural placeholders or other verified CC0 content. Never write a token to logs, source control, a screenshot, or the in-game UI.
