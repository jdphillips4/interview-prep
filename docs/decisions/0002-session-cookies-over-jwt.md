# 2. Log in with session cookies, not JWTs

**Date:** 2026-12-28
**Status:** accepted

## Context

After login, the browser has to prove who it is on every request. Two common choices are a session cookie, where the server remembers the login, and a JWT (JSON Web Token), where the browser holds a signed token with the user's details inside.

## Decision

Use Spring Security sessions with an HttpOnly, SameSite cookie, and CSRF protection.

## Why

- **Logging out works.** The server deletes the session, and the cookie is useless from then on. A JWT stays valid until it expires, unless the server keeps a list of cancelled tokens, which brings back the server-side state JWTs are meant to avoid.
- **Scripts can't steal it.** JavaScript can't read an HttpOnly cookie. JWTs are often kept in `localStorage`, where any injected script can read them.
- **We don't need what JWTs are good at.** They help when many separate services must check a login without a shared store. We have one app on one origin.

## Costs

- Browsers send cookies automatically, so we need CSRF protection.
- Sessions live in the server's memory. A restart logs everyone out, and running two servers would need a shared session store.
