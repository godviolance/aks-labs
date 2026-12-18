# ПР4. JMS

Сервис ПР3 сохраняет изменение каталога и событие в `catalog_outbox`
в одной транзакции PostgreSQL. Планировщик отправляет один `TextMessage`
с JSON в тему JMS `catalog.changes`, затем удаляет запись из outbox.

Artemis доставляет событие по двум независимым долговременным подпискам.

| Подписка | Что делает обработчик |
|---|---|
| `audit` | Записывает операцию, тип сущности, ID и значения полей в `catalog_audit` |
| `notifications` | Отправляет письмо только при удалении курса |

![Тестовое письмо об удалении курса](../docs/images/lab-04.png)

Оба обработчика проверяют сообщение. ID события защищает журнал от дублей.
Если приложение упадёт сразу после отправки письма, возможен повтор.

## Запуск

Нужны JDK 25 и пустая БД `catalog_jms`. Команды для PowerShell из корня проекта.

```powershell
psql -W -h 127.0.0.1 -p 15432 -U catalog -d catalog_jms -v ON_ERROR_STOP=1 -f lab-02/sql/catalog.sql
psql -W -h 127.0.0.1 -p 15432 -U catalog -d catalog_jms -v ON_ERROR_STOP=1 -f lab-04/sql/messaging.sql
docker run -d --name aks-lab04-mailpit -p 127.0.0.1:18025:8025 -p 127.0.0.1:11025:1025 axllent/mailpit:v1.28.4
.\lab-04\gradlew.bat -p lab-04 clean build
$env:CATALOG_DB_PASSWORD = Read-Host 'Пароль PostgreSQL' -MaskInput
java '-Djava.net.preferIPv4Stack=true' -jar lab-04/build/libs/catalog-jms.jar
```

[Каталог](http://127.0.0.1:8083/catalog/) · [Mailpit](http://127.0.0.1:18025/).
Получатели задаются через `CATALOG_MAIL_RECIPIENTS`, SMTP через
`CATALOG_SMTP_HOST` и `CATALOG_SMTP_PORT`. По умолчанию используется
локальный тестовый почтовый ящик.

## Проверка

Тест создаёт, меняет и удаляет курс и занятие. Он проверяет шесть записей
журнала и одно письмо в Mailpit. ID удаления курса в журнале и письме совпадают.

```powershell
.\lab-04\gradlew.bat -p lab-04 test "-PcatalogUrl=http://127.0.0.1:8083/catalog/" "-PmailpitUrl=http://127.0.0.1:18025/"
```
