# Taqwa privacy policy

_Last updated 11 December 2026. Applies to Taqwa 1.0.0 and later on Android and iOS._

Taqwa is a free Islamic app with no account, no ads and no analytics. It works offline.
It goes online only to download what you ask for — Quran recitations and the Mushaf page
images — and, once you have used recitation, to check once a day for an updated reciter list.
It also fetches the Sharia Board's current Hijri month once a day, with only the phone's time
zone as a query and no data about you.

## What stays on your phone

Everything the app knows is stored on your device and nowhere else:

- your location, or the city you chose, used to compute prayer times and the Qibla;
- your settings: prayer timetable, notification choices, adhan voice, theme, reciter;
- your Quran bookmarks and reading position;
- your Tasbeeh counts;
- any recitations you have downloaded.

None of this is sent to us or to anyone. There is no server behind Taqwa and no account to
create. Deleting the app deletes all of it.

If Taqwa crashes, it saves a technical report on your phone (the app version, your phone model
and the error, nothing else). It never leaves the phone unless you choose to email it to us.

## Location

The app asks for your location only to compute prayer times and the Qibla direction, and
only if you allow it. Picking a city from the built-in list works just as well and needs no
permission. Your location is used on the device and never transmitted.

## Recitation downloads

Recitations are fetched one surah at a time from Taqwa's public data repository on GitHub
(github.com/MohamedAbulgasem/Taqwa-data), and only when you tap Download, tap Play on a
surah you have not downloaded, or choose "Download the whole Quran". By default this
happens over Wi-Fi only; you can allow mobile data in Settings › Quran › Recitation.

Like any download, the request shows GitHub your IP address and which file you asked for,
which reveals the reciter and surah. It carries nothing that identifies you: no account, no
device identifier, no cookie. GitHub's own privacy statement covers what GitHub keeps about
such requests: docs.github.com/site-policy/privacy-policies/github-general-privacy-statement.

Once you have opened anything to do with recitation, whether the reciter list, the Recitation
settings or a download, the app also checks once a day for an updated list of reciters, from the
same repository. That request is the same for everyone and reveals
nothing but your IP address. Until you first use recitation or download the Mushaf pages, the
app makes no network request at all.

Downloaded recitations can be deleted per reciter in Settings › Quran › Recitation ›
Downloads.

## Mushaf page images

The image Mushaf — Quran pages shown as they are printed — downloads its page images and ayah
coordinates from Quran.app's public file host (files.quran.app), and only when you choose to
download them. The set is about 83 MB and is stored on your phone; uninstalling the app
removes it. Like any download, the request shows the host your IP address and which file you
asked for, and carries nothing that identifies you: no account, no device identifier, no
cookie.

## Hijri date

The Hijri date on the Prayer screen follows the Sharia Board of Wahdah Islamiyah's monthly
decision (SK), fetched from db.markazsunnah.com at most once a day when the app opens. The
request is a plain address whose only query is the device's IANA time zone (`zona`), so a date
just after local midnight is not a day behind; it carries no date, account, device identifier
or location: the public decision is the same for everyone. The last response is kept on your
phone; when the app is offline it keeps using that cache, and before the first response it
falls back to the arithmetic calendar. The cache stores the decision's number, its date, the
method the SK states, the day of the month, the PDF address and when it was fetched.


If Hisab is chosen, the app also requests the KHGT month table from db.markazsunnah.com/v1/hijri/khgt; that request carries only a date or a Hijri year, with no location, name or device date.
## Read-aloud

If you choose to have the translation or tafsir read aloud after each ayah, your phone's own
text-to-speech voice reads it: one of Apple's voices on iPhone; on Android, a voice from the
phone's speech engine, a separate app (usually Google's or Samsung's) with its own settings and
privacy terms. Taqwa picks only voices that work offline and sends the text nowhere itself. If
an Android phone lacks the voice, "Get the voice" opens the speech engine's own download for it;
on iPhone, voices are added in the Settings app.

## Backups

Taqwa opts out of Android's app backup, so your location and settings are not copied to
Google. On iOS, your settings, bookmarks, counts and downloaded recitations are excluded
from iCloud backup; the only things of Taqwa's that are backed up are the widgets' small caches,
the upcoming prayer times and the hundred ayahs the daily-ayah widget rotates through, neither of
which contains your location, and that backup is encrypted by Apple and never visible to us.

## What Taqwa never does

- No account, sign-in or profile.
- No ads and no advertising identifier.
- No analytics, crash reporting or usage statistics.
- No third-party SDK that talks to the internet.
- No sale or sharing of data, because there is none to sell or share.

Your phone may send crash reports to Google or Apple under its own settings; those come from
the phone, not from Taqwa, and contain nothing of yours beyond the technical details of the
crash.

## Children

Taqwa collects no data from anyone, of any age.

## Changes

If a future version needs the network for anything new, this page will say so before that
version ships, with the date above updated.

## Contact

Email support@taqwa.world, or open an issue at github.com/MohamedAbulgasem/Taqwa/issues.
