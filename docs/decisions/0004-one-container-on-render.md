# 4. Deploy one container on Render

**Date:** 2026-12-28
**Status:** accepted

## Context

The app needs to be online for a few users, cheaply, and by one person. It needs a Java server that is always on, because the background worker runs inside it, and a Postgres database.

## Decision

Build one Docker image that holds Spring Boot and the React files. Run it on Render with Render's managed Postgres, described in `render.yaml`.

## Why

- **One thing to deploy.** The API and the pages always have matching versions, and they share one origin, so there is no CORS setup.
- **Not tied to Render.** Any host that runs Docker images and has Postgres would work.
- **Predictable price.** A fixed monthly price for each part, instead of paying by usage.
- **Managed database.** Render looks after the Postgres server.

## Costs

- The page files come from our server instead of a CDN, so visitors far away wait longer.
- One small server is a single point of failure, and a deploy logs everyone out.
- The worker shares memory and CPU with the web requests.

## When we would switch

If the worker slowed down the pages, we would run the same image twice: one for web requests and one for tasks. With more than one web server, sessions and rate limits would have to move from memory to the database first.
