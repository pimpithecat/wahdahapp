# Fork notes

WahdahApp is a fork of [Taqwa](https://github.com/MohamedAbulgasem/Taqwa) (GPLv3) published
on Google Play as `com.wahdahapp.id`. This file is the short map for working in the fork:
what diverges, how to take upstream changes, and what the release flow is.

## Remotes

| Remote | Points at | Use |
|---|---|---|
| `origin` | this repository | push everything here |
| `upstream` | `MohamedAbulgasem/Taqwa` | read new Taqwa work |

```bash
git fetch upstream
git log --oneline HEAD..upstream/main     # what upstream has that we do not
git rebase upstream/main                  # or: git merge upstream/main
```

Rebase keeps the fork's history tidy, but every commit that touches a diverged file below
can conflict. Do it on a branch, build, then fast-forward `main`.

## What the fork changes

Files edited often enough that an upstream change to them needs a human:

| Area | Files |
|---|---|
| README banner | `README.md` (top block) |
| App identity | `androidApp/build.gradle.kts` (`applicationId`, namespace, version), `androidApp/src/main/AndroidManifest.xml`, `res/mipmap-*`, `res/drawable-nodpi/ic_launcher_foreground.png` |
| Store copy | `docs/store/`, `PRIVACY*.md`, `site/stores.json` |
| Strings | `androidApp/src/main/res/values*/strings.xml`, `shared/src/commonMain/composeResources/values*/strings.xml` |
| Prayer data | `shared/src/commonMain/kotlin/world/taqwa/app/prayer/engine/registry/` |
| Fork-only code | `shared/…/mushaf/`, `shared/…/schedule/`, `shared/…/i18n/AppLocale.kt`, `shared/…/crash/DiagnosticLog.kt` |
| CI/CD | `.github/workflows/release.yml`, `.github/workflows/promote.yml`, `scripts/play-*.sh` |

## Ported from upstream after the fork

| Rilis | Dari upstream | Isi |
|---|---|---|
| 1.3.4 | `7e75aeae` | Security review: batas ukuran unduhan recitation, batas body manifest, akses controller Media3 |
| 1.3.4 | `d77f72f3` (subset) | Channel notifikasi dibuat saat alarm tiba (adhan tidak hilang setelah update) + diagnosa notifikasi di email dukungan |
| 1.3.4 | `d404d625` | 121 nama kota + pencarian kota per kata dan tanpa spasi |
| 1.3.4 | `f48ac8cf` | Tata letak Settings › Notifications: salat lebih dulu, lalu pengingat, lalu ibadah sunah |
| 1.3.4 | `30f9548b` (subset) | “From your phone”: rekaman adhan sendiri, tanpa suara Makkah/Madinah dan tanpa adhan penuh |

Ditambah perubahan milik fork sendiri di rilis yang sama: batas ukuran unduhan zip Mushaf.

Upstream is Android + iOS. The fork ships **Android only**, so iOS files are kept untouched
and never need to build. The `iOS` and `Website` workflows are disabled in the repository
(Actions › workflow › Enable workflow re-enables them); `Tests`, `Release artefacts` and
`Promote a Play release` are the ones that matter.

## Prayer-time proof stamps

Upstream proves its engine against 794 official timetables and records the result in
`tools/timetables/official/stamps/*.json`. A stamp hashes the engine, so the fork's web
calculator (`WebPrayerCalculator`, the `schedule` package) makes every upstream stamp stale and
`checkStamps` reports all of them. The tables themselves are not in the public repository: they
live in `official/archive/`, git-ignored, kept on upstream's local-only branch
`local/official-data-never-push` (which must never be pushed).

The archive is absent here, so the gate cannot be re-run and the stamps cannot honestly be
regenerated. `release.yml` and `scripts/release.sh` therefore report a stale stamp and continue.
To restore the proof on a machine that holds the archive:

```bash
./gradlew -p tools/timetables gate
./gradlew -p tools/timetables generateProofStamps
git add tools/timetables/official/stamps
git commit -m "Gate: re-prove the fork's engine"
```

Then drop `continue-on-error: true` from the stamp step in `release.yml` and restore the hard
failure in `scripts/release.sh`.

## Running it on the PC

`scripts/try-on-pc.sh` builds the debug APK, boots an emulator, installs it and opens it. It
reuses the AVD Android Studio already has (its snapshot makes the boot take seconds); if there is
none it creates `wahdahapp` from the SDK's own x86_64 system image.

```bash
scripts/try-on-pc.sh              # build, boot, install, open
scripts/try-on-pc.sh --no-build   # install the APK already built
scripts/try-on-pc.sh --headless   # no window, for a screenshot or a smoke run
scripts/try-on-pc.sh --stop       # shut the emulator down
```

The whole loop is one command, and `-r` keeps the app's data so the second run lands where the
first left off. On Wayland/Hyprland the emulator window is a normal window; set
`WAHDAH_GPU=swiftshader_indirect` if the host GPU gives a blank screen.

## Version and release

`scripts/bump-version.sh <name> <code>` writes the version everywhere. Then:

```bash
git commit -am "WahdahApp <name> (<code>)"
git tag v<name>
git push origin main --tags
```

The `v*` tag runs `.github/workflows/release.yml`: tests, signed AAB, upload to the Play
internal track. Promotion to production is `.github/workflows/promote.yml`.
Setup and troubleshooting: `docs/RELEASE-AUTOMATION.md`.

## Licence

GPLv3, unchanged. Keep `LICENSE` and `NOTICE`, and say plainly that this is a modified
version. WahdahApp is distributed on Play, so the Corresponding Source must stay available —
that is why this repository is public.
