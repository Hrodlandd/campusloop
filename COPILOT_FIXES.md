# CampusLoop: задачи на исправление для GitHub Copilot

## Как пользоваться

Положите файл в корень репозитория. В Copilot Chat (режим Agent) давайте **по одной задаче**:

> Выполни задачу N из #file:COPILOT_FIXES.md. Соблюдай «Общие правила». Не трогай остальные задачи.

После каждой задачи запускайте тесты и делайте отдельный коммит.

## Общие правила (для Copilot)

- Backend: `backend/`, Java 21, Spring Boot, пакет `com.hrodland.campusloop`. Frontend: `frontend/`, React + Vite.
- Пути ниже: `J/` = `backend/src/main/java/com/hrodland/campusloop/`, `F/` = `frontend/src/`.
- Не меняй контракт API без явного указания. Не делай рефакторинг вне задачи.
- На каждое исправление в backend добавь тест в `backend/src/test/java`.
- Проверка: `backend/mvnw -f backend/pom.xml test` и `npm run build` в `frontend/`.
- Не добавляй секреты, пароли и ключи в код.

---

## P0 — критично

### Задача 1. Убрать пароль БД по умолчанию
Файл: `backend/src/main/resources/application.properties`
- `spring.datasource.password=${SPRING_DATASOURCE_PASSWORD}` — без значения по умолчанию.
- Добавь `.env.example` с именами переменных без значений и обнови `backend/README.md`.
- Тестовый `application.properties` не меняй.

### Задача 2. Удаление чужих картинок через `imageUrl`
Файлы: `J/service/ListingService.java`, `J/dto/ListingUpsertRequest.java`, `J/repository/ListingRepository.java`

Проблема: клиент может передать в `imageUrl` путь `/uploads/...` чужого объявления. Если потом изменить или очистить `imageUrl` у своего, `cleanupAfterCompletion` удалит чужой файл.

Сделать:
- В `create` без файла: `imageUrl` из запроса игнорируется или отклоняется с 400. Картинка появляется только через multipart-загрузку.
- В `update` без файла: разрешены только два значения — текущий `listing.getImageUrl()` (оставить) или `null`/пусто (удалить). Всё остальное — 400.
- Внешние `http(s)` URL больше не принимать (сейчас это позволяет ставить трекинговые картинки, собирающие IP зрителей). Уже сохранённые значения оставить можно.
- Добавь `boolean existsByImageUrlAndIdNot(String imageUrl, Long id)` и не удаляй файл, если на него ссылается другое объявление.

Тесты: пользователь B не может присвоить картинку пользователя A; после любых операций B файл A существует.

### Задача 3. Сортировка по произвольным полям
Файлы: `J/controller/ListingController.java`, `J/controller/ModerationController.java`, `application.properties`

Проблема: `?sort=owner.passwordHash` или `?sort=owner.email` принимается на публичном эндпоинте и раскрывает порядок скрытых значений. Несуществующее поле даёт 500.

Сделать:
- Общий метод-валидатор: разрешены только `createdAt`, `price`, `title`, иначе 400. Применить в обоих контроллерах.
- Направление по умолчанию — `createdAt,desc`.
- `spring.data.web.pageable.max-page-size=50`.

Тест: `sort=owner.passwordHash` → 400.

### Задача 4. Защита входа и регистрации
Файлы: `J/security/`, `J/service/AuthService.java`, `J/dto/RegisterRequest.java`
- Rate limit на `/api/auth/login` (5 попыток в минуту на пару IP + email) и `/api/auth/register` (3 в час на IP). Ответ 429. Счётчики в памяти с автоматическим истечением (например, Caffeine). `X-Forwarded-For` не доверять без настроенного прокси.
- Пароль: ограничение BCrypt — 72 **байта**, а `@Size(max = 72)` считает символы. Кириллический пароль из 40 символов приведёт к ошибке сервера. Добавь валидатор по `getBytes(UTF_8).length <= 72` с ответом 400; то же в `BootstrapAccounts`.

---

## P1 — ошибки в логике

### Задача 6. Flyway вместо `ddl-auto=update`
Проблема: `ExchangeRequestSchemaRepair` на каждом старте выполняет `ALTER TABLE` и пересоздаёт constraint. `ddl-auto=update` ненадёжен: например, `Listing.version` (NOT NULL без default) не добавится в непустую таблицу.
- Добавь `spring-boot-starter-flyway` и `flyway-database-postgresql`.
- `V1__init.sql` — полная текущая схема (сгенерируй из сущностей и сверь с `pg_dump --schema-only`).
- `spring.flyway.baseline-on-migrate=true`, `spring.flyway.baseline-version=1`, `spring.jpa.hibernate.ddl-auto=validate`.
- `V2__repair.sql` — идемпотентно перенеси правки из `ExchangeRequestSchemaRepair` и добавь `listings.version bigint not null default 0`, если колонки нет. Затем удали этот класс.
- В тестовых настройках: `spring.flyway.enabled=false`.

Перед запуском на рабочей БД сделайте backup.

### Задача 7. Гонки при обработке заявок
Файлы: `J/service/RequestService.java`, `J/repository/ExchangeRequestRepository.java`

Проблема: если обе стороны одновременно подтверждают закрытие, один флаг может затереть другой. Так же конфликтуют одновременные accept и decline.

Сделать для `accept`, `decline`, `confirmClosure` в таком порядке:
1. Получить только `listingId` запросом-проекцией (`select r.listing.id ...`), не загружая сущность.
2. Заблокировать объявление через `listings.findByIdForUpdate`.
3. Загрузить заявку новым методом с `@Lock(PESSIMISTIC_WRITE)`.
4. Проверить права и статус.

Единый порядок блокировок (объявление → заявка) предотвращает deadlock. В `ApiExceptionHandler` добавь обработку `OptimisticLockingFailureException` и `PessimisticLockingFailureException` → 409 (сейчас 500).

Тест: два параллельных `confirmClosure` дают статус `COMPLETED`.

### Задача 8. Зависшие и «осиротевшие» сделки
Файлы: `J/service/{RequestService,ListingService,ChatService}.java`, `J/model/ExchangeRequestStatus.java`, `F/pages/DashboardPage.jsx`

Проблемы: принятую заявку нельзя отменить (объявление навсегда `RESERVED`); зарезервированное объявление можно удалить, а заявки и чат останутся.

Сделать:
- Статус `CANCELLED` + Flyway-миграция check constraint.
- `POST /api/requests/{id}/cancel`: владелец или автор отменяет `ACCEPTED` (объявление → `AVAILABLE`, флаги закрытия сбросить); автор может отменить и свою `PENDING`.
- `delete` владельцем: для `RESERVED` — 409; для `AVAILABLE` все `PENDING` → `DECLINED`.
- `moderateDelete`: все `PENDING` и `ACCEPTED` → `CANCELLED`.
- `confirmClosure`, `accept`, чат: отказ, если объявление удалено или любой участник забанен.
- Frontend: кнопка отмены; исправить текст «This will also remove its requests» — заявки не удаляются.

### Задача 9. CORS для раздельного хостинга
README предлагает `VITE_API_URL`, но CORS не настроен, и браузер заблокирует запросы.
- `app.cors.allowed-origins=${CORS_ALLOWED_ORIGINS:}`; если задано, подключи `CorsConfigurationSource` только для этих origin (без `*`), методы `GET,POST,PUT,PATCH,DELETE,OPTIONS`, заголовки `Authorization,Content-Type`.

### Задача 10. Пути к загруженным файлам
Проблема: `uploads` и `profile-uploads` относительные, поэтому запуск из корня и из `backend/` использует разные папки, и картинки «пропадают».
- Требуй абсолютный путь в `prod`; локально по умолчанию `${user.home}/.campusloop/uploads` и `.../profile-uploads`.
- Добавь в README инструкцию по переносу существующих файлов из всех старых папок.

### Задача 11. Обработка изображений
Файл: `J/service/ListingImageStorage.java`
- Учитывай EXIF Orientation: сейчас после перекодирования фото с телефона могут оказаться повёрнутыми.
- Уменьшай до 1600 px по большей стороне (аватары — до 512 px). Можно использовать Thumbnailator.
- Ограничь одновременную обработку `Semaphore(2)`: одно фото 20 Мп занимает около 80 МБ памяти, несколько параллельных загрузок могут исчерпать heap.

### Задача 12. Ошибки frontend
- `F/api.js`, `F/auth/AuthContext.jsx`: при 401 на запросе с токеном выполнять `signOut()` (сейчас забаненный пользователь остаётся «в системе»).
- `F/pages/ExplorePage.jsx`: добавить пагинацию — видны только первые 12 объявлений.
- `F/pages/CategoryDetailPage.jsx`: некорректный `?page=abc` приводить к 0.
- `F/components/AppLayout.jsx`: пункт Categories не подсвечивается на `/categories` — убрать особое условие в `className`.
- Убрать или реализовать неработающие элементы: «Forgot password?», «How it works» (нет якоря), выбор кампуса.
- Удалить неиспользуемый `F/pages/ModerationPage.jsx` (импортирует несуществующую иконку и шлёт DELETE без обязательного `reason`).
- Удалить неиспользуемый `ProfileService.getProfileById`.

---

## P2 — производительность и поддержка

### Задача 13. N+1 запросы и индексы
- `@EntityGraph` / `join fetch` для: `ListingRepository.search` (`owner`), списков владельца и модерации, `findVisibleListingsByUserId`, sent/received заявок (`listing`, `requester`), сообщений чата (`sender`). Для пагинации — только `ManyToOne` графы.
- Flyway-индексы: `listings(owner_id)`, `listings(created_at) where deleted_at is null`, `exchange_requests(listing_id, status)`, `exchange_requests(requester_id, created_at)`, `chat_messages(request_id, created_at)`, `followed_listings(listing_id)`.
- При росте данных: `pg_trgm` GIN-индексы по `lower(title)` и `lower(description)`.

### Задача 14. Лишний трафик
- Чат: `GET /api/requests/{id}/chat?afterId=N` возвращает только новые сообщения. В `ChatPage.jsx` не запускать новый запрос, пока не завершён предыдущий, и не опрашивать при `document.hidden`.
- Один эндпоинт `GET /api/listings/category-counts` вместо пяти запросов в `CategoriesPage.jsx`.
- Пагинация для `/api/admin/users`.

### Задача 15. Зависимости frontend
`npm audit` показывает уязвимости `react-router` (high). Обнови `react-router-dom` до исправленной версии 7.x (audit предлагает 7.18.8), проверь маршруты и сборку. `npm audit fix --force` не запускай без проверки diff.
