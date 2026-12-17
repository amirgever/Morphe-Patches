# amirgever - DeFit

[Add this fork to Morphe](https://morphe.software/add-source?github=amirgever/Morphe-Patches) or [download the DeFit-only bundle](https://github.com/amirgever/Morphe-Patches/releases/latest/download/defit.mpp).

## Set up a schedule

Patch DeFit with **Scheduled Sync**, complete sign-in and verify that manual sync works. Tap **Set up automatic sync**. Choose how often to start, pick a limit and check the next start before saving. If prompted, allow Alarms & reminders and return to save.

| Goal | Choose |
|---|---|
| Twice a day for 20 minutes | Daily → tap + for two starts → tap either time to edit → Duration → 20 min |
| Every Sunday for 10 km | Weekly → Sun → choose a time → Distance → 10 km |
| Every six hours for 30 minutes | Custom → 6 hours → Duration → 30 min |

Daily and weekly times follow the local clock. Custom starts one interval after saving or resuming and supports 15 minutes to 365 days. Existing interval schedules keep their next start. Android may delay alarms. Distance checks happen at DeFit updates and can overshoot the target.

**Pause** suspends future starts. **Sync now** uses the saved limit without moving the next start. **Stop session** ends just the current scheduled run. An active sync skips overlapping starts. Edits affect future sessions. The manual kilometer field works separately.

## Updates and testing

The [upstream workflow](https://github.com/amirgever/Morphe-Patches/actions/workflows/release.yml) checks stable releases every six hours. It merges only DeFit files against the last imported commit. Unrelated changes are ignored. Build or merge failures leave the active source in place and open an issue. Both main and dev serve the same bundle.

Run `bash scripts/build.sh` with JDK 21, Android SDK 36 and build-tools 36.0.0. This compiles against Morphe Desktop 2.7.0, tests recurrence, checks the DeFit-only catalog and applies Scheduled Sync to the upstream modified 0.8.2a fixture. Run `PYTHONPATH=scripts python3 tests/upstream_test.py` for the importer. With ANDROID_SERIAL set to a disposable emulator, run `bash tests/emulator.sh` to exercise alarms and session limits or append `Preview` to try the UI in an isolated app.

Live account sync and experimental 0.9.3 are unverified.

## Credits

[DanielTheManiel](https://github.com/Dan1elTheMan1el/Morphe-Patches) created the original DeFit patches, including the session distance tracker and automatic distance stop. [amirgever](https://github.com/amirgever) added Scheduled Sync and maintains this DeFit-only distribution for use with Morphe.

<!-- PATCHES_START EXPANDED -->
> **[v1.13.0](https://github.com/amirgever/Morphe-Patches/releases/tag/v1.13.0)**&nbsp;&nbsp;•&nbsp;&nbsp;`main`&nbsp;&nbsp;•&nbsp;&nbsp;8 patches total
<details open>
<summary>📦 DeFit&nbsp;&nbsp;•&nbsp;&nbsp;8 patches</summary>
<br>

**🎯 Supported versions:**

| 0.8.2a | 🧪&nbsp;0.9.3 |
| :---: | :---: |

| 💊&nbsp;Patch | 📜&nbsp;Description | ⚙️&nbsp;Options |
|----------|----------------|-----------|
| [Auto Stop After Distance](#auto-stop-after-distance) | Adds a km field to the main screen; entering a distance stops sync automatically once the current session reaches it. |  |
| [Custom Branding](#custom-branding) | Changes DeFit's app name, header title, and displayed version. | • App name<br>• Top bar text<br>• Version |
| [Login Fix Tutorial](#login-fix-tutorial) | Adds an in-app Google Fit login setup guide and a button to copy the installed APK's signing SHA-1. |  |
| [Material You Theme](#material-you-theme) | Uses Android 12+ wallpaper-derived colors and enables safe system Force Dark without changing DeFit's AppCompat theme parent. |  |
| [Remove Bottom Banner Ad](#remove-bottom-banner-ad) | Removes DeFit's bottom banner-ad container from the main layout. |  |
| [Scheduled Sync](#scheduled-sync) | Schedule daily, weekly or custom syncs with a time or distance limit. |  |
| [Session Distance Notification](#session-distance-notification) | Shows the total distance added during the current sync session in the persistent notification. |  |
| [Unlimited Time Bypass](#unlimited-time-bypass) | Removes DeFit's active-time limit entirely so sync never expires and the time-remaining readout stops counting down, then hides the ad-time UI. Only the on/off sync switch matters. |  |

</details>

<!-- PATCHES_END -->
