# Interview Prep App: project spec

Working name: `interview-prep`. Rename it whenever you like.

## 1. What it does

Paste a job description and your resume. The app works out which skills the job needs, which ones your resume doesn't show, and builds flashcards for them. It then quizzes you daily, brings back the cards you miss, and shows your progress toward each saved job.

**Who it's for:** students and new grads applying to several software jobs at once.

**Why it isn't just another flashcard app:** the cards come from a specific job and are ordered by your gaps. Skills shared by several jobs are studied once and count toward all of them.

### Main flow

1. Sign up and paste your resume text.
2. Paste a job description.
3. The app extracts skills and marks each one required or nice to have.
4. You fix any mistakes in the skill list. This step matters: the AI will get some wrong.
5. The app compares the skills to your resume and shows your gaps.
6. Cards are generated in the background, with visible progress.
7. You review due cards each day.
8. The job page shows your progress by skill.

### Not in version 1

- Scraping job sites or fetching job URLs (paste text only)
- Payments, social features, native mobile apps
- Voice or video mock interviews
- Microservices, Kubernetes, or a separate message broker

## 2. Stack

| Layer | Choice | Reason |
|---|---|---|
| Frontend | React, TypeScript, Vite, React Router, TanStack Query | Standard, and TanStack Query handles loading and polling |
| Backend | Java (current LTS, 21 or newer), Spring Boot (current stable), Maven | Matches entry-level backend postings |
| Database | PostgreSQL, Flyway migrations, Spring Data JPA | Real schema design with versioned changes |
| Background jobs | A PostgreSQL table plus a worker in the same app | Teaches queueing without another service to run |
| AI | A `CardGenerator`-style interface with swappable providers | Fake for tests, Ollama for free local work, hosted API in production |
| Tests | JUnit, Testcontainers, Vitest, React Testing Library, Playwright | Unit, integration, and one full browser flow |
| Delivery | Docker, GitHub Actions, one hosted service plus managed Postgres | A live link people can use |

In production, Spring Boot serves the built React files, so there is one deployment and one origin. In development, Vite proxies `/api` to Spring Boot.

## 3. Architecture

```text
Browser (React)
   |  /api, session cookie
   v
Spring Boot app
   |- Controllers: validate input, return DTOs
   |- Services: jobs, resume, gaps, reviews, readiness
   |- Worker: claims queued tasks, calls the AI, saves results
   |- AI interface --> Fake | Ollama | Hosted API
   v
PostgreSQL (app data + task queue)
```

Repository layout:

```text
interview-prep/
  SPEC.md
  CLAUDE.md
  README.md
  docker-compose.yml      local Postgres
  backend/                Spring Boot
  frontend/               React
  evals/                  labeled job descriptions and scoring script
  docs/decisions/         short notes on design choices
  .github/workflows/      CI
```

## 4. Data model

| Table | Key columns | Notes |
|---|---|---|
| `users` | id, email (unique), password_hash, created_at | |
| `resumes` | id, user_id (unique), content, updated_at | One per user, private |
| `job_postings` | id, user_id, title, company, description, status, created_at | status: PROCESSING, NEEDS_REVIEW, READY, FAILED |
| `skills` | id, canonical_name (unique), category, verified | Shared, for example "PostgreSQL". Names found by the AI start unverified and aren't listed publicly |
| `skill_aliases` | alias (unique), skill_id | "Postgres" and "psql" map to PostgreSQL |
| `job_skills` | job_id, skill_id, importance, evidence, on_resume | Unique on (job_id, skill_id); evidence is a short quote from the posting, or null if the user added the skill |
| `cards` | id, skill_id, owner_id (null = shared), question, answer, difficulty, status, generator_version | status: ACTIVE, FLAGGED, RETIRED. Cards for unverified skills are private to the user |
| `user_cards` | user_id, card_id, ease, interval_days, repetitions, due_at | Unique on (user_id, card_id) |
| `reviews` | id (made by the client), user_id, card_id, rating, reviewed_at | The client id stops double submits |
| `card_flags` | user_id, card_id, reason | Unique on (user_id, card_id) |
| `ai_usage` | user_id, used_on, kind, used | Counts AI work per user per day, for the daily limits |
| `tasks` | id, type, payload, idempotency_key (unique), status, attempts, run_after, locked_until, last_error | The background queue |

Index at least `user_cards(user_id, due_at)`, `tasks(status, run_after)`, and `job_postings(user_id)`.

**Privacy rule:** shared cards are generated from the skill name, category, and difficulty only. Resume text and job text must never go into a shared card.

## 5. API

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/signup`, `/login`, `/logout` | Accounts |
| GET | `/api/me` | Current user |
| PUT, GET, DELETE | `/api/resume` | Resume text |
| GET | `/api/skills` | List all known skills |
| POST | `/api/jobs` | Save a job; returns 202 and starts extraction |
| GET | `/api/jobs`, `/api/jobs/{id}` | List and detail, including status |
| DELETE | `/api/jobs/{id}` | Remove a job |
| POST | `/api/jobs/{id}/retry` | Try again to find skills or make cards, whichever failed |
| PUT | `/api/jobs/{id}/skills` | Confirm or correct skills; starts card generation |
| GET | `/api/jobs/{id}/readiness` | Progress by skill |
| GET | `/api/reviews/due` | Cards due now, optionally for one job |
| POST | `/api/reviews` | Submit a rating with a client-made id |
| POST | `/api/cards` | Write your own private card |
| POST | `/api/cards/{id}/flag` | Report a bad card |
| GET | `/api/health` | Tells the host the app is up |
| DELETE | `/api/me` | Delete the account and its private data |

Errors use one consistent JSON shape. Asking for another user's data returns 404.

## 6. The interesting parts

### 6.1 Background queue

AI calls are slow and fail sometimes, so they never run inside a web request.

- A worker claims a task with `SELECT ... FOR UPDATE SKIP LOCKED`, sets `locked_until`, and commits before calling the AI.
- Retry failures that might clear (timeouts, rate limits, 5xx) with exponential backoff and random jitter, up to 5 attempts. Then mark the task FAILED and show a retry button.
- A task whose lock expired can be claimed again, which covers a crash partway through.
- A task may therefore run twice. The unique `idempotency_key` and database constraints must make a second run harmless.

### 6.2 AI output is untrusted

- Ask for structured JSON and validate it against a schema.
- Reject empty, overlong, or duplicate cards.
- Every extracted skill needs an evidence quote that really appears in the job description. Drop the skill if it doesn't.
- Treat pasted text as data. A job description that says "ignore your instructions" must have no effect.
- Record tokens, latency, and model for every call. Never log resume text.
- Set a daily generation limit per user.

### 6.3 Reusing cards

Before generating, check whether the skill already has enough active shared cards at that difficulty. If so, reuse them. Track the reuse rate, because it is a real cost saving you can measure.

A card flagged by 2 different users is hidden from new decks until it's reviewed.

### 6.4 Gap analysis

1. Match resume text against skill names and aliases.
2. Ask the AI only about skills that didn't match, and require a quote from the resume as evidence.
3. The user can override any result.

Study order: required gaps, nice-to-have gaps, then skills already on the resume.

### 6.5 Review scheduling (SM-2)

Ratings map to a quality score `q`: Again = 2, Hard = 3, Good = 4, Easy = 5. New cards start with ease 2.5, repetitions 0, interval 0.

- If `q < 3`: repetitions = 0, interval = 1 day, ease unchanged. Show the card again this session.
- Otherwise:
  - interval = 1 day if repetitions is 0, 6 days if it is 1, else `round(interval * ease)`
  - repetitions increases by 1
  - ease = `max(1.3, ease + 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))`

Compute the interval with the old ease, then update ease. An extra same-session repeat is practice only and does not change the schedule. Keep this as a pure function that takes the current time as an argument, so it's easy to test.

### 6.6 Readiness

- A card is **learned** when its interval is at least 6 days.
- Skill progress = learned cards / active cards in that skill.
- Job readiness = weighted average of skill progress. Required skills weigh 2, nice-to-have skills weigh 1.
- A skill with no cards yet shows "not ready" and is listed separately, not silently skipped.

Label it "study progress." It does not predict whether someone will get the job.

## 7. Security and privacy

- Hash passwords with bcrypt or Argon2 through Spring Security.
- Use HttpOnly, Secure, SameSite session cookies, with CSRF protection on.
- Check ownership in every query for private data, and test it with two users.
- Limit input sizes and rate-limit login and generation.
- Keep secrets in environment variables. Commit `.env.example`, never `.env`.
- Tell users that pasted text is sent to an AI provider, and suggest removing their phone number and address.

## 8. Testing

- **Unit:** scheduling, readiness, alias matching, AI output validation.
- **Integration with real Postgres (Testcontainers):** ownership, two workers competing for one task, crash recovery, duplicate review submits.
- **Frontend:** job form, skill editor, review session, loading and error states.
- **End to end:** sign up, paste a job, confirm skills, review a card. Uses the fake AI.
- CI never calls a paid AI service.

**AI quality check:** collect 30 public job descriptions and label their skills by hand. Use 10 while improving prompts and hold out 20 for the final score. Report precision and recall for skill extraction. Also hand-check 100 generated cards for correctness.

## 9. Milestones

Do one at a time. Each ends with passing tests, a commit, and an updated results log.

| # | Build | Done when |
|---|---|---|
| 0 | Repo, Spring Boot, React, Postgres, CI | One page shows data from the database, and CI passes |
| 1 | Sign up, log in, log out | A second user can't see the first user's data |
| 2 | Save, list, view, and delete jobs and a resume | Works in the browser with validation errors shown |
| 3 | Task queue and skill extraction, fake AI first, then Ollama | Killing the app mid-task loses nothing and duplicates nothing |
| 4 | Skill editor, card generation, basic review screen | Paste a job, get cards, review them |
| 5 | **Deploy** with a hosted AI provider and daily usage limits | 5 classmates can use the live link |
| 6 | SM-2 scheduling and due cards | Scheduling tests pass and missed cards return |
| 7 | Resume gap analysis and readiness page | Progress updates after a review |
| 8 | Card reuse, flags, AI quality check | Precision, recall, and reuse rate are in the log |
| 9 | Changes based on user feedback, load test, README, demo video | At least one feature changed because of feedback |

**Stop-early line:** after milestone 5 you have a live full-stack project worth putting on a resume. After milestone 7 you have the full version of the idea.

## 10. User feedback

At milestone 5, ask 5 people to try it with a real job they want. Watch without helping. Write down where they got stuck, what they expected, and whether the cards were useful. Pick the top problem, fix it, and measure again.

## 11. Results log

Only measured numbers go here, and only numbers from here go on the resume.

| Metric | Result | Date | How it was measured |
|---|---|---|---|
| People who used it with a real job | | | |
| Cards reviewed | | | |
| Skill extraction precision / recall (20 held-out jobs) | | | |
| Cards correct out of 100 hand-checked | | | |
| Card reuse rate | | | |
| AI cost per job | | | |
| p95 response time for due cards, with load and data size | | | |
| Duplicates after crash and retry tests | 0 duplicated and 0 lost, out of 30 jobs | 2026-12-28 | `scripts/crash_test.py`: killed the local app with `kill -9` 12 times while it processed 30 jobs. 11 kills hit a running task. Fake AI, one worker |
| Change made from feedback, before / after | | | |

## 12. Resume template

Leave a line off until you can fill it in.

- Built and deployed a full-stack interview prep app (React, TypeScript, Spring Boot, PostgreSQL) that turns job descriptions into personalized study plans, used by [N] students.
- Designed a PostgreSQL-backed task queue with retries and crash recovery, with [N] duplicate results across [N] failure tests.
- Reached [X]% precision and [Y]% recall on skill extraction across 20 held-out job descriptions, and cut AI calls by [Z]% by reusing cards across jobs.
- Redesigned [feature] after testing with [N] users, improving [measure] from [A] to [B].

## 13. Be ready to explain

- Why Postgres for the queue instead of Redis or RabbitMQ? When would you switch?
- What happens if the app crashes right after the AI responds but before saving?
- Why session cookies instead of JWTs?
- How do you know the AI's skills and cards are right?
- What would break first with 10,000 users?
