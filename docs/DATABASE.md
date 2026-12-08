# Ma’lumotlar bazasi (`ozkey.db` kodlangan; `dictionary.db` Sprint 6)

Ikki alohida baza:

- `ozkey.db` — foydalanuvchi ma’lumoti, migratsiyalar bilan.
- `dictionary.db` — APK bilan keladigan, faqat o‘qiladigan lug‘at; yangilanishda almashtiriladi.

Belgilar: PK — asosiy kalit, FK — bog‘lanish, UQ — unikal.

## ozkey.db

| Jadval | Ustunlar |
|---|---|
| `keyboard_profiles` | id PK, name UQ, kind, layout_id FK, theme_id FK?, autocorrect_policy, auto_pairing, is_builtin |
| `keyboard_layouts` | id PK, name, language_tag, layer, schema_version, is_builtin |
| `key_configurations` | id PK, layout_id FK (cascade), row_index, position, label, action_json, long_press_json?, width_weight, enabled, row_height (v2); UQ(layout_id,row_index,position) |
| `themes` | id PK, name UQ, is_builtin, colors_json, corner_radius, key_spacing, font_family |
| `snippets` | id PK, title, content, language, category, trigger?, favorite, updated_at; index(trigger), index(language) |
| `profile_snippets` | profile_id FK, snippet_id FK; PK(ikkalasi) |
| `user_dictionary` | id PK, word, normalized, language_tag, frequency, updated_at; UQ(normalized,language_tag) |
| `clipboard_items` | id PK, content, created_at, favorite, is_code; index(created_at) |
| `app_profile_rules` | package_name PK, profile_id FK (cascade), enabled |
| `typing_preferences` | profile_id PK/FK, tab_mode?, indent_size?, auto_capitalize?, suggestions? — faqat profil bo‘yicha override |
| `language_settings` | language_tag PK, enabled, position, layout_id FK? |

## dictionary.db

| Jadval | Ustunlar |
|---|---|
| `dictionary_words` | id PK, word, normalized, language_tag, frequency; index(language_tag, normalized) |

## DataStore

Global sozlamalar: faol profil va mavzu, balandlik va kenglik (portrait/landscape alohida), Developer Mode, autocorrect, tovush, vibratsiya, bir qo‘l rejimi, TAB rejimi, faol til, clipboard saqlash muddati.

Takrorlanish bo‘lmasligi uchun: global qiymat DataStore’da, ro‘yxat va profilga xos qiymat Room’da.

## Migratsiya

Room sxemasi `schemas/`ga eksport qilinadi va commit qilinadi. Har versiya uchun migratsiya testi yoziladi. `fallbackToDestructiveMigration` ishlatilmaydi.
