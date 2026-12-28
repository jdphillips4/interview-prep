# 3. Use Postgres as the task queue

**Date:** 2026-12-28
**Status:** accepted

## Context

AI calls take from seconds to minutes and sometimes fail, so they run in the background. Something has to remember the waiting work. Common choices are a message broker such as RabbitMQ, Redis with a queue library, or a table in the database we already have.

## Decision

Use a `tasks` table in Postgres and a worker inside the same app. Workers claim rows with `FOR UPDATE SKIP LOCKED`.

## Why

- **The job and its task are saved together.** One transaction covers both. With a separate broker, a crash between the two saves could lose the task.
- **Results and "done" are saved together too,** so a crash can't save one without the other.
- **Nothing extra to run, pay for, or monitor.** The queue can be inspected with plain SQL.

## Costs

- Workers ask the database for work every second, even when there's none.
- We wrote the locking, retries and crash recovery ourselves, so we have to test them.
- Every task adds writes to the main database.

## When we would switch

If the queue's load started slowing down the app's own queries, if separate services needed to receive the same messages, or if work had to start within milliseconds.
