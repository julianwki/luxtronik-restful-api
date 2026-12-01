# 16. Reset the heating offset when it is outside of a plausible range

- **Status:** Accepted
- **Date:** 2026-12-01

## Context

[ADR-0009](0009-forecast-based-heating-offset-adjustment.md) writes `local − forecast` to the heating offset
(register `10002`) without any limit. Extreme differences are almost never real weather. They come from a faulty or
disconnected sensor, a bad forecast response, or sun shining on the outside sensor. Until
[#7](https://github.com/julianwki/luxtronik-restful-api/issues/7), negative temperatures were also decoded wrongly.

The offset is applied to the return temperature setpoint, not to the outside temperature. With low return
temperatures (e.g. underfloor heating at 25–30 °C), a few Kelvin already make a big difference. Typical differences
between the sensor and the forecast are 1–3 K.

The register accepts −20.0 to 20.0 K (INT16, 0.1 K). According to a firmware analysis of the SHI interface
([python-luxtronik#273](https://github.com/Bouni/python-luxtronik/issues/273)), writes outside that range are not
rejected, but the controller silently resets the register to its default (`0`).

Two ways to handle an extreme offset were considered:

- **Clamp** it to the limit and write it. On a sensor fault, the heat pump would run at the maximum offset, in the
  direction of the faulty value, until the fault is fixed.
- **Reset** heating mode and offset, so the heat pump falls back to its own heating curve.

A wrong offset has different effects depending on its sign. A wrong negative offset makes the heat pump heat less,
so the house can get too cold. A wrong positive offset makes it heat more, which costs energy but keeps the house
warm.

## Decision

- An offset outside of `service.heatingOffsetAdjustment.minOffset`..`maxOffset` (`HEATING_OFFSET_MIN`, default
  `-2.0` K, and `HEATING_OFFSET_MAX`, default `5.0` K) is treated as implausible. The job logs a warning and resets
  heating mode and offset, as it does for an offset of `0`.
- The range is asymmetric: heating less is limited more strictly than heating more.
- `minOffset` must be between `-20.0` and `0` K, and `maxOffset` between `0` and `20.0` K, within the range of the
  register. Otherwise the application fails to start.
- The check runs on the offset after rounding to 0.5 K steps, and also in dry-run mode, so the warning is visible
  before writing is enabled ([ADR-0010](0010-heating-offset-adjustment-opt-in.md)).
- Offsets are compared with `compareTo`, not `equals`, so the scale of a `BigDecimal` (`5.0` vs. `5`) does not
  matter.

## Consequences

- A faulty sensor or forecast can no longer push an extreme offset to the heat pump.
- Real differences outside of the range get no correction at all, not even a partial one. The limits can be changed
  through `HEATING_OFFSET_MIN` and `HEATING_OFFSET_MAX` if that happens regularly.
- With the defaults, the heating is lowered by at most 2 K (sensor up to 2 K colder than the forecast) and raised
  by at most 5 K. Larger differences reset the offset.
- The reset writes both registers on every run while the difference stays implausible
  ([#14](https://github.com/julianwki/luxtronik-restful-api/issues/14)).
- This partly supersedes ADR-0009, which stated that the offset has no limit.
