![Minecraft · Redstone Alerts](docs/cover.svg)

**Minecraft 1.21.1 · NeoForge 21.1.268 · Java 21 · v1.2.1**

A redstone receiver and a configurable in-game siren for Minecraft. The server reads public regional notices and shares the resulting state with players.

> [!WARNING]
> Это игровой эксперимент. Сведения из внешней ленты могут запаздывать или устаревать. Для решений о безопасности используйте официальные оповещения.

## Как это работает

```mermaid
flowchart LR
  Feed[Публичная лента] --> Monitor
  Monitor --> Signals
  Signals --> Receiver[Приёмник]
  Receiver --> Redstone[Редстоун]
  Redstone --> Lamp[Лампа]
  Redstone --> Siren[Сирена]
```

Сервер опрашивает [ленту Орловской области](https://bplarussia.ru/region/orlovskaya-oblast/) при запуске мира и через 30 секунд после завершения предыдущей проверки. Запросы выполняются даже без установленных блоков. Последнее известное состояние хранится в файле мира `orelalerts.dat`. Если данных нет, приёмник сохраняет предыдущий выход. Для нового блока это 0.

## Быстрый старт

1. Соберите проект с JDK 21. В Windows выполните `.\gradlew.bat build`, в Linux или macOS — `./gradlew build`.
2. Перенесите `build/libs/orelalerts-1.2.1.jar` в папку `mods` клиента и сервера с NeoForge.
3. Найдите приёмник и сирену во вкладке редстоуна или выдайте их командами ниже.
4. Поставьте лампу рядом с приёмником. Откройте настройки пустой рукой и проверьте выход кнопкой теста. Для сирены настройте радиус и громкость.

```text
/give @s orelalerts:receiver
/give @s orelalerts:siren
```

### Рецепт приёмника

| | | |
|---|---|---|
| Железо | Медь | Железо |
| Редстоун | Кварц | Редстоун |
| Железо | Железо | Железо |

## Код и проверки

- [Monitor](src/main/java/ru/orelalerts/Monitor.java) управляет опросом и сохранением состояния.
- [Signals](src/main/java/ru/orelalerts/Signals.java) разбирает записи от новых к старым отдельно для двух категорий.
- [SignalCheck](src/test/java/ru/orelalerts/SignalCheck.java) проверяет порядок записей, неполные данные, расстояние и затухание звука.

Запустите `./gradlew checkSignals` для локальных проверок без обращения к ленте. Задача также входит в `build`. Для первого запуска Gradle понадобится интернет, чтобы получить зависимости.
