package com.watchbrowser

import java.util.Locale

enum class AppLang { RU, EN }

fun resolveLang(pref: Language): AppLang {
    return when (pref) {
        Language.RU -> AppLang.RU
        Language.EN -> AppLang.EN
        Language.SYSTEM -> {
            val code = Locale.getDefault().language.lowercase(Locale.ROOT)
            if (code == "ru" || code == "uk" || code == "be" || code == "kk") AppLang.RU else AppLang.EN
        }
    }
}

class Strings(val lang: AppLang) {
    private fun s(ru: String, en: String): String = if (lang == AppLang.RU) ru else en

    val appName = "Watch Browser"
    val search = s("Поиск", "Search")
    val searchShort = s("Поиск", "Search")
    val searchWithPrefix = s("Поиск в", "Search with")
    fun searchWith(engine: SearchEngine) = if (lang == AppLang.RU) "Поиск в ${engine.label}" else "Search with ${engine.label}"
    val settings = s("Настройки", "Settings")
    val bookmarks = s("Закладки", "Bookmarks")
    val bookmark = s("Закладка", "Bookmark")
    val tabs = s("Вкладки", "Tabs")
    val tab = s("Вкладка", "Tab")
    val enter = s("Ввести", "Enter text")
    val enterText = s("Ввести текст", "Enter text")
    val listening = s("Слушаю…", "Listening…")
    val recognizing = s("Распознаю…", "Recognizing…")
    val couldNotRecognize = s("Не удалось распознать", "Could not recognize")
    val microphoneUnavailable = s("Микрофон недоступен", "Microphone is unavailable")
    val speechUnavailable = s("Распознавание речи недоступно", "Speech recognition is unavailable")
    val tryAgainOrType = s("Повторите или введите текст", "Try again or type text")
    val cancel = s("Отмена", "Cancel")
    val close = s("Закрыть", "Close")
    val back = s("Назад", "Back")
    val forward = s("Вперёд", "Forward")
    val home = s("Домой", "Home")
    val reload = s("Обновить", "Reload")
    val stop = s("Стоп", "Stop")
    val more = s("Ещё", "More")
    val open = s("Открыть", "Open")
    val openInNewTab = s("Открыть в новой вкладке", "Open in new tab")
    val copyLink = s("Копировать ссылку", "Copy link")
    val linkCopied = s("Ссылка скопирована", "Link copied")
    val linkBlocked = s("Ссылка заблокирована", "Link blocked")
    val externalLink = s("Открыть во внешнем приложении?", "Open in an external app?")
    val externalLinkText = s("Ссылка откроется вне браузера.", "This link will open outside the browser.")
    val noAppForLink = s("Нет приложения для этой ссылки", "No app for this link")
    val openAction = s("Открыть", "Open")
    val on = s("Вкл", "On")
    val off = s("Выкл", "Off")
    val enabledLabel = s("Включено", "On")
    val disabledLabel = s("Выключено", "Off")
    val add = s("Добавить", "Add")
    val save = s("Сохранить", "Save")
    val edit = s("Редактировать", "Edit")
    val delete = s("Удалить", "Delete")
    val remove = s("Удалить", "Remove")
    val moveUp = s("Переместить вверх", "Move up")
    val moveDown = s("Переместить вниз", "Move down")
    val done = s("Готово", "Done")
    val closeTab = s("Закрыть вкладку", "Close tab")
    val newTab = s("Новая вкладка", "New tab")
    val private = s("Приватно", "Private")
    val privateMode = s("Приватный режим", "Private mode")
    val privateSession = s("Приватная сессия", "Private session")
    val privateModeSubtitle = s("Данные удаляются после выхода", "Data is erased when you exit")
    val exitPrivate = s("Выйти из приватного режима", "Exit private mode")
    val exitShort = s("Выйти", "Exit")
    val exitPrivateConfirm = s("Выйти и удалить приватные данные?", "Exit and erase private data?")
    val clear = s("Очистить", "Clear")
    val clearData = s("Очистить данные", "Clear data")
    val dataCleared = s("Данные очищены", "Data cleared")
    val clearDataConfirm = s("Удалить выбранные данные? Это действие нельзя отменить.", "Erase the selected data? This cannot be undone.")
    val cookiesAndSiteData = s("Cookies и данные сайтов", "Cookies and site data")
    val cache = s("Кэш", "Cache")
    val history = s("История", "History")
    val sitePermissions = s("Разрешения сайтов", "Site permissions")
    val downloadsList = s("Список загрузок", "Downloads list")
    val selectAtLeastOne = s("Выберите хотя бы один пункт", "Select at least one item")
    val bookmarksNotDeleted = s("Закладки и настройки не удаляются", "Bookmarks and settings are not erased")
    val downloads = s("Загрузки", "Downloads")
    val download = s("Скачать", "Download")
    val downloadFile = s("Скачать файл", "Download file")
    val downloadConfirm = s("Скачать файл?", "Download this file?")
    val fileName = s("Имя файла", "File name")
    val fileSizeUnknown = s("Размер неизвестен", "Size unknown")
    val insecureDownload = s("Сайт не использует HTTPS. Файл может быть небезопасен.", "The site is not using HTTPS. This file may be unsafe.")
    val privateDownloadWarning = s("Файл будет удалён после выхода из приватной сессии.", "The file will be erased when the private session ends.")
    val downloadStarted = s("Загрузка началась", "Download started")
    val downloadFailed = s("Не удалось скачать файл", "Download failed")
    val downloadLimit = s("Не более двух одновременных загрузок", "No more than two active downloads")
    val downloadRemoved = s("Удалено из списка загрузок", "Removed from downloads")
    val downloading = s("Загрузка", "Downloading")
    val paused = s("Пауза", "Paused")
    val completed = s("Завершено", "Completed")
    val error = s("Ошибка", "Error")
    val cancelled = s("Отменено", "Cancelled")
    val openFile = s("Открыть файл", "Open file")
    val share = s("Поделиться", "Share")
    val removeDownload = s("Удалить из списка", "Remove from list")
    val clearCompleted = s("Очистить завершённые", "Clear completed")
    val noDownloads = s("Загрузок нет", "No downloads")
    val cannotOpenFile = s("Не удалось открыть файл", "Could not open file")
    val noAppForFile = s("Нет приложения для открытия файла", "No app can open this file")
    val findInPage = s("Найти на странице", "Find in page")
    val find = s("Найти", "Find")
    val previousMatch = s("Предыдущее совпадение", "Previous match")
    val nextMatch = s("Следующее совпадение", "Next match")
    val noMatches = s("Нет совпадений", "No matches")
    fun matchCounter(index: Int, total: Int): String =
        if (total <= 0) noMatches else if (lang == AppLang.RU) "$index из $total" else "$index of $total"
    val desktopMode = s("Режим ПК", "Desktop mode")
    val mobileMode = s("Мобильная версия", "Mobile version")
    val desktopBadge = s("ПК", "PC")
    val adblock = s("Блокировка рекламы", "Ad blocking")
    val disableAdblockHere = s("Отключить блокировку рекламы на этом сайте", "Disable ad blocking on this site")
    val enableAdblockHere = s("Включить блокировку рекламы на этом сайте", "Enable ad blocking on this site")
    val adblockDisabledHere = s("Блокировка рекламы отключена для сайта", "Ad blocking is off for this site")
    val adblockEnabledHere = s("Блокировка рекламы включена для сайта", "Ad blocking is on for this site")
    val popupBlocked = s("Всплывающее окно заблокировано", "Popup blocked")
    val blockPopups = s("Блокировать всплывающие окна", "Block pop-up windows")
    val addBookmark = s("Добавить в закладки", "Add bookmark")
    val removeBookmark = s("Удалить из закладок", "Remove bookmark")
    val editBookmark = s("Редактировать закладку", "Edit bookmark")
    val bookmarkAdded = s("Добавлено в закладки", "Added to bookmarks")
    val bookmarkRemoved = s("Удалено из закладок", "Removed from bookmarks")
    val noBookmarks = s("Закладок пока нет", "No bookmarks yet")
    val noBookmarksHint = s("Добавьте страницу через ★ в панели браузера", "Add a page with ★ in the browser panel")
    val noSavedBookmarks = s("Нет сохранённых закладок", "No saved bookmarks")
    val bookmarkAddedHint = s("Добавьте закладку вручную или через панель браузера", "Add a bookmark manually or from the browser panel")
    val searchBookmarks = s("Поиск по закладкам", "Search bookmarks")
    val addBookmarkManually = s("Добавить вручную", "Add manually")
    val title = s("Название", "Title")
    val url = s("URL", "URL")
    val duplicateBookmark = s("Такая закладка уже есть", "This bookmark already exists")
    val invalidUrl = s("Некорректный адрес", "Invalid address")
    val bookmarkCount = s("закладок", "bookmarks")
    val noHistory = s("История пуста", "History is empty")
    val searchHistory = s("Поиск по истории", "Search history")
    val clearHistory = s("Очистить историю", "Clear history")
    val clearHistoryConfirm = s("Очистить всю историю?", "Clear all history?")
    val historyCleared = s("История очищена", "History cleared")
    val entryDeleted = s("Запись удалена", "Entry removed")
    val today = s("Сегодня", "Today")
    val yesterday = s("Вчера", "Yesterday")
    val unknownDate = s("Ранее", "Earlier")
    val deleteEntry = s("Удалить запись", "Delete entry")
    val deleteEntryConfirm = s("Удалить эту запись?", "Delete this entry?")
    val address = s("Адрес или запрос", "Address or query")
    val go = s("Перейти", "Go")
    val pageAddress = s("Адрес страницы", "Page address")
    val addressEditorHint = s("Введите URL или поисковый запрос", "Enter a URL or search query")
    val siteNotSecure = s("Сайт не защищён", "Site is not secure")
    val secure = s("Защищено", "Secure")
    val notSecure = s("Не защищено", "Not secure")
    val loading = s("Загрузка", "Loading")
    val settingsSearchEngine = s("Поисковая система", "Search engine")
    val settingsHomePage = s("Домашняя страница", "Home page")
    val startScreen = s("Стартовый экран", "Start screen")
    val customUrl = s("Свой URL", "Custom URL")
    val startup = s("При запуске", "On startup")
    val startupStart = s("Стартовый экран", "Start screen")
    val startupLast = s("Последняя страница", "Last page")
    val pageScale = s("Масштаб страницы", "Page scale")
    val fitToWidth = s("По ширине", "Fit to width")
    val cookies = s("Cookies", "Cookies")
    val cookiesAll = s("Разрешить все", "Allow all")
    val cookiesThirdParty = s("Блокировать сторонние", "Block third-party")
    val cookiesBlockAll = s("Блокировать все", "Block all")
    val javaScript = s("JavaScript", "JavaScript")
    val theme = s("Тема", "Theme")
    val themeBlackBlue = s("Чёрный/синий", "Black/Blue")
    val themeOneUi = s("Samsung One UI", "Samsung One UI")
    val language = s("Язык", "Language")
    val systemLanguage = s("Системный", "System")
    val russian = s("Русский", "Russian")
    val english = s("English", "English")
    val about = s("О браузере", "About browser")
    val aboutVersion = s("Версия приложения", "App version")
    val aboutWebView = s("Версия GeckoView", "GeckoView version")
    val aboutWearOs = s("Версия Wear OS", "Wear OS version")
    val aboutModel = s("Модель часов", "Watch model")
    val aboutLicenses = s("Лицензии", "Licenses")
    val licensesText = s("Приложение использует AndroidX, Jetpack Compose и GeckoView (Mozilla Public License 2.0). Сторонние библиотеки распространяются по лицензии Apache 2.0.", "This app uses AndroidX, Jetpack Compose and GeckoView (Mozilla Public License 2.0). Third-party libraries are licensed under Apache 2.0.")
    val general = s("Основное", "General")
    val data = s("Данные", "Data")
    val appearance = s("Вид", "Appearance")
    val privacyAndSecurity = s("Приватность и безопасность", "Privacy and security")
    val browser = s("Браузер", "Browser")
    val newTabLimit = s("Открыто максимум 5 вкладок. Закройте одну из вкладок", "The maximum of 5 tabs is open. Close one of the tabs")
    val newPrivateTabLimit = s("Открыто максимум 3 приватные вкладки. Закройте одну из вкладок", "The maximum of 3 private tabs is open. Close one of the tabs")
    val noInternet = s("Нет подключения к интернету", "No internet connection")
    val pageLoadFailed = s("Не удалось загрузить страницу", "Could not load the page")
    val siteNotResponding = s("Сайт не отвечает", "The site is not responding")
    val sslFailed = s("Защищённое соединение не установлено", "Secure connection could not be established")
    val pageStopped = s("Страница остановлена", "Page stopped")
    val webViewCrashed = s("WebView остановился", "WebView stopped")
    val netErrorText = s("Проверьте подключение к Wi-Fi или LTE и повторите попытку.", "Check your Wi-Fi or LTE connection and try again.")
    val generalErrorText = s("Сайт недоступен. Проверьте адрес или подключение.", "The site is unavailable. Check the address or connection.")
    val sslErrorText = s("Сертификат сайта недействителен. Переход заблокирован из соображений безопасности.", "The site certificate is invalid. Navigation is blocked for your safety.")
    val stoppedText = s("Загрузка страницы была прервана. Попробуйте открыть её снова.", "The page load was interrupted. Try opening it again.")
    val retry = s("Повторить", "Retry")
    val details = s("Подробности", "Details")
    val loadingPage = s("Идёт загрузка", "Loading")
    val sitePermissionRequest = s("Сайт запрашивает разрешение", "Site permission request")
    val allow = s("Разрешить", "Allow")
    val block = s("Заблокировать", "Block")
    val rememberChoice = s("Запомнить выбор", "Remember choice")
    val permissionMicrophone = s("Микрофон", "Microphone")
    val permissionCamera = s("Камера", "Camera")
    val permissionLocation = s("Геолокация", "Location")
    val permissionNotifications = s("Уведомления", "Notifications")
    val permissionStorage = s("Файлы", "Files")
    val chooseSearchEngine = s("Поисковая система", "Search engine")
    val searchIn = s("Поиск", "Search")
    val noSearchResults = s("Нет результатов", "No results")
    val pageLoadError = s("Ошибка загрузки", "Loading error")
    val openBrowser = s("Открыть браузер", "Open browser")
    val browserTabLimitShort = s("Лимит вкладок", "Tab limit")
    val popupBlockedShort = s("Всплывающее окно заблокировано", "Popup blocked")
    val copied = s("Скопировано", "Copied")
    val closeMenu = s("Закрыть меню", "Close menu")
    val selectEngine = s("Выбрать поисковую систему", "Choose search engine")
    val checkMark = s("Выбрано", "Selected")
    val searchPlaceholder = s("Введите запрос", "Type a query")
    val webSearch = s("Веб-поиск", "Web search")
    val actions = s("Действия", "Actions")
    val zoomIn = s("Увеличить", "Zoom in")
    val zoomOut = s("Уменьшить", "Zoom out")
    val zoom = s("Масштаб", "Zoom")
    fun zoomValue(percent: Int) = if (lang == AppLang.RU) "Масштаб: $percent%" else "Zoom: $percent%"
    val pageProgress = s("Загрузка страницы", "Page loading")
    val bookmarkAddedState = s("Закладка добавлена", "Bookmark added")
    val backUnavailable = s("Кнопка назад недоступна", "Back is unavailable")
    val privateModeDescription = s("Приватный режим", "Private mode")
    val httpWarning = s("Сайт не использует защищённое соединение", "This site is not using a secure connection")
    val httpWarningFirst = s("Сайт не защищён. Данные могут быть перехвачены.", "Site is not secure. Your data may be intercepted.")
    val filePickerUnavailable = s("Выбор файлов недоступен на этом устройстве", "File selection is unavailable on this device")
    val maxTabsDescription = s("Максимум вкладок", "Maximum tabs")
    val addressOrQuery = s("Адрес или запрос", "Address or query")
    val unknownSize = s("Размер неизвестен", "Unknown size")
    val closeSearch = s("Закрыть поиск", "Close search")
    val openSettings = s("Открыть настройки", "Open settings")
    val openTabs = s("Открыть вкладки", "Open tabs")
    val openSearch = s("Открыть поиск", "Open search")
    val openPanel = s("Открыть панель управления", "Open browser controls")
    val dragToScroll = s("Прокрутите список", "Scroll the list")
    fun tabCount(n: Int) = if (n == 1) s("$n вкладка", "$n tab") else s("$n вкладок", "$n tabs")
    fun privateTabCount(n: Int) = if (n == 1) s("$n приватная вкладка", "$n private tab") else s("$n приватных вкладок", "$n private tabs")
    fun bookmarkCountLabel(n: Int): String = when {
        lang == AppLang.RU -> "$n ${pluralRu(n, "закладка", "закладки", "закладок")}"
        n == 1 -> "$n bookmark"
        else -> "$n bookmarks"
    }
    fun historyCountLabel(n: Int): String = when {
        lang == AppLang.RU -> "$n ${pluralRu(n, "запись", "записи", "записей")}"
        n == 1 -> "$n entry"
        else -> "$n entries"
    }
    fun downloadCountLabel(n: Int): String = when {
        lang == AppLang.RU -> "$n ${pluralRu(n, "загрузка", "загрузки", "загрузок")}"
        n == 1 -> "$n download"
        else -> "$n downloads"
    }
    fun matchCountLabel(n: Int): String = when {
        lang == AppLang.RU -> "$n ${pluralRu(n, "совпадение", "совпадения", "совпадений")}"
        n == 1 -> "$n match"
        else -> "$n matches"
    }
    fun tabsLimit(isPrivate: Boolean) = if (isPrivate) 3 else 5
    fun limitMessage(isPrivate: Boolean) = if (isPrivate) newPrivateTabLimit else newTabLimit
}

private fun pluralRu(n: Int, one: String, few: String, many: String): String {
    val abs = kotlin.math.abs(n) % 100
    if (abs in 11..19) return many
    return when (abs % 10) {
        1 -> one
        2, 3, 4 -> few
        else -> many
    }
}
