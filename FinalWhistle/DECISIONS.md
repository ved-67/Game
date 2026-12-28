# Final Whistle — Technical Decisions and Open Dependencies

## Chosen defaults

- Primary game implementation: PlayCanvas Engine + TypeScript.
- Build/dev: Vite.
- Mobile packaging: Capacitor Android. Browser and APK share the same game source.
- Engine baseline: PlayCanvas 2.25.0, pinned until an upgrade passes browser and device regression tests.
- Capacitor baseline: version 9. Official Android documentation currently lists Android 8 / API 26+ support; verify the installed WebView and device before setting final minSdk.
- Physics: PlayCanvas Ammo.js integration with a fixed simulation step.
- Models: GLB/glTF 2.0; glTF-Transform for optimisation.
- Save: versioned localStorage and IndexedDB asset cache.
- No login, server dependency, payments, ads, or online multiplayer in the first release.

## Device and rendering fallbacks

- Initialise WebGPU only when supported and stable; always retain a WebGL2 path.
- Use adaptive resolution and reduced effects on mobile.
- Low preset must disable expensive effects first (SSAO, heavy bloom, high shadow resolution, TAA, distant crowd animation) before reducing control responsiveness or simulation rate.
- The core Training Ground must not rely on streamed assets to start.

## Dependencies not assumed to be available

- Sketchfab API token: optional secret. If absent, use procedural placeholders and approved CC0 sources; never ask the user to paste secrets into chat.
- 3DAI MCP: not confirmed connected; do not claim a search was performed.
- Physical Android device and GPU benchmark: use only if actually available; otherwise mark device tests unverified.
- Release signing key: owned by the user and stored only as a protected CI secret. Debug APKs can be generated without it.

## Verified current technology references

- PlayCanvas Engine repository and npm installation: https://github.com/playcanvas/engine
- PlayCanvas npm release baseline: https://www.npmjs.com/package/playcanvas
- Capacitor documentation: https://capacitorjs.com/docs
- Capacitor Android support and setup: https://capacitorjs.com/docs/android

Recheck package versions, Android minimum API, and render APIs whenever dependencies are upgraded.
