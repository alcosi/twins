# AGENTS.md

This file provides guidance to coding agents — Claude Code and any other tool that reads `AGENTS.md` —
when working with code in this repository.

## Project Overview

Twins is a Spring Boot 3.5 application (Java 21, PostgreSQL, Undertow) — a multi-tenant entity
management system with domain isolation, a featurer-based extension system, and REST/gRPC/GraphQL APIs.

**Project knowledge index: [docs/README.md](docs/README.md)** — architecture, build & test commands,
golden rules, and a task → document routing table for every convention doc in `docs/`.
Consult it before code tasks; read only the docs matching the task.

## Rules
- Always use Context7 MCP when I need library/API documentation, code generation, setup or configuration steps without me having to explicitly ask.
- Используй русский язык для общения.
- Используй английский язык для документации, комментариев к коду и т.д.
- Всегда сразу же запускай команду git add <filename> для созданного файла.
- Никогда не делай git commit и push.
- Разработка ведется на ОС Windows 11.
- При проведении code review PR при помощи expert-panel skill, сохраняй результат в файл <JIRA-KEY>-review.md в каталоге ai/review в корне проекта.
- При проработке новых фичей при помощи expert-panel skill, сохраняй результат в файл <JIRA-KEY>-plan.md в каталоге ai/plans в корне проекта. Хандофф — <JIRA-KEY>-handoff.md в каталоге ai/handoff.
- Имена документов в ai/plans, ai/review, ai/handoff обязательны (например TWINS-977-review.md); повторный документ того же тикета — с номером (TWINS-840-review-2.md). Их проверяет ./gradlew checkDocLinks; в `build` эта задача не входит. После создания файла добавь строку для него в ai/README.md.
- После окончания работы над веткой (мерж) перенеси её документы в ai/archive, а их строки — в ai/archive/README.md. Удалять документы нельзя, кроме устаревшей версии того же документа.
- В ai/archive не заходи без необходимости — только чтобы понять причину старых правок. Начинай со строки в ai/archive/README.md; открывай сам документ, только если строки мало.
- Новые Flyway-миграции складывай в core/src/main/resources/db/migration_backlog — пользователь переносит их вручную при сборке версии.

## CREDENTIALS
Креды не хранятся в репозитории. Каждый разработчик держит их в своём локальном файле credentials.local.md
(он в .gitignore; шаблон — credentials.example.md): базы данных, dev-API, токены и т.п.
Когда нужны доступы — прочитай этот файл. Если файла нет — спроси пользователя, не угадывай креды.
- Shared dev db — только чтение: никогда самостоятельно ничего там не изменять.
