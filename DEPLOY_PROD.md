# Деплой jasper на боевой — обновление водяного знака (ФИО • IP • время)

Версия образа: **`jasper:base-5`**
Что нового: водяной знак рисуется через `WatermarkUtil` (java.awt, без интернета), три строки — ФИО • IP и время снизу по центру. Время может приходить с бэка (поле `user_time`), иначе jasper генерит сам (зона Asia/Almaty).

---

## 0. Что нужно под рукой

- Файл образа `jasper-base-5.tar.gz` (~190 МБ) — скачан на сервер (из Telegram).
- Доступ к серверу с Docker и к папке, где лежит `docker-compose.yaml` (рядом `minio-sync`, `jasper-app`, `nginx`).
- Доступ к MinIO (веб-консоль или `mc`), бакет `jasper-templates`, папка `reports/report/`.
- 8 новых `.jrxml` (с полем `user_time`). Взять из git-ветки `jasper-universal` после коммита, либо выгрузить из образа (см. п.4, вариант Б).

> ⚠️ **Порядок важен:** сначала образ (п.1–3), потом шаблоны в MinIO (п.4). Старые шаблоны зовут метод с 2 аргументами, новый образ — с 3. Если перепутать порядок, при скачивании отчёта будет **500**.

---

## 1. Загрузить образ

В папке, куда скачан файл:

```bash
docker load -i jasper-base-5.tar.gz
```

docker сам распакует gzip. Проверить, что образ появился:

```bash
docker images | grep jasper
```

Должны быть `jasper   base-4` (старый) и `jasper   base-5` (новый).

---

## 2. Переключить тег в docker-compose.yaml

В `docker-compose.yaml`, сервис `jasper-app`:

```yaml
  jasper-app:
    image: jasper:base-5     # было jasper:base-4
```

---

## 3. Пересоздать только jasper

```bash
docker compose up -d jasper-app
```

`minio-sync` и `nginx` не трогаем. Проверить, что контейнер поднялся:

```bash
docker compose ps
docker logs --tail 50 jasper
```

---

## 4. Обновить шаблоны в MinIO

jasper на бою читает `.jrxml` НЕ из образа, а из MinIO (том `report-templates`, через `minio-sync`). Поэтому обязательно обновить 8 файлов в бакете `jasper-templates`, папка `reports/report/`:

```
total_full.jrxml
total_partial.jrxml
total_local.jrxml
total_onb_full.jrxml
total_primary.jrxml
rel_full.jrxml
rel_partial.jrxml
rel_primary.jrxml
```

**Вариант А — веб-консоль MinIO:** зайти в бакет `jasper-templates` → `reports/report/` → загрузить (Upload) новые файлы с заменой.

**Вариант Б — через `mc` (если настроен):**
```bash
mc cp total_full.jrxml       minio/jasper-templates/reports/report/
mc cp total_partial.jrxml    minio/jasper-templates/reports/report/
mc cp total_local.jrxml      minio/jasper-templates/reports/report/
mc cp total_onb_full.jrxml   minio/jasper-templates/reports/report/
mc cp total_primary.jrxml    minio/jasper-templates/reports/report/
mc cp rel_full.jrxml         minio/jasper-templates/reports/report/
mc cp rel_partial.jrxml      minio/jasper-templates/reports/report/
mc cp rel_primary.jrxml      minio/jasper-templates/reports/report/
```

`minio-sync` зеркалит изменения автоматически (`--watch`), jasper перечитывает шаблон на каждом запросе — **перезапуск jasper после этого НЕ нужен**.

> Откуда взять новые `.jrxml`, если нет под рукой: распаковать из образа —
> ```bash
> id=$(docker create jasper:base-5)
> docker cp $id:/app.jar ./app.jar && docker rm $id
> # внутри app.jar: BOOT-INF/classes/reports/report/*.jrxml
> ```
> Проще — взять из git-ветки `jasper-universal`.

---

## 5. Проверка

1. Скачать любой тотал-отчёт через рабочий интерфейс.
2. На страницах должен быть диагональный водяной знак: **ФИО • IP** и снизу по центру **время (ЧЧ:ММ:СС)**.
3. Если 500 — почти всегда это рассинхрон образа и шаблонов в MinIO: проверить, что в MinIO лежат НОВЫЕ `.jrxml` (внутри должно быть `$F{user_time}` и вызов `create(... , 555, 760)` с тремя значениями до размеров).

---

## 6. Откат (если что-то пошло не так)

1. В `docker-compose.yaml` вернуть `image: jasper:base-4`.
2. `docker compose up -d jasper-app`.
3. Вернуть в MinIO прежние `.jrxml` (из предыдущей версии).

---

## 7. Бэк (sts-candidate-service) — отдельно

Чтобы время бралось из бэка (момент запроса), нужно задеплоить и бэк: в `report/total/service.py` добавлено поле `user_time` в watermark. Это отдельный репозиторий и обычный ваш передеплой Python-сервиса.

- Порядок с jasper **не критичен**: если бэк ещё не обновлён, jasper подставит своё время (фолбэк), отчёт не ломается.
