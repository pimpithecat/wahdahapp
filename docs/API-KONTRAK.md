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
