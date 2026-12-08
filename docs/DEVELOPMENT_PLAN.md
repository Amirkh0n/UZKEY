# Development reja

## 1. TZ tahlili

### Qarama-qarshiliklar

| # | Muammo | Qabul qilingan yechim (tasdiqlash kerak) |
|---|---|---|
| 1 | “Barcha sozlamalar DataStore’da” (§18), lekin `TypingPreferences`, `LanguageSettings` jadvallari ham bor (§19) | Global → DataStore, profil/ro‘yxat → Room |
| 2 | 9 sprint, 10 reliz; Clipboard/Cursor Sprint 5’da, relizda 0.7.0 | Reja sprintlar bo‘yicha, versiya jadvali moslashtiriladi |
| 3 | Cursor tugmalari Sprint 2 va 5’da takror | Tugmalar Sprint 2, tanlash/so‘zma-so‘z yurish Sprint 5 |
| 4 | “Hardcoded layout taqiqlanadi” | Standart layoutlar JSON asset |
| 5 | Balandlik 150 dp da suggestion va developer qatori sig‘maydi | Balandlik faqat asosiy tugmalar maydoni |
| 6 | Kenglik 70–100% va bir qo‘l rejimi bir-birini takrorlaydi | Bitta mexanizm |
| 7 | “Qo‘llanmasa fallback” texnik jihatdan aniqlab bo‘lmaydi | ARCHITECTURE.md §5 |

### Yetishmayotgan talablar

- Ö Ğ Ş Ç tugmalarining aniq o‘rni, C va W tugmalari, tutuq belgisi uchun Unicode belgi.
- Eski yozuvdan (oʻ, gʻ, sh, ch) yangisiga moslik: lug‘at qidiruvi va o‘tish davri.
- Lug‘atlar manbasi, litsenziyasi va hajmi.
- Studio interfeysi tillari.
- Accessibility (TalkBack), tezlik va xotira me’yorlari.
- Direct Boot, backup siyosati, incognito flag.
- Import fayl formati va cheklovlari.

### Alifbo holati

Yangilangan alifbo to‘g‘risidagi qonun 2026-10-21 da imzolangan: 28 harf va tutuq belgisi; Ö, Ğ, Ş, Ç harflari Oʻ, Gʻ, Sh, Ch o‘rnini oladi; `ng` alifbodan chiqariladi. Kuchga kirishi: 2027-04-22, o‘tish bosqichma-bosqich.
Manbalar: https://www.gazeta.uz/oz/2026/10/21/alphabet/ , https://www.gazeta.uz/oz/2026/11/05/alifbo-suhbat/

## 2. Sprint 0 — poydevor

### 0A (bajarilgan: skeleton)

| Fayl | Vazifasi |
|---|---|
| `settings.gradle.kts` | modullar va repozitoriylar |
| `build.gradle.kts` | plugin versiyalari bir joyda |
| `gradle.properties` | build sozlamalari |
| `gradle/libs.versions.toml` | version catalog |
| `gradlew`, `gradlew.bat`, `gradle/wrapper/*` | Gradle wrapper |
| `.gitignore` | build va imzo fayllarini chiqarib tashlash |
| `.github/workflows/ci.yml` | test, lint, APK, INTERNET tekshiruvi |
| `app/build.gradle.kts` | Android ilova moduli |
| `app/src/main/AndroidManifest.xml` | ruxsatsiz manifest |
| `app/.../OzkeyApplication.kt` | Hilt ildizi |
| `app/.../MainActivity.kt` | holat ekrani |
| `app/src/main/res/values/strings.xml` | matnlar |
| `app/src/main/res/xml/data_extraction_rules.xml` | backup taqiqi |
| `core/model/build.gradle.kts` | pure Kotlin modul |
| `core/model/.../KeyAction.kt` | type-safe actionlar |
| `core/model/.../KeyConfig.kt` | tugma, qator, layout |
| `core/model/.../ModifierState.kt` | modifier holatlari |
| `core/model/.../KeyActionSerializationTest.kt` | Unicode round-trip, noma’lum actionni rad etish |
| `keyboard/engine/build.gradle.kts` | pure Kotlin modul |
| `keyboard/engine/.../EditorPort.kt` | InputConnection uchun port |
| `keyboard/engine/.../InputPolicy.kt` | maxfiy maydon qoidalari |
| `keyboard/engine/.../KeyboardEngine.kt` | engine kontrakti va holati |
| `docs/*.md`, `README.md` | hujjatlar |

### 0B (poydevorning ikkinchi qismi)

| Fayl | Vazifasi |
|---|---|
| `core/model/.../KeyboardSettings.kt` | sozlama modeli va qiymat chegaralari |
| `core/model/.../SettingsRepository.kt` | sozlamalar interfeysi |
| `core/datastore/.../DataStoreSettingsRepository.kt` | DataStore implementatsiyasi |
| `core/datastore/.../SettingsModule.kt` | Hilt, buzilgan faylni tiklash |
| `core/datastore/.../DataStoreSettingsRepositoryTest.kt` | saqlash, chegaralar, noma’lum qiymat |
| `core/database/.../Entities.kt` | 11 ta jadval |
| `core/database/.../Daos.kt` | layout, profil, snippet DAO |
| `core/database/.../OzkeyDatabase.kt`, `DatabaseModule.kt` | Room 3 bazasi va Hilt |
| `core/database/.../OzkeyDatabaseTest.kt` | emulatorda cascade va qidiruv |
| `core/database/schemas/` | eksport qilingan sxema |
| `core/design/.../OzkeyTheme.kt` | Graphite dark/light |

`:core:common` va `:data` hozir ochilmadi: ularga kod hali yo‘q. `:data` Room ustidagi birinchi repository bilan qo‘shiladi.

## Qabul qilingan qarorlar (2026-12-08)

- `applicationId`: `uz.ozkey.app`.
- Ö, Ğ, Ş, Ç alohida tugmalar. Keyinroq sozlamadan long press rejimi tanlanadi (`SpecialLetterPlacement`).

## 3. Roadmap

| Sprint | Mazmun | Chiqish mezoni |
|---|---|---|
| 0 | Poydevor, DB, DataStore, design | CI yashil |
| 1 | IME, QWERTY, ÖĞŞÇ, Shift/Caps, raqam va belgilar, Setup Wizard (0.1.0) | A13’da Telegram’da yozish mumkin |
| 2 | Modifier engine, developer tugmalari, shortcutlar (0.2.0) | Termux’da tekshirilgan |
| 3 | Layout editor, import/export (0.3.0) | saqlash va tiklash |
| 4 | Mavzular, o‘lcham, tovush, vibratsiya (0.4.0) | |
| 5 | Profillar, snippet, auto pairing, clipboard, cursor (0.5.0) | |
| 6 | Lug‘at, suggestion, autocorrect (0.6.0) | lug‘at litsenziyasi hal qilingan |
| 7 | Emoji, one-hand, swipe, app profillari (0.8.0) | |
| 8 | QA, imzolash, AAB, Play hujjatlari (1.0.0) | |

Har sprint: reja → kod → test → CI → hisobot → tasdiq. Keyingi sprint tasdiqsiz boshlanmaydi.
