# Admin Helper — Android

Android Studio проєкт на Kotlin + WebView + системний overlay service. Вкладки та записи працюють у локальному HTML (WebView DOM storage), бульбашка/вікно та їх позиції зберігаються в SharedPreferences.

## Збірка APK
1. Встановіть Android Studio (актуальну стабільну версію) та Android SDK Platform 35.
2. Розпакуйте архів і відкрийте папку `AdminHelperAndroid` через **Open** в Android Studio.
3. Дочекайтеся Gradle Sync. Якщо IDE запропонує встановити потрібні компоненти SDK — погодьтеся.
4. Для тестового APK: **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. APK буде у `app/build/outputs/apk/debug/app-debug.apk`.

## Перший запуск
- Натисніть **Старт — запустити в фоні**.
- Дозвольте «Відображати поверх інших програм».
- За потреби відкрийте «Налаштування батареї» та вимкніть оптимізацію для Admin Helper (назва пункту залежить від виробника Android).
- У сповіщенні доступні **Пауза/Старт** і **Зупинити**. Кожна дія синхронізує стан бульбашки та WebView; після повторного відкриття панелі стан відновлюється.
- Кнопки копіювання в Android WebView передають текст у нативний `ClipboardManager` через `@JavascriptInterface`.
- Для імпорту використовується системний вибір файлу `ACTION_OPEN_DOCUMENT`; JSON повинен містити масиви `cheats`, `replies`, `manual`, `docs`.
- На телефонах із фірмовими оболонками додатково відкрийте налаштування застосунків/автозапуску та дозвольте автозапуск Admin Helper, якщо такий пункт є.

## Дані та JSON
- Записи автоматично зберігаються в WebView `localStorage` на пристрої.
- Кнопка `⇩ JSON` зберігає файл `admin-helper-data.json` у Downloads; `⇧` відкриває системний вибір JSON-файлу для імпорту.
- Формат експорту: `{ "version": 1, "data": { "cheats": [], "replies": [], "manual": [], "docs": [] } }`.
- Якщо ваші дані Windows зберігаються в окремій папці `Data`, експортуйте їх у сумісний JSON або адаптуйте структуру перед імпортом. Цей проєкт не може автоматично прочитати Windows-папку з іншого пристрою.

## Важливі обмеження Android
- Android вимагає явного дозволу SYSTEM_ALERT_WINDOW та постійного foreground notification.
- Android 12+ може обмежувати запуск foreground service з фону; запускайте його кнопкою в активній Activity.
- Android 14+ має додаткові правила для типів foreground service. У manifest оголошено `FOREGROUND_SERVICE_SPECIAL_USE` і `android:foregroundServiceType="specialUse"` з описом призначення. Для публікації в Google Play треба перевірити актуальну політику Play Console та обґрунтувати тип сервісу.
- Деякі оболонки виробників (Xiaomi, Huawei, Oppo тощо) можуть примусово обмежувати фонову роботу. Foreground service не гарантує абсолютного захисту від завершення процесу.
- Позиція панелі та бульбашки зберігається. Панель можна перетягувати за шапку; кнопка «—» згортає її.
- Це вихідний проєкт, а не підписаний готовий APK. APK збирається локально в Android Studio.

## iPhone / iOS
На iOS стороннім застосункам не дозволено системне плаваюче вікно поверх інших ігор. Альтернатива — PWA/вебзастосунок із локальним збереженням; він не матиме системного overlay поверх гри.


## Автоматична збірка APK через GitHub Actions

У корені репозиторію є `.github/workflows/build-apk.yml`. Завантажте **вміст** папки `AdminHelperAndroid` у корінь репозиторію GitHub, щоб `app/`, `build.gradle.kts` та `settings.gradle.kts` лежали без додаткового рівня вкладеності. На вкладці **Actions** запустіть `Build Admin Helper APK` або зробіть push у гілку `main`/`master`. APK буде доступний в артефактах запуску під назвою `AdminHelper-Mobile-APK`.

## Іконка

Маніфест і сповіщення посилаються на `@mipmap/ic_launcher`. Додайте файли `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png` та `app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.png`. Вихідне зображення `8235668672026434848.jpg` не було прикріплене до цього запиту, тому ці два PNG не включені. Рекомендовано також додати mipmap-ресурси для інших щільностей або adaptive icon.
