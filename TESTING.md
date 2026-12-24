# Parked test report

Please include firmware version, model year, market, HEV trim, mode, actual HVAC panel state and the last relevant History line. Redact VIN, map position, contacts and notifications from any photos.

DATC fields left to right

| Index | Reading |
| --- | --- |
| 0 | Unit, 1 = C, 2 = F |
| 1 | Climate on |
| 2, 3 | Driver, passenger setpoint in half °C or whole °F |
| 4 | AUTO level |
| 5 | Blower step |
| 6 | Vent mode |
| 7, 8, 9 | A/C, SYNC, Driver Only |
| 10 | Front defrost |
| 11 | Numeric profile ID |

A missing value appears as −1. Verify with stock controls first. Record the results for cold start, QuickBoot, normal startup without changes, a deliberate OFF state, automatic versus manual blower and independent zone changes. Check that active HVAC remains undisturbed. Do not disconnect the battery to reproduce a reset. Leave automation off if the signals disagree.

### Regression test for 0.1.2

With JDK 17 on PATH, run `python3 tests/integration.py`. It compiles the production Java classes against test doubles, drives the real click and confirmation handlers, restarts the service with retained preferences, closes the panel, simulates a 72°F reset and checks commands and readback. The test uses a synchronous queue and synthetic Binder services. It cannot validate permissions, timing or actuator behavior on a real car.

The captured climate vector is `[1, 1, 41, -1, 1, 1, 3, 0, 0, 1, 0, 1]` with P 1, HEV 255 and HSCAN 0. The unknown passenger temperature is expected in Driver Only. The BCM ignition signal was not recorded in that build, so the test covers both values.
