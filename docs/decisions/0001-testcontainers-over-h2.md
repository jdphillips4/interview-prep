# 1. Test against real Postgres, not H2

**Date:** 2026-12-27
**Status:** accepted

## Context

Backend tests need a database. A common choice in Spring projects is H2, an in-memory database that needs no Docker. The app itself runs on Postgres.

## Decision

Backend tests use Testcontainers to start a temporary Postgres, with the same version as `docker-compose.yml`.

## Why

- The background queue will use `SELECT ... FOR UPDATE SKIP LOCKED`. We need to test how Postgres itself behaves when two workers compete for one task.
- Tests run the same Flyway migrations as the real app, so a broken migration fails a test first.
- With H2, a test could pass on behavior that Postgres doesn't share.

## Costs

- Docker must be running to run the backend tests.
- Tests take longer to start, because a container has to start first.
- The Postgres version is written in two places, `docker-compose.yml` and `TestcontainersConfiguration.java`, and they must be changed together.
