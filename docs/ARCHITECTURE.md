# ÖZKEY arxitekturasi

## 1. Qatlamlar

```
:app (Compose Studio)          :keyboard:service (IME)
        │                         │        │
        │                         │   :keyboard:view (Android View)
        │                         │        │
        ▼                         ▼        ▼
   :features:*  ───────────▶  :keyboard:engine (pure Kotlin)
        │                              │
        ▼                              ▼
   :data  ──▶ :core:database, :core:datastore ──▶ :core:model (pure Kotlin)
```

Qoidalar:

1. `:core:model` va `:keyboard:engine` Android’ga bog‘lanmaydi.
2. Repository interfeyslari `:core:model`da; DataStore implementatsiyasi `:core:datastore`da, Room ustidagilari `:data`da. UI va engine Room’ni ko‘rmaydi.
3. `:keyboard:*` modullari Compose’ga va `:app`ga bog‘lanmaydi.
4. `features` modullari bir-biriga bog‘lanmaydi; umumiy narsa `core`ga tushadi.
5. Hilt grafigi `:app`da yig‘iladi. `InputMethodService` `@AndroidEntryPoint` bo‘ladi.

## 2. Gradle modullari

| Modul | Vazifasi | Qachon |
|---|---|---|
| `:app` | Studio, Setup Wizard, DI ildizi | bor |
| `:core:model` | Domain modellar, repository interfeyslari | bor |
| `:keyboard:engine` | Holat, action dispatch, portlar | bor (faqat kontraktlar) |
| `:core:common` | Umumiy yordamchilar | kerak bo‘lganda |
| `:core:datastore` | Sozlamalar | bor |
| `:core:database` | Room entity, DAO, migratsiya | bor |
| `:core:design` | Material 3 mavzusi | bor |
| `:data` | Room ustidagi repositorylar | Sprint 3 |
| `:keyboard:service` | `InputMethodService`, `EditorPort` | Sprint 1 |
| `:keyboard:view` | Canvas asosidagi klaviatura, touch | Sprint 1 |
| `:features:alphabet` | Alifbo, normalizatsiya | Sprint 1 |
| `:features:developer`, `snippets`, `clipboard`, `profiles` | — | Sprint 2–5 |
| `:features:themes` | — | Sprint 4 |
| `:features:language`, `suggestions`, `autocorrect` | — | Sprint 6 |
| `:features:emoji`, `swipe` | — | Sprint 7 |

Bo‘sh modul oldindan yaratilmaydi. TZ’dagi `keyboard/actions`, `layout`, `gestures` hozircha `engine` va `view` ichidagi paketlar; hajm oshsa ajratiladi.

## 3. Package tuzilmasi

Ildiz: `uz.ozkey`. Papka va paket nomi modulga mos.

```
uz.ozkey.app            ui.{home,setup,settings,profiles,layouteditor,themeeditor,snippets,dictionary}, navigation
uz.ozkey.core.model     KeyAction, KeyConfig, ... , repository interfeyslari
uz.ozkey.keyboard.engine   modifier, dispatch, autopair
uz.ozkey.keyboard.service  OzkeyImeService, InputConnectionEditor, InputPolicyResolver
uz.ozkey.keyboard.view     KeyboardView, KeyGeometry, TouchTracker
uz.ozkey.data           repository, mapper
```

## 4. IME arxitekturasi

```
touch → KeyboardView → KeyAction → KeyboardEngine → EditorPort → InputConnection → ilova
                           ▲                │
                           └── StateFlow<KeyboardState>
```

- `onCreateInputView`: bitta Canvas `View`. Har tugmaga alohida View yaratilmaydi (A13’da tezlik uchun). TalkBack uchun `ExploreByTouchHelper` kerak.
- `onStartInputView`: `EditorInfo` → `InputPolicy`. Noma’lum yoki parol maydoni → `RESTRICTED`.
- Engine har maydonda tozalanadi; modifier holati boshqa ilovaga o‘tib qolmaydi.
- `InputConnection` istalgan vaqtda `null` bo‘lishi mumkin; sekin ilovalarda matnni o‘qish bloklashi mumkin.
- DataStore va Room asosiy oqimda o‘qilmaydi; sozlamalar xotirada snapshot sifatida turadi.
- Direct Boot: telefon yoqilgach, birinchi qulfdan chiqarishgacha shifrlangan xotira yopiq. IME `directBootAware` bo‘lib, ichki default layout bilan ishlashi kerak.
- Android 15+ edge-to-edge: klaviatura navigation bar insetlarini hisobga oladi.
- Layoutlar kodda emas, `assets/layouts/*.json`da (`KeyboardLayout` sxemasi).

## 5. Android cheklovlari (yashirilmaydi)

| Imkoniyat | Haqiqat |
|---|---|
| CTRL/ALT kombinatsiyalari | `KeyEvent` meta flag bilan yuboriladi. Ko‘p ilovalar e’tiborsiz qoldiradi. |
| “Ishlamasa fallback” | Android ilova hodisani bajarganini bildirmaydi. Fallback amal turiga qarab oldindan tanlanadi: copy/paste/cut/select all → `performContextMenuAction`, qolgani → `KeyEvent`. |
| CTRL+S, CTRL+F, CTRL+Y | To‘liq ilovaga bog‘liq. |
| ALT+TAB va tizim kombinatsiyalari | Va’da qilinmaydi. |
| Next Field | Faqat maydon `IME_ACTION_NEXT` yoki navigate flag bersa ishonchli. |
| Clipboard | Android 10+ da fokusdagi ilova yoki default IME o‘qiy oladi. Android 13+ `EXTRA_IS_SENSITIVE` belgili matn tarixga yozilmaydi. |
| Ilovani aniqlash | `EditorInfo.packageName` yetarli; qo‘shimcha ruxsat shart emas. |

## 6. Maxfiylik

- Manifestda ruxsat yo‘q; CI `INTERNET` paydo bo‘lsa to‘xtaydi.
- Zaxira nusxa o‘chirilgan (lug‘at va clipboard qurilmadan chiqmaydi).
- `IME_FLAG_NO_PERSONALIZED_LEARNING` → o‘rganish o‘chadi.
- Yozilgan matn va u saqlangan obyektlar loglanmaydi.
- Import: sxema versiyasi, hajm va soni cheklanadi; noma’lum action rad etiladi.
- Repozitoriy ochiq: keystore hech qachon commit qilinmaydi.

## 7. Engine kontraktlari

Kodda: `KeyAction`, `KeyConfig`, `KeyboardLayout`, `ModifierState`, `EditorPort`, `InputPolicy`, `KeyboardEngine`, `KeyboardState`. Hozircha ularning implementatsiyasi yo‘q.

`KeyAction`ga yangi tur (snippet, clipboard va h.k.) faqat tegishli funksiya bilan birga qo‘shiladi.

## 8. Dependencylar

Aniq versiyalar `gradle/libs.versions.toml`da. 2026-12-07 holatiga:

| Dependency | Versiya | Build’da bor |
|---|---|---|
| Gradle / AGP / JDK | 9.9.3 / 9.5.3 / 17+ | ha |
| Kotlin | 2.4.21 (2.5.0 ni Hilt hali o‘qiy olmaydi: dagger#5415) | ha |
| KSP / Hilt | 2.3.13 / 2.60.1 | ha |
| Compose BOM / activity-compose | 2026.12.00 / 1.13.0 | ha |
| Coroutines / Serialization | 1.11.0 / 1.12.0 | ha |
| JUnit | 4.13.2 | ha |
| Room 3 (`androidx.room3`) / sqlite-framework | 3.0.3 / 2.7.1 | ha |
| DataStore | 1.3.0 | ha |
| Navigation | 2.10.2 | yo‘q |
| emoji2 | 1.7.0 | yo‘q, Sprint 7 |

SDK: `minSdk 26`, `compileSdk 37.1`, `targetSdk 36` (Google Play talabi).

## 9. Testing strategiyasi

| Daraja | Nima | Qayerda |
|---|---|---|
| Unit (JVM) | alifbo, modifier, KeyAction, layout validatsiya, auto pairing, lug‘at, profil tanlash | har push, CI |
| Integratsiya | Room migratsiya, DataStore, `InputConnection`, rendering | emulator (Sprint 0 oxiridan), API 26 va eng yangi |
| Qo‘lda | Galaxy A13: Telegram, WhatsApp, Chrome, Termux, kod muharriri, parol maydoni, portrait/landscape | har sprint oxirida, loyiha egasi |

Maqsadli ko‘rsatkichlar (taklif): tugma bosishdan javobgacha < 16 ms, klaviatura ochilishi < 300 ms.
