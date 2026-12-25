# SovaManga для Mihon

[![Скачать APK](https://img.shields.io/badge/%D0%A1%D0%BA%D0%B0%D1%87%D0%B0%D1%82%D1%8C-APK-177245?style=for-the-badge)](https://github.com/EnoTiK11m/SovaManga-Mihon/releases/download/v1.6.68/SovaManga-1.6.68.apk)

[![Версия 1.6.68](https://img.shields.io/badge/%D0%B2%D0%B5%D1%80%D1%81%D0%B8%D1%8F-1.6.68-blue)](https://github.com/EnoTiK11m/SovaManga-Mihon/releases/tag/v1.6.68)
[![Лицензия Apache 2.0](https://img.shields.io/badge/%D0%BB%D0%B8%D1%86%D0%B5%D0%BD%D0%B7%D0%B8%D1%8F-Apache%202.0-blue)](LICENSE)
![Android 8.0 и новее](https://img.shields.io/badge/Android-8.0%2B-green)

Независимое расширение для русскоязычного сайта SovaManga на базе шаблона Madara из Keiyoushi. В Mihon можно просматривать каталог, искать тайтлы и читать доступные главы.

## Установка через хранилище Mihon

1. В Mihon откройте **Больше → Настройки → Поисковик → Хранилище расширений** и нажмите **Добавить**.
2. Вставьте этот URL.

```text
https://raw.githubusercontent.com/EnoTiK11m/SovaManga-Mihon/repo/index.json
```

3. Перейдите в **Поисковик → Расширения** и установите SovaManga. Источник появится в разделе **Поисковик → Источники**.

Хранилище содержит только SovaManga и ссылается на тот же APK, что и страница релиза. Если SovaManga уже установлена вручную из этого релиза, достаточно добавить хранилище. Mihon определяет доступные обновления по имени пакета и подписи. Если источник скрыт настройками контента, проверьте, разрешены ли источники со смешанным контентом.

Формат проверен по коду Mihon 0.21.3. Импорт хранилища на телефоне пока не проверен. [Руководство Mihon](https://mihon.app/docs/guides/getting-started).

## Ручная установка

1. Скачайте APK и файл SHA-256 со [страницы релизов](https://github.com/EnoTiK11m/SovaManga-Mihon/releases) и сверьте хеш файла. На Windows для этого можно использовать `Get-FileHash .\SovaManga-1.6.68.apk -Algorithm SHA256`.
2. Откройте скачанный APK на Android 8.0 или новее. Если Android запросит разрешение на установку из этого источника, выдайте его приложению, которым открыли файл.
3. В Mihon откройте **Поисковик → Расширения**. Если SovaManga помечена как недоверенная, нажмите **Доверять** только после проверки файла. Источник появится в разделе **Поисковик → Источники**. Для расширения нужна версия Mihon с поддержкой формата 1.6.

При ручной установке без хранилища скачивайте обновления со страницы релизов. Android устанавливает обновление поверх предыдущей версии при совпадении пакета и подписи.

## Сборка на Windows

Релиз `1.6.68` собран из модуля `src/ru/sovamanga` этого тега поверх [Keiyoushi 450dc063e36ed3cca93ed97d18fbd4a9a4c2f062](https://github.com/keiyoushi/extensions-source/tree/450dc063e36ed3cca93ed97d18fbd4a9a4c2f062).

1. Подготовьте Git, PowerShell 7, JDK 17, [Gradle 9.9.4 binary-only ZIP](https://services.gradle.org/distributions/gradle-9.9.4-bin.zip) и [Android SDK](https://developer.android.com/tools/sdkmanager) с пакетами `platforms;android-37.0`, `build-tools;36.0.0` и `platform-tools`. При установке SDK примите его лицензию, если согласны с условиями. Для JDK задайте `JAVA_HOME` в текущем сеансе. Скрипт проверяет SHA-256 Gradle по [опубликованной сумме](https://gradle.org/release-checksums/).
2. Из каталога клона подготовьте рабочую папку командой `pwsh -File .\scripts\build.ps1 -PrepareOnly`. Скрипт сохранит точный коммит Keiyoushi и скопирует в него модуль.
3. Создайте свой ключ подписи или используйте уже имеющийся. Поместите хранилище в `.build/upstream/signingkey.jks` и задайте `ALIAS`, `KEY_STORE_PASSWORD` и `KEY_PASSWORD` в текущем сеансе. При формате PKCS12 имя файла тоже должно быть `signingkey.jks`, а пароль ключа совпадает с паролем хранилища. Держите хранилище и пароли локально.
4. Запустите сборку и проверку Kotlin и Android-ресурсов. Первый запуск загружает зависимости Keiyoushi. После заполнения локального кэша доступен флаг `-Offline`.

```powershell
pwsh -File .\scripts\build.ps1 -SdkRoot "<путь к SDK>" -GradleZip "<путь к архиву Gradle>"
python .\scripts\smoke.py .build "<путь к SDK>"
```

APK появится в `.build/upstream/src/ru/sovamanga/build/outputs/apk/release`. При повторной сборке с тем же ключом и инструментами SHA-256 релизного APK совпал. APK с вашим ключом будет иметь другую подпись и другой SHA-256.

## Лицензия

Собственный модуль распространяется на условиях [Apache License 2.0](LICENSE). APK включает компоненты Keiyoushi под той же лицензией. Их версии и атрибуция перечислены в [NOTICE](NOTICE). Комиксы и файлы сайта в проект не входят.
