# Watch Browser

**made by DeepDev**

Полноценный браузер для Wear OS на базе **GeckoView 140** (движок Firefox), а не WebView-заглушка.
Реальный JavaScript, cookies, формы и современные сайты на круглом экране часов.

## Скачать

- **[WatchBrowser-1.0.0-universal.apk](https://github.com/Alexvoda12/watch-browser/releases/download/v1.0.0/WatchBrowser-1.0.0-universal.apk)** —
  универсальный APK для `armeabi-v7a` и `arm64-v8a` (≈291 МБ).
- **[WatchBrowser-1.0.0-source.zip](https://github.com/Alexvoda12/watch-browser/releases/download/v1.0.0/WatchBrowser-1.0.0-source.zip)** —
  исходники проекта.

| Старт | Поиск | Браузер |
|:---:|:---:|:---:|
| <img src="docs/screenshots/01-start.png" width="180"> | <img src="docs/screenshots/02-search.png" width="180"> | <img src="docs/screenshots/03-browser.png" width="180"> |
| **Панель** | **Вкладки** | **Настройки** |
| <img src="docs/screenshots/04-panel.png" width="180"> | <img src="docs/screenshots/05-tabs.png" width="180"> | <img src="docs/screenshots/06-settings.png" width="180"> |
| **О браузере** | **Реальные часы** | |
| <img src="docs/screenshots/07-about.png" width="180"> | <img src="docs/screenshots/08-real-watch.png" width="180"> | |

## Что умеет

- Реальный движок GeckoView: JavaScript, cookies, формы, современные сайты.
- Квадратный viewport 70% диаметра экрана по центру, чёрные поля, все углы видны,
  скролл и зум внутри квадрата. Мобильная вёрстка как в обычном телефоне
  (исправлено через `displayDensityOverride(1.0f)`).
- Стартовый экран без часов: кнопка поиска с именем движка, до 20 закладок
  (список скроллится), вкладки и настройки внизу.
- Экран поиска с часами, выбором поисковика (Google / Яндекс / Bing / DuckDuckGo),
  большой микрофон (Gboard) и кнопка «Ввести».
- Панель управления: 10 действий + адрес/«Ещё»; вкладки 5 обычных и 3 приватных.
- Приватный режим — отдельный процесс `:private`, отдельный профиль Gecko
  (`files/gecko_private`), очистка данных при выходе и убийство процесса.
- Закладки, история (до 5000 записей), до 2 активных загрузок, поиск по странице,
  режим ПК, блокировка рекламы (ETP Strict + отключение для сайта), разрешения,
  очистка данных, две темы, RU/EN, предупреждение HTTP, без синхронизации.

## Совместимость

| Устройство | Экран | ABI | Статус |
|---|---|---|---|
| Galaxy Watch Ultra2 `SM-L715F` | 498×498, 340 dpi | `armeabi-v7a` | проверено на физических часах (debug-сборка) |
| Galaxy Watch 8 44 мм `SM-L330` | 480×480, 327 dpi | `armeabi-v7a` или `arm64-v8a` | универсальный APK содержит оба ABI; физически не проверялось |
| Galaxy Watch 8 40 мм `SM-L320` | 396×396, 327 dpi | `armeabi-v7a` или `arm64-v8a` | универсальный APK содержит оба ABI; интерфейс может быть плотнее |
| Эмулятор Wear OS | 480×480 | `x86_64` | проверено (debug и release) |

**Про Guarantee для Watch 8.** Универсальный APK `WatchBrowser-1.0.0-universal.apk` содержит
нативные библиотеки и для 32-битного `armeabi-v7a`, и для 64-битного `arm64-v8a`, поэтому
риск «не установится из-за ABI» устранён. Watch 8 44 мм по железу почти совпадает с Ultra2:
тот же Exynos W1000, 2 ГБ RAM, 480×480 и Wear OS 6. Но 100% гарантию по ОС/прошивке и
производительности может дать только запуск на конкретных часах: физического Watch 8 у
разработчика нет. На 40 мм (396×396) интерфейс не проверялся физически — он адаптивный,
но некоторые подписи могут быть плотнее.

Если нужно проверить ABI на часах:

```bash
adb shell getprop ro.product.cpu.abilist
```

Универсальный APK подходит для любого из двух вариантов.

## Сборка

Нужны JDK 17 и Android SDK (compileSdk 35).

```bash
# Универсальная ARM-сборка (armeabi-v7a + arm64-v8a) — для Watch 8 и Ultra2
JAVA_HOME=/usr/lib/jvm/java-17-openjdk \
ANDROID_HOME=$HOME/Android/Sdk \
./gradlew :app:assembleRelease -PgeckoAbi=armeabi-v7a,arm64-v8a

# Только 32-битная ARM (как на Ultra2)
./gradlew :app:assembleRelease -PgeckoAbi=armeabi-v7a

# x86_64 — только для эмулятора
./gradlew :app:assembleDebug -PgeckoAbi=x86_64
```

APK: `app/build/outputs/apk/release/app-release.apk` (package `com.watchbrowser`,
debug-подпись для sideload). Готовый универсальный файл:
`WatchBrowser-1.0.0-universal.apk` (≈291 МБ).

Если какая-то нативная библиотека конфликтует с R8, можно собрать без минификации:

```bash
./gradlew :app:assembleRelease -PgeckoAbi=armeabi-v7a,arm64-v8a -Pminify=false
```

В `app/proguard-rules.pro` есть важное правило `-keep class org.mozilla.** { *; }`:
без него минифицированный release падал в `libxul.so` при инициализации NSS, потому что
R8 вырезал внутренний класс, который native-код ищет по имени.

## Установка на часы

1. Включить на часах «Отладка по Wi-Fi» (Wireless debugging) и узнать IP:порт.
2. `adb connect <IP>:<PORT>`
3. `adb install -r WatchBrowser-1.0.0-universal.apk`

Первый запуск занимает время: GeckoView распаковывает ~65 МБ профиля.
Освободите на часах не меньше 300–400 МБ. Во время установки и первого запуска
держите экран включённым (или «Не выключать экран при зарядке»), иначе Wi-Fi/ADB
уходит в сон через ~15 секунд.

## Проверено

- Эмулятор Wear OS (Android 14, x86_64): загрузка локального сайта, JavaScript,
  cookies (HTTP и JS), формы, мобильная вёрстка в квадрате, скролл, зум, переходы.
- Адресная строка: пустое поле, подсказка текущего URL, отправка по Enter.
- Панель, поиск по странице (счётчик «1 of 1»), вкладки и лимиты 5/3.
- Приватный режим: отдельный профиль, загрузка страницы, выход с очисткой
  `files/gecko_private` и убийством процесса `:private`.
- Закладка со стартового экрана, история, загрузка файла, экран загрузок.
- Разрешение геолокации (внутренний диалог + системный), выбор поисковика, микрофон.
- Очистка cookies/данных сайтов, темы, RU/EN, предупреждение HTTP при скачивании.
- Физические часы Galaxy Watch Ultra2 `SM-L715F`: установка debug-сборки, запуск,
  стартовый экран, настройки и исправленная граница контента под заголовком.
- Release-сборка с R8 и правилом `org.mozilla.**`: страница и JavaScript проверены
  на x86_64; ARM-срезы собраны из того же universal AAR.

## Ограничения

- **GeckoView не является официально поддерживаемым движком для Wear OS.** Приложение
  работает, но это не штатный сценарий Mozilla; возможны особенности на прошивках Samsung.
- APK содержит `libxul.so` ~110 МБ; итоговый размер установки заметно больше обычных
  Wear-приложений.
- Широковещательные DRM-видео (Widevine) и часть тяжёлых сайтов могут не работать:
  в сборку не включён `geckoview-exoplayer2`.
- Клавиатура Wear OS (Gboard) открывается в полноэкранном режиме. Ввод адреса сделан
  компактной верхней строкой, отправка — по Enter/синей клавише.
- Геолокация на эмуляторе может не вернуть координаты (нет провайдера); на часах
  используется системная геолокация.
- Приватный режим очищает cookies, кэш и профиль при выходе; обычные вкладки
  сохраняются между запусками.
- Приложение не синхронизирует данные и не отправляет их наружу.

## Структура

- `app/src/main/java/com/watchbrowser/WebEngine.kt` — GeckoRuntime, сессии, вкладки,
  поиск, загрузки, приватный профиль.
- `SiteScreen.kt` — квадратный viewport, панель, поиск по странице.
- `SingleInputScreen.kt` — компактная адресная строка.
- `StartSearchScreens.kt` — стартовый экран и экран поиска.
- `UIRoot.kt`, `BrowserActivity.kt`, `PrivateActivity.kt` — навигация и жизненный цикл.
- `Data.kt`, `SettingsStore.kt`, `SessionStore.kt` — Room/DataStore.
- `proguard-rules.pro` — keep-правила GeckoView/Room для release.
- `testserver.py` — локальный тестовый сайт для проверки.
- `docs/screenshots/` — скриншоты для README.
- `ТЗ.txt` — исходное задание.
