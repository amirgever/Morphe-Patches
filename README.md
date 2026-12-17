# amirgever - DeFit

[Add this fork to Morphe](https://morphe.software/add-source?github=amirgever/Morphe-Patches) or [download the DeFit-only bundle](https://github.com/amirgever/Morphe-Patches/releases/download/v1.12.0/defit.mpp).

1. Patch DeFit 0.8.2a with **Scheduled Sync**. Complete sign-in and verify manual sync first.
2. Tap **Schedule…** beside the manual kilometer field. Choose hours or days between starts and hours or kilometers per session. For example, enter 6 hours and 2 km to start every six hours and stop at the first distance update at or above 2 km.
3. Tap **Save**. If Android asks for Alarms & reminders access, allow it, return and save again.

Scheduling starts off. The first start is one interval after saving. Intervals range from 0.25 hours to 365 days. Timed runs must be at least one minute and shorter than the interval. Android may delay alarms. Starts during an active sync are skipped. Saving a replacement or tapping **Disable** ends a running scheduled session. The separate manual distance field applies to manual sessions.

The bundle was built with Morphe Desktop 2.7.0 libraries. Testing covered patch application on the upstream modified 0.8.2a APK and isolated Android timer and distance tests. Live fitness account syncing and experimental 0.9.3 remain unverified.

## Credits

[DanielTheManiel](https://github.com/Dan1elTheMan1el/Morphe-Patches) created the original DeFit patches, including the session distance tracker and automatic distance stop. [amirgever](https://github.com/amirgever) added Scheduled Sync and maintains this DeFit-only distribution for use with Morphe.

<!-- PATCHES_START EXPANDED -->
> **[v1.12.0](https://github.com/amirgever/Morphe-Patches/releases/tag/v1.12.0)**&nbsp;&nbsp;•&nbsp;&nbsp;`main`&nbsp;&nbsp;•&nbsp;&nbsp;8 patches total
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
| [Scheduled Sync](#scheduled-sync) | Repeat sync every N hours or days and stop after a duration or distance. |  |
| [Session Distance Notification](#session-distance-notification) | Shows the total distance added during the current sync session in the persistent notification. |  |
| [Unlimited Time Bypass](#unlimited-time-bypass) | Removes DeFit's active-time limit entirely so sync never expires and the time-remaining readout stops counting down, then hides the ad-time UI. Only the on/off sync switch matters. |  |

</details>

<!-- PATCHES_END -->
