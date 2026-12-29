# BitCraftMapRU

Интерактивная карта и справочник BitCraft Online для Android. Интерфейс на русском языке.

## Возможности

- Карта мира на тайлах prism (`terrain` / `game` / `roads`) с отрицательной осью Y
- Слои биомов, клеймов, империй, шахт и таймеров роста ресурсов
- Справочник ресурсов, предметов, рецептов и существ
- Живые клеймы, империи и рынок Bitjita
- Карточка поселения с выбором цели развития и расчётом цепочки технологий
- Локальные метки, поиск и переход «Показать на карте»
- Автообновление с GitHub Releases с проверкой SHA-256 и pin-сертификата

## Сборка

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Release:

```bash
./gradlew assembleRelease -PversionName=0.1.5 -PversionCode=105
```

Подпись release берётся из `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.

Репозиторий: https://github.com/daaag0n00969/BitCraftMapRU
