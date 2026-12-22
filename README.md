# Gen5W Climate Memory

Standalone NEMESIS experiment for the US 2023 Hyundai Sonata Hybrid Limited (DN8 HEV, Gen5W). Designed for the intermittent **HVAC off / 72°F / Celsius lost** startup reset. No launcher replacement, HMG-API, cloud or OBD adapter required.

**0.1.0 beta · No on-car validation yet.** Only the host policy tests, APK and package checks have been run. Vehicle services, profile IDs, unit switching and HVAC controls vary by firmware. This package targets the Sonata HEV only. It does not diagnose or repair a power fault. Investigate repeated resets, particularly if the instrument cluster resets too.

[Russian instructions](README.ru.md) · [Report a test](TESTING.md)

## Install and first drive

1. While parked, use the **USB.zip** release asset. Extract its contents to the root of a USB drive. Keep the inner `packages/climate.memory.zip` zipped. Do not overwrite another NEMESIS installation on the stick.
2. Install through NEMESIS and restart the head unit. Use **NEMESIS Manager → Gen5W Climate Memory → Launch**. The APK has no LAUNCHER category. It has one settings screen and a private Android service. It never opens a screen at startup.
3. Start outdoors in READY, stay in P, leave the screen on and wait for live readings. If data is absent, stop here. Do not test in motion. Use the original controls if anything looks wrong.
4. Default **Monitor** makes no automatic changes. Compare the current readings with the physical panel. Set up the cabin normally and tap **Save snapshot**. Change the driver setting by half a degree and try **Restore**. Check the car itself. If the panel uses °F, test **Set Celsius** separately. Review **History** before enabling a mode.
5. Choose **Smart restore** for a reset to OFF and 72°F. If desired, enable **Prefer °C** with a Celsius snapshot. Close the panel. A saved mode takes effect on a subsequent startup. No app needs to stay on screen.
6. To disable automatic changes, select **Monitor** in Park. To remove the app use NEMESIS Manager → Uninstall and restart. The app does not undo changes already made to the cabin.

## Startup behavior

| Mode | When HVAC is off on startup | Learns stable changes |
|---|---|---|
| Monitor | Log only. Manual controls remain available | Manual Save only |
| Smart restore | Restore on the specific 72°F reset signature when it differs from memory | Yes |
| Last settings | Restore the last saved operating settings even without that signature | Yes |
| Fixed preset | Restore the snapshot captured with Save preset | No |

Prefer °C applies only in automatic modes with the climate off. Save the target in Celsius first. An active climate system is left alone at automatic startup, including a preconditioned cabin. This is a heuristic, with no direct BlueLink session detection. Manual Restore can change an active system. An OFF target never switches off an active system.

- The service samples while awake, with no wake lock. It requires hybrid READY, Park, stable data, a numeric driver profile and no indicated front defrost for automatic writes. Unknown profiles can test manually. If a signal is missing or unconfirmed, check the panel. The operation may have stopped partway through.
- The startup decision is made once per observed session, after at least six seconds of readings. A screen-off or READY-off interval or a long interruption in observation can start a new session. A short stop can be missed. Leaving Park cancels the startup attempt.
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
