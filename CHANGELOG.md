- **Build toolchain refresh** — pin Android NDK r30 LTS `30.0.16248370` for the GitHub-ready build pipeline; runtime emulator code is unchanged.
# Changelog

## Stage 7.4 — Pre-build Hardening & Verification

- **Android plugin matrix** — align AGP 8.13.2 / R8 8.13.19 with KGP Android + Compose 2.3.10; KGP 2.4.21 needs R8 9.1.29 and is not matched by AGP 8.13.2
- **Gradle Wrapper alignment** — identify the bundled Wrapper JAR as the official Gradle 8.6 binary while the project pins the AGP-default Gradle 8.13 distribution; add a fail-closed HTTPS repair path that replaces the JAR only after matching Gradle's published 8.13 SHA-256
- **Early Gradle bootstrap** — verify wrapper properties, bootstrap Gradle 8.13 and validate its distribution checksum before fetching native dependencies or starting C/C++ compilation
- **Debug/release isolation** — keep independent CMake build directories; debug native core uses `RelWithDebInfo`, disables LTO and preserves symbols, while release remains optimized and may use LTO
- **ELF hardening** — validate all staged native libraries as ELF64/AArch64 shared objects, enforce 16 KiB PT_LOAD alignment/congruence, reject writable-executable segments, and validate GNU_RELRO layout
- **APK integrity** — verify required manifest, DEX and ARM64 `.so` entries, reject duplicate/empty required entries and run ZIP CRC verification
- **Portable toolchain paths** — canonicalize SDK/NDK paths and recognize Windows `aapt2.exe` as well as Unix `aapt2`
- **Documentation correction** — confirm required FEX nested-submodule files are present in this source archive while noting that Gitlink metadata is absent, so exact nested revisions still require a full Git checkout
- **Verification** — Bash/Python/XML/YAML/schema checks pass; validation layer passes 16 KiB/W^X/RELRO checks; 5 CPU skinning tests pass under ASan/UBSan; full APK build remains unverified because Android SDK/NDK/native dependency checkouts are absent and network DNS is unavailable in this environment

## Stage 7.3 — Full Source Audit & Reproducible Android Build

- **Gradle compatibility** — align Kotlin Android and Compose plugins at 2.4.21 with AGP 8.13.2 / Gradle 9.1.0 initial Stage 7.3 baseline; the former Kotlin 2.2.21 version was outside its documented full-support range for this AGP/Gradle pair
- **Native dependency preflight** — replace the Windows-only `NC_DEPS` path, check pinned Vulkan/SDL3/libslirp/NV2A sources before configuring, and fail clearly when required FEX nested submodules are incomplete
- **No silent partial core** — missing SDL3 now stops configuration instead of silently omitting `hakuxcore`
- **Pinned dependency preparation** — add `tools/native/prepare-deps.sh` for the same third-party revisions used by CI and exact FEX submodule initialization in full Git checkouts
- **One build path** — add `tools/native/build-android.sh` to validate toolchain/dependencies, run state-lock validation and HLE host tests, build the ARM64 native core, stage fresh JNI libraries, then assemble the APK
- **Stale artifact protection** — validate native `.so` outputs before staging and remove an old APK before packaging so a stale artifact cannot be mistaken for a new build
- **CI parity** — update the Android workflow to use the same preparation/build scripts and upload the resulting debug APK
- **Verification boundary** — shell/Python/XML checks and isolated CPU-skinning sanitizer tests pass; a full APK build remains unverified in this environment because the Android SDK/NDK and pinned native dependency sources are absent and Gradle distribution download cannot resolve `services.gradle.org`

## Stage 7.2 — Optional NV2A CPU Software Skinning

- **Real CPU transform path** — implements the NV2A fixed-function 2/3/4-bone weighted model-view and inverse-model-view blend for eligible immediate, inline, and vertex-array draws
- **Vulkan compatibility path** — pre-skinned vertices use a dedicated internal FF shader key to avoid applying bone transforms twice; the original object-space position is preserved for object-coordinate texgen
- **Safe fallback** — programmable vertex shaders, non-float/unsupported attributes, missing required normals, guest zero-copy bindings, oversized draws and per-frame budget overflow remain on the existing Vulkan GPU skinning path
- **Bounded mobile workload** — opt-in, off by default, up to 4096 vertices per draw and 16384 vertices per frame; exact vertex-data ranges are validated before any source stream is mutated
- **Settings** — global Graphics switch and per-game override; `softskin=0|1` is passed at launch and `HAKUX_HLE_SOFTWARE_SKINNING` is read by the push-buffer decoder
- **Timing preserved** — the helper performs only vertex data transforms; it does not alter CPU interpreter/JIT clocks, guest vblank, audio timing, frame pacing, or render scale
- **Verification** — CPU transform unit tests cover all six skin modes and shader-generation tests cover the pre-skinned Vulkan FF path; full Android/native integration build and physical-device performance testing remain required

## Stage 7.1 — Graphics Compatibility & Texture Upload Options

- **Skip buffer effects** — optional per-game switch skips only NV2A depth-to-colour and colour-to-depth conversion passes; visual effects relying on them may disappear
- **Disable culling** — exposes the existing triangle face-culling workaround as an opt-in per-game compatibility setting; it can increase overdraw and is not recommended as a default FPS optimization
- **Lazy texture caching** — optional content-hash check skips redundant Vulkan texture uploads only when the submitted object's metadata and payload match; changed textures still upload normally
- **Software skinning** — initial UI placeholder was replaced in Stage 7.2 by an opt-in CPU path for supported NV2A fixed-function draws; unsupported programmable shaders and vertex formats continue through Vulkan GPU skinning
- **Settings coverage** — global Graphics settings, per-game overrides for the implemented options, Indonesian and default-language descriptions, and launch-time native arguments
- **Compatibility defaults** — all three implemented options are off by default; Xbox CPU/JIT timing, guest vblank, audio, and game timing are untouched

## Stage 6.2 — Session-Locked Vulkan Half-Scale

- **Stable render dimensions** — the first valid Vulkan `DEVICE_CREATE` locks the HLE render scale for the entire backend session; in-game `DEVICE_RESET` commands keep the same scale even if a thermal request changes later
- **Stable bilinear presentation** — Eco / low-load / launch-thermal profiles and any 0.5× game lock bilinear upscaling with FXAA off and stable averaging, ignore live debug-property changes, and clear stale debug overrides between games without overwriting saved user filter preferences
- **Thermal safety without mid-game jumps** — Android thermal callbacks remain active for warnings and status display, but they no longer issue live render-scale changes; a new conservative scale is selected on the next game launch
- **Xbox timing preserved** — CPU/JIT, guest vblank, audio and game timing are untouched; no forced frame drops, sleeps or FPS cap were added
- **Regression test** — added a native HLE unit test covering first-valid-scale selection, reset stability, and invalid-request fallback

## Stage 6 — Adaptive FPS & Thermal

- **Refresh-aware frame pacing** — Android receives a read-only 50/60 Hz Xbox video-mode hint (including supported mod multipliers); no forced host FPS cap or guest vblank change is introduced
- **Thermal render-scale ladder (original implementation)** — at moderate thermal status, render scale was limited to 1×; at severe status, 0.5× was requested and restored after a cooldown; Stage 6.2 replaces live/reset-driven changes with session-locked launch-time selection
- **Xbox timing preserved** — thermal adaptation no longer toggles uncapped presentation; saved per-game and global settings remain intact
- **Policy tests** — added JVM tests for refresh-rate hints and thermal render-scale boundaries

## v1.3.0

Xbox Live through Insignia, and game fixes.

### Xbox Live
- **Insignia** — Settings → Network → Connection → Xbox Live: Insignia connects the console to Insignia, the revival of the original Xbox Live: Live games sign in, find matches and play online. If your Internet provider blocks Insignia's DNS server, point it at a computer running insigniaDNS instead
- **Xbox Live setup** — Settings → Network → Xbox Live setup walks you through it, one step at a time: the connection, the Xbox dashboard, registering the console with Insignia's Setup Assistant (downloaded for you), then making or recovering your account in the dashboard
- **Dashboard** — the library's Dashboard button (top left) starts the Xbox dashboard from the console's hard disk, where Xbox Live accounts are made and recovered. The first time, it installs the dashboard from a zip of its files (dashboard 5960) that you provide: hakuX doesn't include one
- **Title updates** — a game's Xbox Live update, once downloaded, starts with the game. Forza Motorsport's 60 and 120 fps mods cover its update too

### Games
- **Fable: The Lost Chapters** — the hero's face and arms are no longer black or noise
- **Morrowind** — no longer freezes when you leave a building: disc and hard-disk reads now take a little time, as on the console. The inventory's character is drawn properly: it no longer stands on red with a black band over its head, or leaves ghost copies of itself around it when you change gear after a load
- **Halo 2** — the fog no longer shows as stripes that move with the camera, and with the scope up the view around it is dimmed with black lines, not light blue
- **Munch's Oddysee** — no dark box over the ground under the characters' shadows
- **Project Zero II (PAL)** — no longer hangs on its first frame
- **Amped 2** — no longer crashes as its first level loads
- **Mortal Kombat: Shaolin Monks** — the models no longer explode on Mali-G57 GPUs
- **Burnout 2: Point of Impact** — no longer crashes as it starts
- **Def Jam: Fight for NY** — no longer freezes on one frame at the intro cutscene: while hakuX holds a game up (such as while its shaders compile), the game's clock now waits too
- **Double-S.T.E.A.L: The Second Clash** — no longer stops as its first scene begins, and the screen is no longer black, also after loading a savestate
- **Soldier of Fortune II: Double Helix** — no longer crashes when you skip an intro movie
- **Touge R** — races are no longer black under the HUD

### Performance
- **Network** — with the network on (system link or XLink Kai), the console no longer keeps most of a CPU core busy

### App
- **On-screen controls editor** — its toolbar wraps onto more rows on narrower screens, such as 4:3 handhelds, instead of pushing buttons off the edge

## v1.2.0

System link, stability and compatibility improvements.

### Network
- **System link over your network** — Settings → Network → System link → LAN: hakuX devices on the same Wi-Fi network find each other as Xbox consoles on a LAN do. Devices the network's broadcasts don't reach, on another subnet or a VPN such as ZeroTier or Tailscale, are added by address under Other consoles
- **XLink Kai** — system link over the Internet through an XLink Kai engine running on a computer on your network; its web page picks the game's arena
- **Console identity** — each console has its own serial number, network address and online key. A device whose hard disk was copied from another one offers to make itself a new identity, since two consoles with one identity can't see each other


### Games
- **Sega GT 2002** — the cars have their paint, reflections and sun highlights
- **Doom 3** — no longer crashes as its main menu loads
- **Fatal Frame II** — starts and reads its disc in the order it asks for
- **AirForce Delta Storm** — answers the controller and the on-screen controls (it ignored all input)
- **Silent Hill 2** — no longer crashes when it loads a room
- **Splinter Cell: Double Agent** — no longer closes on boot
- **Super Monkey Ball Deluxe** — its title movie plays and its movies aren't black
- **Ultimate Spider-Man** — no longer crashes a second into boot
- **Grand Theft Auto III** — no longer shows its bad-disc screen
- **Project Gotham Racing 2** — the attract replay no longer goes black
- **Dungeons & Dragons Heroes** — the tutorial's prompts show
- **Sound** — games that hold their voices while the sound engine updates them, or stop a voice as it changes, no longer freeze or play a stopped voice on

### Performance
- **Fewer stutters with Turnip** — frames reach the screen without a CPU wait in front of each one

### App
- **Controllers** — only the players with a controller are plugged into the console (player 1 always, for the on-screen controls), and a controller plugs in or out as it connects, disconnects or is assigned to another player, without restarting the game

## v1.1.0

GPUs beyond Adreno (experimental).

### GPUs
- **Mali, Xclipse and PowerVR (experimental)** — hakuX runs on GPUs other than Adreno: features they lack are replaced (BC and 4444 textures decoded up front, standard border colours, the push block in a buffer, D32S8 depth), and known driver bugs are worked around (`hw/xbox/hle/vk/quirks.c`). Burnout 3 and Mercenaries run cleanly on a Pixel 8 (Mali-G715)
- **Vulkan 1.1 drivers** — GPUs whose drivers stop at Vulkan 1.1 (Valhall Mali on older or vendor-capped drivers, Qualcomm's own older drivers, early Xclipse, PowerVR BXM) run through a compatibility layer (`hw/xbox/hle/vk/compat.c`)
- **Older GPUs without descriptor indexing (experimental)** — Bifrost Mali (G71, G72, G76, G52) and PowerVR Rogue: each draw binds its own textures, and depth is clamped in the shader where the GPU can't
- **Adreno** — unchanged: every replacement is off where the GPU has the feature.

### App
- **GPU driver** — a screen of its own (Settings → GPU driver): the system driver and the stored packages in one list, with their versions and authors. Packages are checked when added and can be deleted (deleting the one in use goes back to the system driver)
- **Turnip recommended** — a Qualcomm phone running its own driver older than Vulkan 1.3 suggests a Turnip driver once, from the library
- **Back key** — the device's back key opens the in-game menu, from any input, including the Retroid Pocket 5's own Back. A controller with both Back and Select keeps Back for the menu; on one without a Select key, Back is the Xbox Back button
- **Dark theme** — Settings → Display → App theme: the phone's, light or dark; the in-game menus follow it, in the app's green rather than Android's teal
- **Controller navigation** — the app works with a controller: the focused item stands out (a game is outlined in green), A selects, B goes back, and Y or Select opens a game's menu. The search field opens the keyboard only on A, the library has a refresh button, the mapping sliders move with left and right, release notes scroll, and X deletes a savestate from the in-game Load state list


## v1.0.0

A new core replaces xemu's QEMU-based one.

### New core
- **CPU** — the Xbox's x86 code runs on a FEX JIT (FEXCore fork), and the Xbox kernel is reimplemented natively (`native/kernel`): no QEMU
- **GPU** — the NV2A push buffer is decoded into Vulkan (HLE, `hw/xbox/hle`). Custom drivers (Turnip) load through adrenotools; driver-specific workarounds are quirks (`hw/xbox/hle/vk/quirks.c`, `debug.hakux.quirks`)
- **Audio** — the MCPX APU runs on the core's own services (`native/dev/apu`), out through AAudio
- **Savestates** — per game, in slots, with the hard disk's files
- **Mods and cheats** — per game, from `mods/` (library long-press "Mods & cheats"): XBE patches and replaced disc files; 60 and 120 fps mods for 13 games (`mods/README.md`, generators in `tools/mods`)
- **Controllers** — each physical controller routed to a player with its own mapping; the on-screen controller adds to player 1

### New features
- **Updates** — hakuX looks for a newer release on GitHub when it starts and on demand (Settings → Updates); one found shows its notes and installs from there
- **Frontends** — a game launched from ES-DE or another frontend returns to it when it closes
- **Console clock** — follows the phone's time and time zone, or a time set by hand (Settings → Console → Clock)
- **Start errors** — a game that can't start says why (the file can't be read, isn't an Xbox disc, or its program can't load) and goes back to the library
- **Mods** — Halo 2's 60 fps mod draws characters, vehicles and objects at 60; DOA2's 120 fps mod keeps the select screen's legend

### Performance
- **No pipeline-cache stutter** — each game keeps its own pipeline cache, written only after new compiles; the one shared by every game was rewritten every few seconds and froze the picture for 0.2–0.8 s (Ninja Gaiden Black)
- **Audio** — about 32 ms of latency instead of 128 ms, and less CPU for the sound engine
- **GPU emulation** — faster push-buffer decoding, texture unswizzling (NEON) and hashing, fewer lookups per draw
- **Savestates** — compressed on several threads (a Halo 2 save: 9.6 s to 3.9 s)
- **Idle frames** — the screen isn't redrawn when nothing changed, and the on-screen controller redraws only what changed
- **Disc reads** — a large read waits only its own thread, not the whole game
- **Library** — folders scanned in one pass (38 games: 270 ms to 63 ms)

### App
- **On-screen controller** — the menu button is a green dot
- **Large screens** — Android 16 keeps the landscape lock (the app is declared a game)
- **Storage** — JIT symbol maps left by earlier builds (gigabytes on some devices) are deleted at start
- **Backups** — hakuX's data is left out of Android's cloud backups and device transfers
- **Library** — savestate thumbnails and driver ZIPs load off the main thread

## v0.3.1

### New Features
- **Persistent log capture** — logs kept per session, rotated

### Improvements
- **Texture decompression** — S3TC decoded on several threads; 3D textures no longer use native BC (it corrupted BC3)
- **Surface eviction** — lazy, without a GPU finish per eviction, and no download for VRAM data that is never read
- **Texture cache** — no thrashing from an aggressive memory budget trim
- **Profiling** — all instrumentation behind `NV2A_PERF_LOG` (off by default)
- **XISO conversion** — extract-xiso replaces the Rust xdvdfs converter (no Rust/Cargo dependency)

## v0.3.0

### New Features
- **Per-game settings** — overrides per game in the settings UI
- **Xbox dashboard** — dashboard management, HDD tools, Insignia networking (NAT)
- **Texture dump and replacement**
- **Game compatibility quirks** — a per-game layer (Fable's cycle-breaker)
- **Debug log export** — from the settings
- **Skip boot animation** toggle

### Improvements
- **Vulkan** — native BC texture upload when the GPU has it, batched render sync, NEON blits, descriptor management without bindless textures
- **Vertex shaders** — the emulator stub replaced; uniform uploads optimized
- **Audio** — aligned with x1_box
- **Emulator process** — runs separately again (`:xemu`)
- **XISO** — the original ISO kept after conversion

### Bug Fixes
- Surface eviction VRAM corruption and stale texture sampling
- Vulkan pipeline exhaustion and eviction crashes
- A crash on a quick emulation restart (RCU)
- The 30 fps trap
- XISO conversion launching the original file when SAF renamed the output

## v0.2.1

### Bug Fixes
- **Fix HDD corruption** — restore block device flush on app terminate and background to persist QCOW2 metadata. Cache partition clear now uses synchronous writes
- **Fix game freeze on TB flush** — disable post-flush rewarm on Android which could hang on self-modified code
- **Fix TB cache prewarm crash** — disable startup prewarm on Android. Add build hash to tb_cache.bin for auto-invalidation on new builds
- **Fix on-screen controller hidden on some devices** — filter out virtual/internal devices (accelerometers, gyroscopes) that falsely report as gamepads

### Improvements
- **Simplified FPS overlay** — shows only FPS count
- **Unified log tags** — all logcat output uses hakuX prefix. Filter with: `adb logcat | grep hakuX`
- **HDD cache clear on background thread** — prevents ANR on large images

## v0.2.0

### New Features
- **OpenGL ES renderer** — experimental alternative to Vulkan, selectable in Graphics settings
- **EEPROM editor** — change Xbox language, video standard, resolution modes, aspect ratio, refresh rate
- **Settings index** — reorganized into 4 sections: hakuX Data, Graphics, Debug, EEPROM
- **System file pickers** — change MCPX ROM, Flash ROM, HDD image from settings
- **HDD export** — save a copy of the Xbox HDD to any folder
- **Games folder in settings** — moved from library screen to settings
- **Game search** — search bar with live filtering in game library
- **Pull-to-refresh** — swipe down to rescan games folder
- **XISO progress bar** — real progress tracking across copy/convert/save phases
- **XISO integrity check** — verifies XISO before launch, auto-rebuilds from ISO if corrupt

### Improvements
- **Controller overlay** — D-pad/stick repositioned, LS/RS as separate buttons, menu button, swipe-up gesture, trigger axis fix (-1.0 for release), per-pointer tracking
- **Pause menu** — actually pauses emulation, simplified UI
- **NEON optimizations** — S3TC decompression and texture swizzle (benefits both renderers)
- **XISO conversion** — staged in temp directory, clean up on interruption, write permission check
- **FPS overlay** — shows driver info or "OpenGL ES" label, frame pacing, shader stats
- **Clear code cache** button in Debug settings
- **Graceful VK texture LRU handling** — skip instead of crash when cache exhausted

### Bug Fixes
- Fix TB cache crash when FP settings change between sessions
- Fix pause/resume not working from in-game menu
- Fix GLES geometry shader crash (gl_PointSize unavailable without extension)
- Fix GLES shader version detection (was hardcoded to 320, now auto-detected)
- Fix shader link failure crash (graceful fallback instead of assert)
- Fix shared GLSL changes breaking VK (gated behind renderer check)

### Rebranding
- Package renamed to `com.rfandango.haku_x`
- Debug builds install alongside release (`com.rfandango.haku_x.debug`)

## v0.1.0

- Initial release


## Stage 6.1 — 0.5× Eco Render Profile

- Added an opt-in global 0.5× render-scale Eco profile for all newly launched games.
- Eco mode forces FXAA off and bilinear upscaling while preserving saved per-game settings.
- Eco mode does not request Android sustained-performance mode; thermal monitoring remains separate.
- Kept Xbox guest timing, vblank, CPU/JIT, audio, and uncapped preference unchanged.
- Preserved the HLE small-surface 1× compatibility exception.
