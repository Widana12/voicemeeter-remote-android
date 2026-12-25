# VM Remote (Android)

Remote control for **Voicemeeter** (Standard, Banana and Potato) on a Windows PC on your local Wi-Fi. Kotlin + Jetpack Compose app that talks to the VM Agent on the PC.

| Part | Repository | What it is |
| --- | --- | --- |
| **VM Remote** | this repo | Android app |
| **VM Remote Desktop** | [voicemeeter-remote-desktop](https://github.com/Widana12/voicemeeter-remote-desktop) | Windows tray app on the PC: runs the agent, shows the pairing code, answers auto search — recommended |
| **VM Agent** | [voicemeeter-agent](https://github.com/Widana12/voicemeeter-agent) | the Node HTTP agent that runs on the PC (bundled inside the desktop app) |

Package `id.senryuu.vmremote`, version 1.1.0 (versionCode 3), minSdk 26 (Android 8.0+), target/compile SDK 35. The Applications card needs VM Agent / VM Remote Desktop 1.1.0 or newer on the PC (1.1.2 or newer for the smart list that hides silent streams and keeps active apps listed).

## Features

- **Auto search** — finds the PC on the same Wi-Fi without typing an address. Broadcasts a UDP discovery probe on port `8797` (answered by vm-agent), with a parallel `/24` `GET /ping` sweep on port `8789` as fallback. Fills in the address and port automatically.
- **Connect** — the pairing code shown on the PC (plus address/port when entered manually). Verified with `GET /api/status` before saving.
- **Inputs** — mirroring the PC every 2 seconds, with an **Applications** card at the top:
  - **Applications** (like Voicemeeter Potato's Master Section app rows) — every app using audio on a virtual input (Desktop, AUX, VAIO3): its icon and name, which virtual input it plays into ("Plays into Music"), a 0–100% volume fader, an **M** mute button and a live peak level meter that turns amber/red near clipping. Refreshed 4 times a second while the Inputs tab is open. An app appears once it produces sound and then stays listed while its audio session is open — a voice chat going quiet between sentences does not vanish and reappear; silent streams that never played (idle emulators) stay hidden (needs Desktop / Agent 1.1.2 on the PC).
  - every input strip (hardware and virtual):
  - Gain fader (−60…+12 dB) with a ↺ reset button that returns it to 0 dB (the value also resets when tapped), Mute, Solo, Mono, M.C
  - Routing chips A1–A5 and B1–B3 (the set shown adapts to Voicemeeter Standard / Banana / Potato)
  - Expandable **Tone, dynamics & sends** panel: physical strips get Comp / Gate / Denoiser sliders plus their detailed settings (Comp Gain In, Ratio, Threshold, Attack, Release, Knee, Gain Out, Make-up; Gate Threshold, Damping, Sidechain, Attack, Hold, Release; Denoiser Threshold, Bypass, Learn); virtual strips get Bass / Med / Treble (EQGain1–3) and Audibility; all strips get IntelliPan (Pan X/Y), Colour (Color X/Y), FX sends (Reverb, Delay, FX 1, FX 2) and Post flags
  - **Rename** any strip label
- **Outputs** — every bus (A1–A5, B1–B3 for Potato): Gain (with the same ↺ 0 dB reset button), Limit, Mute, Mono (cycles Off → On → Reverse), EQ on, EQ A/B, bus **Mode** menu (Normal, A+B Mix, B Mix, Repeat, Composite, TV Mix, Upmix 2.1/4.1/5.1, Center/LFE/Rear/Left/Right only), plus an expandable **Returns & options** panel with Reverb / Delay / FX 1 / FX 2 returns and Sel / Monitor, and **Rename**.
- **FX** — internal Reverb and Delay On and A/B switches, plus a Voicemeeter summary (type, version, input/output counts).
- **Devices** — lists the Voicemeeter input and output devices from the PC; tap a bus or input to pick a new device (MME / WDM / KS, ASIO on A1 only), with a confirmation because changing a device briefly restarts Voicemeeter's audio engine.
- **Settings** — connection details, **Auto search for PC**, and an in-app updater: **Check automatically** looks for a new build when Settings opens, **Check for updates** asks the agent for `GET /api/app/latest`, downloads the APK from `GET /api/app/download` with progress and opens the system installer.

The app is LAN-only — it talks directly to the agent's HTTP port on the same Wi-Fi. Voicemeeter must be running on the PC; the app shows "Voicemeeter isn't running on the PC" otherwise.

## Getting started

1. On the PC, run **VM Remote Desktop** (the exe from the `voicemeeter-remote-desktop` releases), or the console agent `start-vm-agent.cmd` from `voicemeeter-agent`. Allow it on Private networks in Windows Firewall (TCP `8789`, UDP `8797`), and make sure Voicemeeter is running.
2. Install `VM-Remote-<version>-debug.apk` on the phone.
3. Open the app. It scans the Wi-Fi automatically; tap **Auto search for PC** if needed.
4. Enter the pairing code shown on the PC and connect.

## In-app updates

Phones get new versions from the PC agent: the app checks `GET /api/app/latest` when Settings opens (if **Check automatically** is on) or from **Check for updates**, downloads the APK with progress and opens the installer. To publish a build, run `vm-agent\publish-apk.cmd "notes"` on the PC after building.

## Build

Requirements: JDK 17 and Android SDK platform 35 with build-tools 35.0.0 (`local.properties` with `sdk.dir`). There is no Gradle wrapper; build with the system Gradle:

```sh
gradle assembleDebug
```

Output APK: `app/build/outputs/apk/debug/app-debug.apk`. Copy it to `output/VM-Remote-<version>-debug.apk`, then publish with `vm-agent\publish-apk.cmd`.

## Layout

| Path | What it is |
| --- | --- |
| `app/src/main/java/id/senryuu/vmremote/MainActivity.kt` | Activity entry point |
| `.../VmState.kt` | App state holder: connection, status, Voicemeeter state polling, coalesced fader writes, per-app audio sessions (250 ms poll on Inputs, optimistic overrides while a fader/mute write is in flight), devices, auto search, updater |
| `.../data/VmApi.kt` | HTTP client (`X-VM-Token`) and models for `/api/status`, `/api/state`, `/api/set`, `/api/text`, `/api/apps`, `/api/appvol`, `/api/devices`, `/api/device`, `/api/fx`, updater |
| `.../data/Discovery.kt` | Auto search: UDP 8797 probe + subnet `/ping` sweep |
| `.../data/VmPrefs.kt` | Saved host, port (default 8789), encrypted pairing code, preferences |
| `.../ui/` | Compose screens: `ConnectScreen`, `InputsScreen` (with `AppAudio` for the Applications card), `OutputsScreen`, `FxScreen`, `DevicesScreen`, `SettingsScreen`, shared `AutoSearch`, `Components`, `Theme`, root `App` |
| `app/src/main/res/xml/file_paths.xml` | FileProvider for the downloaded update APK |
