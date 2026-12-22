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
