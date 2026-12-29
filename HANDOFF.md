# Animal OS — stanje rada (handoff)

Ime: **Sharo** (izabrano 22. dec 2026; ranije radni naziv Animal OS). `res/values/strings.xml` → app_name, ne prevodi se.
applicationId: `github` = `com.ludwize.animalcare` (NIKAD ne menjati: updater + lokalni podaci), `play` = `net.kravos.sharo` (ne menja se posle prvog Play upload-a).
Namespace / Kotlin paket ostaje `com.ludwize.animalcare`.

## Status: v1 završen (build 6+), smoke test na emulatoru prolazi bez crash-a

## Odluke
- MVP za Gorana i njegovu kuju (lični karton), kasnije azil / centar za divlje životinje.
- Podaci: lokalno (data.json + photos/ + files/), backup kao zip preko SAF (Google Drive u sistemskom izboru fajla, bez OAuth), auto-backup WorkManager 12h ako ima izmena.
- Model spreman za cloud sync (Supabase): `updatedAt` na svim entitetima + `tombstones`.
- Faza 2: web stranica sinhronizovana sa app (pregled/unos sa računara + read-only link za veterinara).
- UI srpski latinica, tamna tema (svetla/sistem u podešavanjima), amber akcenat.
- Signing: ključ alias `animalos`, `signing/release.jks.enc`, secret `KP_SIGNING_PASS` postavljen.

## Šta postoji
- Tabovi: Životinje, Podsetnici (badge za zakasnele), Slučajevi, Podešavanja.
- Životinje: lista (aktivne/arhiva, pretraga >5), kartica "Danas" sa podsetnicima, profil sa slikama (galerija/kamera, naslovna, zoom, brisanje),
  podsetnici životinje, zdravstveni karton (tipovi, prilozi PDF/slike, cena, sledeći termin → podsetnik, +1/3/6/12 mes.), grafikon težine,
  terapije (više vremena dnevno, ponavljanje, kraj, pauza, istorija datih doza), slučajevi, "Podeli karton" (tekst za veterinara).
- Podsetnici: grupe Kasni/Danas/Sutra/7 dana/Kasnije/Urađeno, notifikacije sa Urađeno / Za 30 min, AlarmManager exact (USE_EXACT_ALARM) + WorkManager 15 min.
- Slučajevi: prijem → tok (događaji) → ishod, opcija arhiviranja životinje pri zatvaranju, statistika ishoda.
- Podešavanja: tema, backup/restore, status obaveštenja, self-update sa GitHub Releases.
- Forme čuvaju nacrt dok se otvara drugi ekran, pri rotaciji i ponovnom pravljenju aktivnosti: Navigator se upisuje u saved state, unos u formama ide kroz rememberKept / rememberSaveable (SaveableStateHolder po ekranu). Novo polje u formi: nikad obično `remember`. Smoke proverava rotaciju i obara build ako se unos izgubi.

## Varijante (flavors)
- `github`: APK za ručnu instalaciju, sa self-update iz GitHub Releases (INTERNET + REQUEST_INSTALL_PACKAGES samo ovde, `app/src/github`).
- `play`: za Google Play (AAB), bez self-update i bez mreže; `SelfUpdate` je prazan stub u `app/src/play`. applicationId `net.kravos.sharo`.

## CI
- push na main → build.yml: github APK u ci-logs/apk + GitHub release `build-N` (samo APK, bez AAB) → smoke job za obe varijante (API 34 emulator, `--ez demo true` puni demo podatke samo na praznoj instalaciji).
- Play AAB je artifact `aab-play` u Actions run-u (za ručni upload u Play Console). Build pada ako play APK ima INTERNET ili REQUEST_INSTALL_PACKAGES.
- PR na main: isti build i smoke, ali bez release-a i bez pisanja u ci-logs.
- smoke.sh: FAB dugmad uiautomator ne vidi → tapka se po poziciji (68% / 81% ekrana).

## Ideje za dalje
- Web sync (Supabase) + read-only link za veterinara.
- Widget "Danas", PDF izvoz kartona, više korisnika (azil).

## Play osnova (PR "Play base", Dec 23 2026)
- targetSdk/compileSdk 36, AGP 8.10.1.
- Tačni alarmi: SCHEDULE_EXACT_ALARM (korisnik dozvoljava u "Alarmi i podsetnici", dugme u Podešavanjima); USE_EXACT_ALARM samo u github flavoru (Play ga dozvoljava samo budilnicima/kalendarima). Bez dozvole: netačan alarm + WorkManager 15 min.
- Demo podaci samo na emulatoru (Demo.isEmulator).
- Play upload ključ: signing/upload.jks.enc + secret KP_UPLOAD_PASS (workflow make-upload-key, jednom). Bez njega play AAB se potpisuje sideload ključem uz upozorenje.
- CI radi i za PR-ove naslonjene na drugi PR.

## Engleski i valuta (PR "English", Dec 23 2026)
- Tekst je u kodu kao tr("srpski", "English") (data/Lang.kt). Jezik: Podešavanja > Jezik (Kao sistem / Srpski / English); "Kao sistem" daje srpski za sr/hr/bs telefone, inače engleski. Android 13+ nudi i jezik po aplikaciji (locales_config).
- Valuta za troškove: Podešavanja > Valuta (Automatski = din za srpski, inače valuta regiona telefona; ili din, €, $, £, CHF, KM). Iznos se ne preračunava, menja se samo oznaka.
- Novi tekst uvek pisati kroz tr(...). Demo/smoke rade na srpskom; smoke na kraju prebaci na English i slika glavne ekrane.

## Uvod pri prvom pokretanju (PR "Intro", Dec 23 2026)
- ui/IntroScreen.kt: jedna strana sa koracima Obaveštenja, Tačna vremena, Baterija (sistemska lista optimizacije, bez posebne dozvole), Rezervna kopija; "Počni" ili "Preskoči". Prefs.introDone.
- Postojeće instalacije sa životinjama preskaču uvod. Na listi životinja kartica "Nema rezervne kopije" dok se ne izabere mesto.
- Smoke na kraju obriše podatke (pm clear), otvori uvod na engleskom i pritisne "Get started".

## Režim vlasnik / azil (PR "Mode", Dec 23 2026)
- Prefs.mode (AppMode OWNER / SHELTER), Podešavanja > Način rada. Bez sačuvanog izbora: SHELTER ako baza već ima slučajeve ili statuse za azil, inače OWNER.
- OWNER skriva tab Slučajevi, sekciju slučajeva na profilu (osim ako ih životinja već ima) i statuse Na zbrinjavanju / Privremeni smeštaj / Za udomljavanje. Ništa se ne briše, isti podaci (Data safety se ne menja).

## PDF za veterinara (PR "Vet PDF", Dec 23 2026)
- ui/RecordPdf.kt: A4 PDF (PdfDocument na telefonu) sa slikom, osnovnim podacima, težinom, aktivnim terapijama, sledećim terminima i kartonom; podnožje "podatke je uneo vlasnik, nije medicinski dokument". Fajl u cache/share, deli se preko FileProvider-a i sistemskog menija. Bez servera.
- Dugme Podeli na profilu sada nudi "PDF dokument" ili "Tekst" (stari tekst ostaje).
- Smoke pravi PDF za Lolu; aplikacija u logcat upiše "pdf ok: ime, veličina" i to se vidi u logu smoke posla.

## Azili i udomljavanje (PR "Shelters link", Dec 24 2026)
- ui/Shelters.kt: kartica u Podešavanjima (pre "O aplikaciji") i tihi link ispod liste životinja. Otvara https://sharo.kravos.net/azili/ (srpski) ili /azili/en/ u pregledaču preko ACTION_VIEW, bez INTERNET dozvole (Data safety se ne menja).
- Bez dugmeta Doniraj, bez iznosa i plaćanja u aplikaciji; naziv "Azili i udomljavanje" / "Shelters and adoption" zbog Play pravila o donacijama. Stranica vodi na stranice samih udruženja.
- Stranica se otvara na jeziku aplikacije: /azili/ (sr), /azili/en|es|it|fr/. Novi jezik: folder azili/<kod>/ na sajtu i grana u Shelters.url().
## Španski, italijanski, francuski (PR "Languages", Dec 24 2026)
- Pet jezika: tr("srpski", "English", "español", "italiano", "français") (data/Lang.kt). tr nema kraći oblik, pa prevod koji fali ne prolazi build. Novi tekst uvek sa svih pet.
- AppLang: SYSTEM, SR, EN, ES, IT, FR. "Kao sistem" bira jezik telefona ako je jedan od ovih (sr/hr/bs = srpski), inače engleski. locales_config ima es, it, fr.
- Množina: Plural / Words (Lang.kt); francuski broji 0 i 1 kao jedninu.
- Datumi: srpski i engleski kao ranije; es/it/fr kratki mesec po jeziku ("24 dic 2026", "24 déc. 2026"). Decimale po jeziku (L.locale).
- Smoke: posle engleskog prolazi es, it, fr na malom ekranu (720x1280, 320 dpi): podešavanja, Lola, PDF, podsetnici, slučajevi. Slike a*/b*/c*/d* u smoke artefaktu.
- Veterinarski izrazi su mašinski prevod, treba da ih pogleda neko kome je jezik maternji (vidi opis PR-a).

## Staro ime fajla kopije (PR "Sharo names", Dec 24 2026)
- Instalacije podešene pre preimenovanja i dalje pišu u izabrani fajl "AnimalOS-backup.zip". Backup.renameLegacyFile ga pri sledećoj kopiji preimenuje u "Sharo-backup.zip" (DocumentsContract.renameDocument); ako skladište to ne dozvoli, piše dalje u stari fajl, a "Promeni mesto" bira novi. Vraćanje radi sa bilo kojim imenom.
- github flavor: preuzeti APK se zove Sharo-<build>.apk. Log tag "AnimalOS" i tema Theme.AnimalOS ostaju (ne vide se).

## Podsetnici i čuvanje podataka (Dec 29 2026)
- Pravila podsetnika su u data/Rules.kt, čitanje/pisanje u data/DbFile.kt; testovi u app/src/test (CI: testGithubDebugUnitTest).
- Reminder.baseAt: zakazano vreme odloženog podsetnika, da odlaganje ne pomera kasnije termine.
- data.json.bak = prethodna verzija; nečitljiv data.json se čuva kao data.json.unreadable-<ms>. Automatska kopija ne piše praznu bazu.
- Ograničenje: zip kopija na Drive-u se i dalje piše preko istog fajla (SAF daje pristup samo tom fajlu); zip se prvo ceo napravi u kešu.
