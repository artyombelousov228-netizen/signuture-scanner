# Поиск исполняемых файлов по сигнатуре (курсовая работа, вариант 24)

Приложение на Java + JavaFX. Пользователь выбирает сигнатуры из базы, указывает путь —
программа обходит каталоги, сравнивает начало каждого файла с шаблонами и показывает
найденные файлы, их пути и метаданные (размер, даты, владелец, права, SHA-256,
проверка «расширение соответствует содержимому»).

## Возможности
* База сигнатур в текстовом файле `data/signatures.txt` (создаётся при первом запуске, 12 сигнатур: PE/MZ, ELF, Mach-O, Java class, DEX, WebAssembly, shebang, MSI, ZIP/JAR).
* Шаблон HEX с «любым байтом» `??` и смещением от начала файла: `CA FE BA BE 00 00 00 ??`.
* Пополнение и удаление сигнатур из графического интерфейса.
* Поиск по папке или одному файлу, с вложенными папками или без, с кнопкой «Остановить».
* Метаданные выбранного файла, предупреждение о «замаскированном» расширении.
* Журнал log4j2: консоль + файл `logs/signature-scanner.log`.

## Сборка и запуск (нужен JDK 17+)
```
gradle wrapper          # один раз, если нет ./gradlew
./gradlew test          # unit-тесты JUnit 5
./gradlew jar           # build/libs/signature-scanner-1.0.0.jar
java -jar build/libs/signature-scanner-1.0.0.jar
./gradlew javadoc       # документация в build/docs/javadoc
./gradlew run           # запуск без сборки jar
```
Папка `docs` — уже сгенерированная документация.

## Формат файла базы
`имя|смещение|шаблон HEX|расширения через запятую|описание` (строки с `#` — комментарии).

## Структура
* `ru.sigscan.model` — Signature, ScanRequest, ScanResult, ScanSummary, FileMetadata
* `ru.sigscan.service` — SignatureParser, SignatureDatabase, FileScanner, MetadataReader
* `ru.sigscan.ui` — MainApp, панели JavaFX, ScanTask
* `ru.sigscan.util`, `ru.sigscan.exception`
