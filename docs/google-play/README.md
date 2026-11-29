# Google Play — всё для ручной публикации

Тексты лежат в `listing/<язык>/*.txt` (копируйте как есть), графика — в `graphics/`.
Ниже — что вписать в каждое поле Play Console и в каком порядке.

## 0. Перед стартом

- **Нужен AAB, не APK.** Релизный workflow кладёт в GitHub Release ещё и `Lingvale-v<версия>.aab`.
  Первая версия для Play — **v1.8.0** (перестановка домов и украшения, которые всегда стоят в деревне).
  Секреты `SIGNING_*` в репозитории заданы; без них сборка подписывается debug-ключом, а такой файл Play отклонит.
- **Подпись — самое важное для Lingvale.** Приложения семейства отвечают только той Lingvale, которая подписана
  её релизным ключом: в мосту каждого приложения зашит SHA-256 сертификата
  `cef40a1786896d829cfa53115693ac9a53fc0349eab84baf64efa648592d1abf` (CN=Lingvale, им подписаны все релизы на GitHub).
  Поэтому при первой загрузке в **Play App Signing** выберите **«Использовать свой ключ»** и загрузите ключ из того же
  keystore через PEPK (инструкция в самом диалоге). Если оставить «Google создаст ключ подписи», Lingvale из Play
  будет подписана ключом Google, и все дома встанут с пометкой «собран другим ключом» — деревня не заработает,
  а исправить это потом можно будет только выпуском новых версий всех тринадцати приложений.
- **Регистрация имени пакета.** Play Console при создании приложения пишет «You can't use this package
  name because it hasn't been registered». Порядок
  ([справка Google](https://support.google.com/googleplay/android-developer/answer/16761053)):
  1. Play Console → **Android developer verification** → **Package names** → **Register package name** → `app.lingvale`.
  2. **Select key** → ключ с SHA-256 `cef40a1786896d829cfa53115693ac9a53fc0349eab84baf64efa648592d1abf`.
  3. **Upload APK** → скопировать сниппет. Ключ есть только в секретах GitHub, так что APK собирает workflow
     **Package registration proof** (Actions → Run workflow → вставить сниппет); он кладёт сниппет в
     `assets/adi-registration.properties`, подписывает релизным ключом и проверяет сертификат. APK — в артефактах запуска.
  4. Дождаться письма о регистрации, потом создавать приложение.
- **Языки.** AAB собирается без разбиения по языкам (`bundle.language.enableSplit = false`), иначе Play
  ставит только язык телефона и переключение языка в настройках перестаёт работать. Не удаляйте этот блок.
- **versionCode** берётся из номера запуска workflow (`github.run_number`), он только растёт — Play это устраивает.
- **Новый личный аккаунт разработчика** (создан после ноября 2023): перед выходом в production нужен
  закрытый тест — минимум 12 тестировщиков, которые не выходят из теста 14 дней подряд.
- **Политика конфиденциальности** — `PRIVACY.md` в корне репозитория. Ссылка:
  `https://github.com/bigdevwhale/lingvale/blob/main/PRIVACY.md`
- **Автозагрузка из CI** (`.github/workflows/play.yml`) — после каждого успешного Release берёт AAB из
  релиза и отправляет в Play, release notes — из `listing/*/release_notes.txt` на теге. До первой ручной
  загрузки она не нужна, поэтому:
  1. В репозитории Settings → Environments → создать **`google-play`** с Required reviewer (вы) —
     иначе job запустится без подтверждения сразу после релиза.
  2. Play Console → Users and permissions → дать `play-publisher@intense-context-514611-h3.iam.gserviceaccount.com`
     право выпускать релизы для Lingvale.
  3. В Google Cloud у пула `github` (Workload Identity Federation) разрешить репозиторию
     `bigdevwhale/lingvale` действовать от имени этого сервисного аккаунта — так же, как для остальных приложений.
  Пока это не сделано, отклоняйте запуск «Google Play» после релиза (или он упадёт на авторизации — без вреда).
  Графику листинга потом можно перезаливать workflow **Google Play listing** (`play-listing.yml`).

## 1. Создание приложения

| Поле | Значение |
|---|---|
| App name | `Lingvale: Pet Village` |
| Default language | English (United States) – en-US |
| App or game | App |
| Free or paid | Free |
| Declarations | обе галочки (Developer Program Policies, US export laws) |

## 2. Store listing → Main store listing

| Поле | en-US | ru-RU (Add translations → Russian) |
|---|---|---|
| App name (≤30) | `listing/en-US/title.txt` | `listing/ru-RU/title.txt` |
| Short description (≤80) | `listing/en-US/short_description.txt` | `listing/ru-RU/short_description.txt` |
| Full description (≤4000) | `listing/en-US/full_description.txt` | `listing/ru-RU/full_description.txt` |
| App icon 512×512 | `graphics/icon-512.png` | та же |
| Feature graphic 1024×500 | `graphics/feature-graphic-en.png` | `graphics/feature-graphic-ru.png` |
| Phone screenshots (2–8) | `graphics/screenshots-en/1…8.png` | `graphics/screenshots-ru/1…8.png` |
| Tablet screenshots | можно не загружать | — |
| Video | пусто | — |

Графика — в стиле «деревенской почты», как посты Lingvale: пергамент, марки с питомцами, штемпели, сургуч,
экраны лежат на листе как фотокарточки. Скриншоты 1080×1920 (Play не берёт картинки длиннее двух ширин, поэтому
экран уходит за нижний край под подписью). На них: долина со всеми украшениями, дом изнутри, лавка, зимняя долина
с новыми обликами домов, альбом марок, деревенский вестник, задания и достижения, перестановка домов.

Экраны рисуются без телефона: `RenderStore` строит деревню из всех тринадцати домов со свежими днями (на демо-сборке
дни устаревают, и экраны выходят пустыми), питомцев берёт из соседних репозиториев (`../puffling` …), а четыре
приложения, которые рисуют питомцев кодом, — из `promo/pets`. Нужен `pip install pillow`. Как пересобрать:

```bash
./gradlew :app:testDebugUnitTest -Prender --tests app.lingvale.RenderStore   # app/build/art/store/{ru,en}, 18 экранов
python tools/play.py --from-build   # восемь выбранных → docs/raw, затем графика для Play
```

Какие экраны и с какими подписями идут в магазин — список `PAGES` в `tools/play.py`.

## 3. Store settings

| Поле | Значение |
|---|---|
| App category | Application → **Lifestyle** |
| Tags (до 5) | **Lifestyle**, **Self-help**, **Productivity**, **Entertainment**. Activity tracker не берём: он из Health & fitness, и по нему придут за шагомером |
| Email address | *ваш публичный email* — обязательно, его увидят все |
| Website | `https://bigdevwhale.github.io/stillcraft/apps/lingvale/` |
| Phone | пусто |
| External marketing | можно оставить включённым |

**Категория.** Lingvale собирает дела из дыхания, спорта, денег, учёбы, книг, музыки и работы — ни одна узкая
категория не подходит, а Lifestyle — общая для «жизни целиком». Не Games: игровые элементы — оформление
дневника, а не игра. Категорию можно сменить позже.

**Имя разработчика** (Settings → Developer account) — **Stillcraft**, одинаковое для всех приложений:
тогда Play сам покажет под карточкой «Другие приложения этого разработчика» — для Lingvale это особенно полезно.

## 4. App content (Policy → App content)

**Privacy policy** — URL выше.

**App access** — *All or some functionality is restricted*. Без приложений семейства долина пустая, и ревьюер
может решить, что приложение не работает. Инструкция для ревьюера (Add instructions):

> Lingvale is a hub for our other apps: it shows the pets and activity of the Stillcraft apps installed on the same
> phone (Songling, Familiar, Reelkin, Pumpling, Pennyling, Inkling, Questling on Google Play). No login is needed.
> To see it working: install any of them from Google Play (for example Songling), open it once, then open Lingvale,
> tap the «+ Build» plot and build its house. The house, its pets and its days appear in the valley.

**Ads** — *No, my app does not contain ads.*

**Content rating** (анкета IARC)
- Email — ваш; категория — **All Other App Types**.
- Насилия, страха, сексуального контента, ненормативной лексики, наркотиков, азартных игр — **No**.
  Светлячки — внутренняя валюта, которую только зарабатывают делами в приложениях; за деньги её не купить, покупок нет.
- **Users interact / share content** — **No**: общения между пользователями нет.
- **Web browser / unrestricted internet** — **No** (у приложения нет даже разрешения на интернет).
- **Location** — **No**.
- Ожидаемый результат: Everyone / PEGI 3 / 0+.

**Target audience and content**
- Target age: **13–15, 16–17, 18 and over**. Младше 13 не отмечать: иначе действует политика Families с отдельными требованиями.
- *Could your store listing unintentionally appeal to children?* → **No**: это сводка дел и привычек из других
  приложений; пиксельная деревня — оформление. Если Google не согласится, ответ меняется на Yes без последствий для 13+.

**News apps** — No.

**COVID-19 contact tracing and status apps** — My app is not a publicly available COVID-19 app.

**Data safety**

У Lingvale нет разрешения `INTERNET`, так что с телефона она ничего не может отправить. Обработка на устройстве
сбором не считается.
- *Does your app collect or share any of the required user data types?* → **No**.
- Итог в карточке: «No data collected», «No data shared with third parties».
- Файл переезда пользователь сам сохраняет через системный диалог туда, куда выберет, — это не сбор данных приложением.
  Системное резервное копирование Android делает система, а не приложение, его не декларируем.

**Government apps** — No.

**Financial features** — *My app doesn't provide any financial features.* (Pennyling показывает в деревне свои траты,
но Lingvale только отображает их, ничего не считает и не проводит.)

**Health apps** — No.

**Advertising ID** — *No* (рекламы и SDK аналитики нет, разрешения `AD_ID` в сборке нет).

**Permissions** — декларировать нечего. В итоговом манифесте одно разрешение — внутреннее
`app.lingvale.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` из AndroidX. `QUERY_ALL_PACKAGES` нет: приложения семейства
перечислены поимённо в `<queries>` манифеста. Foreground-сервисов, будильников, уведомлений и местоположения нет.

## 5. Pricing & distribution

- Countries / regions: все доступные.
- Free, без встроенных покупок.

## 6. Релиз

1. Testing → **Internal testing** (или Closed testing, если аккаунт новый) → Create new release.
2. Загрузить `Lingvale-v1.8.0.aab` из GitHub Release. В диалоге подписи — **свой ключ** (см. раздел 0).
3. Release name: `1.8.0`. Release notes:

```
<en-US>
(listing/en-US/release_notes.txt)
</en-US>
<ru-RU>
(listing/ru-RU/release_notes.txt)
</ru-RU>
```

4. Review release → Start rollout. Первая проверка Google обычно занимает от нескольких дней до недели.
5. После установки из Play проверьте главное — подпись: поставьте из Play любое приложение семейства (например,
   Songling), откройте его, затем Lingvale → «+ Построить». Дом должен встать с жителями. Если в списке написано
   «собран другим ключом», Play подписал Lingvale не тем ключом — остановите раскатку и проверьте Play App Signing.
   Заодно: Настройки → Язык → Русский/English — экран переключается сразу.

## Следующие версии

- `release_notes.txt` переписать под новую версию (≤500 символов — `play.yml` это проверяет). Дальше релиз уходит
  в Play сам через `play.yml` после подтверждения в окружении `google-play`.
- Скриншоты пересобирать, только если поменялись показанные экраны.

## После публикации

- Добавьте в README бейдж и ссылку `https://play.google.com/store/apps/details?id=app.lingvale`.
- В `release.yml`, как у Songling, допишите в заметки релиза строку
  `**[Get it on Google Play](https://play.google.com/store/apps/details?id=app.lingvale)** · or download Lingvale.apk below`.
