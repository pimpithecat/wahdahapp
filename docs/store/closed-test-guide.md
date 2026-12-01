# WahdahApp closed test — tester guide

Thank you for testing. This build is a normal Google Play beta: it installs beside nothing (same
package as the listing), updates in place, and keeps your data.

## What to check first

1. **Prayer times** — the countdown runs, the times match your mosque's board, and the widget
   shows the next prayer.
2. **Qibla** — the bearing and distance, and the compass when your phone has one.
3. **Quran** — the reader, the Mushaf (about 83 MB, Wi-Fi by default), and recitation downloads.
4. **Notifications** — a real adhan at the next prayer, and the exact-alarm card if Android asks.

## Reporting a problem

Open **Settings › Help**:

- **Send feedback** — opens your mail app with the version, build, phone model and language
  already filled in.
- **Copy last crash report** — if the app closed unexpectedly, this puts the technical report on
  your clipboard; paste it into any message.
- **Delete last crash report** — removes the saved report from your phone.
- **Copy diagnostic log** — some failures are handled without closing the app; this copies their
  recent history, which is often what explains a wrong screen. It is also appended to the
  feedback email automatically.

After a crash the app also offers to send the report on the next launch. Nothing is ever uploaded
without you sending it.

Please include in your message:

- the version and build from **Settings › About** (for example `1.3.1 (40)`);
- your phone model and Android version;
- what you were doing just before, and a screenshot if it helps.

## Reset

**Settings › Help › Reset all settings** takes the app back to first run: location, settings,
bookmarks and tasbeeh counts are removed. Downloaded recitations and Mushaf pages stay on the
phone. To remove those too, use Settings › Quran › Recitation › Downloads, or uninstall the app.

## Known limitations

- The **PDF prayer schedule** follows the app's language (title, column headings, day names and
  month name). The sheet that opens from the download button steps through Hijri months.
- **Mushaf** is complete on Android; the iOS download is still in progress, and this test is
  Android only.
- If a prayer time looks an hour off, check that date and time are set automatically on the phone,
  and see Settings › Prayer times › Timetable. Where a region changed its clocks, the Prayer screen
  says so.
- There is no cloud backup. Uninstalling removes everything. Settings › Quran shows the size of
  the downloaded Mushaf pages, with a way to delete them.

## Language

The app follows your phone's language when it is one of English, Arabic, French, Turkish,
Indonesian, Urdu or Bengali, and falls back to Indonesian otherwise. Android 13+ can set a
per-app language under Settings › App › Language.
