# Gen5W Climate Memory

Standalone NEMESIS experiment for the US 2023 Hyundai Sonata Hybrid Limited (DN8 HEV, Gen5W). Designed for the intermittent **HVAC off / 72°F / Celsius lost** startup reset. No launcher replacement, HMG-API, cloud or OBD adapter required.

**Tested only on a 2023 Hyundai Sonata Hybrid Limited (US, Gen5W).** Version 0.1.2 beta has not been verified on other models, trims, markets or firmware versions. The app can restore climate settings after a reset. It cannot diagnose the cause. Investigate repeated resets, especially if the instrument cluster resets too.

[Report a test](TESTING.md)

## Installation

1. Extract the contents of the **USB.zip** release to the root of a dedicated USB drive. Leave `packages/climate.memory.zip` compressed.
2. Install through NEMESIS while parked and restart the head unit. Climate Memory runs in the background. Its settings screen does not open automatically.

## First launch — save a snapshot before choosing a mode

1. Open **NEMESIS Manager → Gen5W Climate Memory → Launch**. Stay in **P** with the vehicle in READY outdoors. **Monitor** is selected by default.
2. Set the climate controls the way you want them restored. If you prefer Celsius, switch to °C first. Wait until **Current HVAC** matches the physical panel. If the readings are missing or incorrect, leave Monitor selected and check **History**.
3. Tap **Save snapshot → Confirm**. Check that **Last snapshot** shows your settings.
4. Now choose a startup mode below. Keep **Monitor** for observation only, or select **Smart restore**, **Last settings** or **Fixed preset** and tap **Confirm**. For **Fixed preset**, first tap **Save preset → Confirm** to save a separate target. A snapshot alone does not populate the preset.
5. Check that the selected mode is highlighted in gold. Enable **Prefer °C** if desired, then tap **Close**. The mode is saved for the current driver profile and applies on a future startup. Selecting it does not change the climate immediately.

To stop automatic changes, select **Monitor** in Park. To remove the app, use **NEMESIS Manager → Uninstall** and restart. Removal leaves the current cabin settings unchanged.

## Startup behavior

| Mode | When HVAC is off on startup | Learns stable changes |
|---|---|---|
| Monitor | Log only. Manual controls remain available | Manual Save only |
| Smart restore | Restore on the specific 72°F reset signature when it differs from memory | Yes |
| Last settings | Restore the last saved operating settings even without that signature | Yes |
| Fixed preset | Restore the separate target captured with Save preset | No |

### Power and manual controls

You can select a mode in Park even with HEV 255 and HSCAN 0. **Restore** and **Set Celsius** require Park, an awake display and confirmed power. When HEV readiness is unavailable, the service also checks BCM ignition. IGN 1 confirms ignition power only. IGN −1 means unknown or unused. Automatic modes require a known profile.

Prefer °C applies only in automatic modes with the climate off. Save the target in Celsius first. An active climate system is left alone at automatic startup, including a preconditioned cabin. This is a heuristic, with no direct BlueLink session detection. Manual Restore can change an active system. An OFF target never switches off an active system.

- The service samples while awake, with no wake lock. It requires confirmed cabin power, Park, stable data, a numeric driver profile and no indicated front defrost for automatic writes. Unknown profiles can test manually. If a signal is missing or unconfirmed, check the panel. The operation may have stopped partway through.
- The startup decision is made once per observed session, after at least six seconds of readings. A screen-off or cabin-power-off interval or a long interruption in observation can start a new session. A short stop can be missed. Leaving Park cancels the startup attempt.
- Last settings and Smart restore save a stable change after about five seconds, or ten for OFF. Sudden shutdown can lose a very recent edit. A suspicious 72°F OFF or °C to °F transition is excluded from learning. Use Save snapshot to accept an intentional change. **Previous** swaps the last two snapshots without changing the car.
- Temperatures, power-on, AUTO level or manual fan and airflow, SYNC, Driver Only and A/C on are attempted when supported. In AUTO the car manages airflow, fan and A/C. The app never commands A/C off, recirculation, windshield defrost, seats or wheel heating. LO/HI and incomplete readings are unsupported. This beta does not restore the tachometer page.
- A restored command is checked against OEM readback. Some displays may lag. A manual change can interrupt the sequence. Never rely on this app for visibility or defrost.
- History keeps up to 40 local events. No Internet permission, uploads, VINs or driver names. See TESTING.md for signal order.

## Build from source

Use JDK 17, Android SDK Platform 28, Android Build Tools 34.0.0, Python 3, zip and OpenSSL. Set JAVA_HOME and ANDROID_HOME, then run

```sh
export BUILD_TOOLS="$ANDROID_HOME/build-tools/34.0.0"
export ANDROID_JAR="$ANDROID_HOME/platforms/android-28/android.jar"
chmod +x build.sh nemesis/start.sh
./build.sh
```

The script runs JVM tests, builds a min-API 19 APK, verifies its signature and writes the USB archive in build/. Local signing files are generated once in private/. Keep them private and backed up if distributing updates. Builds signed by a different key require removal of the earlier APK and may lose saved data.

## Credits and license

Alexander Gorny + Codex. MIT. OEM signal mappings adapted from [Gen5WLauncher](https://github.com/DVWburner/Gen5WLauncher), and settings access and control conventions from [ccnc-gen5w](https://github.com/JacobPantuso/ccnc-gen5w/tree/4612a28). Retain the notices in legal/. Independent project, unaffiliated with Hyundai or NEMESIS.
