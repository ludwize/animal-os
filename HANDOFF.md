# Animal OS — stanje rada (handoff)

Radni naziv: **Animal OS** (konačno ime još nije izabrano; displayName se lako menja).
applicationId: `com.ludwize.animalcare` — NIKAD ne menjati (updater + lokalni podaci).

## Odluke
- MVP za Gorana i njegovu kuju (lični karton), kasnije azil / centar za divlje životinje.
- Podaci: lokalno (data.json + photos/ + files/), backup kao zip na Google Drive preko SAF (bez OAuth), auto-backup WorkManager 12h.
- Model je spreman za kasniji cloud sync (Supabase): `updatedAt` na svim entitetima + `tombstones`.
- Faza 2: web stranica sinhronizovana sa app (pregled/unos sa računara + deljenje kartona sa veterinarom, read-only link).
- v1 funkcije: profil + slike, zdravstveni karton (vakcine, pregledi, nalazi sa PDF/slikama, težina, sledeći termin → podsetnik), terapije (vremena, ponavljanje → podsetnici), podsetnici sa notifikacijama (Urađeno / Za 30 min), slučajevi (prijem → događaji → ishod).
- UI srpski latinica, tamna tema, amber akcenat.
- Signing: ključ alias `animalos`, `signing/release.jks.enc`, secret `KP_SIGNING_PASS` je postavljen u repou.

## Urađeno (kod)
- build.gradle (AGP 8.7.3, Kotlin 2.1.0, serialization), proguard
- data/: Models, Store (StateFlow + JSON, reminder logika), Prefs, MediaFiles (uvoz/umanjenje slika, prilozi), Backup (+ BackupWorker)
- remind/Scheduler (AlarmManager + WorkManager safety net, receiveri)
- update/ (Updater, Http), App.kt
- ui/: Theme, Nav, Common komponente

## Ostalo
- ui/MainActivity + ekrani: Animals, AnimalDetail, AnimalEdit, HealthEdit, TreatmentEdit, Reminders, ReminderEdit, Cases, CaseDetail, CaseEdit, Photo, Settings (backup/restore/update/tema)
- AndroidManifest, res (ikonica, ic_notification, file_paths, themes, strings)
- .github/workflows/build.yml + smoke.sh (paket com.ludwize.animalcare)
- push → CI → emulator screenshotovi → APK
