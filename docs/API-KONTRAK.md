# API contract notes

## `GET https://db.markazsunnah.com/v1/awal-bulan/terkini`

The app sends one query, `zona` (the device's IANA zone, URL-encoded), and no date or user data.
Unknown fields and an absent `bulan_berikutnya` are ignored safely. The server's `hari_ke` is
recorded for comparison only; the UI never prints it.

The displayed Hijri day is computed locally from the SK's `tanggal_masehi`:

```
raw = (local date − tanggal_masehi) + 1 + (1 if now ≥ Maghrib for that city else 0)
```

Maghrib is the chosen city's own Maghrib from the app's timetable engine, not the device's
timezone. If no city is chosen, no Maghrib is available, or the day has no Maghrib, the shift is
zero. The day is clamped to 1..30: below 1 it shows 1 with a refresh mark; above 30 it shows 30
and waits for the next SK, unless the optional `bulan_berikutnya` provides the next month, in
which case the first day of that month is shown.

## `GET https://db.markazsunnah.com/v1/hijri/khgt`

Hisab mode. `?tanggal=YYYY-MM-DD` returns the Hijri year for that date; `?tahun=<hijriYear>` returns
the twelve month starts and lengths. The app fetches the date once to learn the year, then the
year table (and the next year when today or tomorrow falls outside it), and maps dates locally:
a month covers `tanggal_mulai` through `tanggal_mulai + jumlah_hari − 1`, with day 1 at its start.
`status` is always null in this source and is not shown. A 404 is outside the supported 1447–1747
range and falls back to the arithmetic calendar. The response's ETag/max-age are not used because
the shared HTTP helper exposes no headers; the local table is cached for 30 days instead.

The table is derived from
[MTarjihPusat/khgt-hisabmu-js-html-api-300tahun](https://github.com/MTarjihPusat/khgt-hisabmu-js-html-api-300tahun),
MIT License, Copyright (c) 2026 MTarjihPusat. The full licence is reproduced in the app's
Attribution screen.
