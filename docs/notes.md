# Project notes

A plain-language reference for how this project works and why. Updated at each step. `SPEC.md` says what we plan to build; this file explains what exists.

## The project in one minute

Paste a job description and your resume. The app finds the skills the job needs, shows which ones your resume is missing, and builds flashcards to study them.

**Built so far:** accounts, saved jobs and resumes, finding and correcting the skills in each job, making flashcards for them, and reviewing the cards.

```text
Browser -> Vite dev server (5173) -> Spring Boot (8080) -> Postgres in Docker (5433)
```

| Folder or file | What it is |
|---|---|
| `docker-compose.yml` | The local database |
| `backend/` | Spring Boot API, in Java |
| `backend/src/main/resources/db/migration/` | Database changes, in order |
| `frontend/` | React app, in TypeScript |

## Database and Docker

- **Image and container:** an image is a packaged program, such as `postgres:18.7`. A container is a running copy of it.
- **Volume:** storage that lives outside the container. Containers are disposable, so the database files go in a named volume and survive when the container is removed.
- **Port 5433:** the Mac already has its own Postgres on 5432, so the project's database uses 5433.
- **Health check:** a container can be "running" before Postgres accepts connections. The health check lets `docker compose up -d --wait` wait until it's ready.
- **Database constraint:** a rule the database enforces itself. Two requests could both check that "Java" doesn't exist, then both insert it. The unique constraint on `canonical_name` stops the second one, whatever the Java code does.

## Flyway migrations

- **Migration:** a numbered SQL file that changes the database, such as `V1__create_skills.sql`. On startup, Flyway runs the new ones in order.
- **Why we never edit an old one:** Flyway records a checksum of each migration it runs. If the file changes later, the checksum doesn't match and the app refuses to start. To change a table, add a new migration.
- **`ddl-auto=validate`:** Flyway changes the tables. Hibernate only checks that our Java classes match them.

## Spring Boot

How `GET /api/skills` works:

```text
SkillController -> SkillService -> SkillRepository -> Postgres
                        |
                        '-> turns each Skill (entity) into a SkillResponse (DTO)
```

- **Controller:** maps a URL to a Java method. Kept thin, so it only calls the service.
- **Service:** where business logic goes.
- **Repository:** an interface we write without any code behind it. Spring Data builds the query from the method name: `findAllByOrderByCanonicalNameAsc` means "all skills, sorted by name, ascending".
- **Entity:** a Java class matched to a table. One `Skill` object is one row in `skills`.
- **DTO (data transfer object):** the shape of the JSON we send. The entity follows the database and the DTO follows the API, so either can change without breaking the other. It also prevents leaks: a password hash can't reach the browser unless someone adds it to a DTO.
- **Dependency injection:** `SkillService` doesn't create its own repository. It asks for one in its constructor, and Spring creates it and passes it in. In a test, we can pass in a fake.
- **`@SpringBootApplication`:** tells Spring to scan our package for classes and configure what it finds. The web dependency is why a Tomcat server starts.
- **`open-in-view=false`:** closes the database session when the service finishes, so controllers can't trigger hidden queries.

## Accounts and security

What happens when you log in:

```text
POST /api/auth/login
  -> Spring Security filters   is the CSRF token right?
  -> AuthController            is the input valid?
  -> AuthService               too many attempts? right password?
  -> LoginSessions             new session id, remember the user
  <- Set-Cookie: JSESSIONID    the browser sends this from now on
```

- **Authentication and authorization:** authentication is who you are (login). Authorization is what you're allowed to do (you may only see your own data).
- **Filter chain:** checks that every request passes through before it reaches a controller. `SecurityConfig` sets it up. Every `/api` address needs login unless it's listed as public, so forgetting to protect a new endpoint fails safe.
- **Session cookie:** after login, the server remembers you in memory under a random id and puts that id in the `JSESSIONID` cookie. The browser sends it with every request.
  - `HttpOnly`: JavaScript can't read it, so an injected script can't steal it.
  - `SameSite=Lax`: other websites can't send it along with a POST.
  - `Secure`: only sent over HTTPS. Off for localhost, and must be on in production.
- **CSRF (cross-site request forgery):** another website makes your browser send a request to our app, and your cookie goes with it. To stop this, the server puts a random token in a second cookie, `XSRF-TOKEN`. Our React code copies it into a header. Another website can't read our cookies, so it can't produce the header.
- **Password hashing:** we store a one-way bcrypt hash, never the password. bcrypt is slow on purpose, which makes guessing from a stolen database expensive. It also adds a random salt, so two people with the same password get different hashes.
- **bcrypt's 72-byte limit:** it can't use anything past 72 bytes, so we reject longer passwords. Accented letters and emoji take more than one byte.
- **Session fixation:** an attacker gets you to use a session id they already know, then waits for you to log in. We change the id at login, so the old one is worthless.
- **Same error for a wrong password and an unknown email:** otherwise the login page would reveal who has an account. Spring also does the hashing work for unknown emails, so timing doesn't reveal it either.
- **Rate limiting:** 5 login attempts per account and address every 15 minutes, and 50 signups and logins per address. Attempts are counted before checking the password, so sending many at once doesn't get past the limit.
- **Principal:** Spring's word for the logged-in user. `@AuthenticationPrincipal CurrentUser user` hands it to a controller. It comes from the session, never from the request, so nobody can ask to be someone else.
- **Bean validation:** rules such as `@Email` and `@Size` on a request record. `@Valid` makes Spring check them before our method runs.
- **`@RestControllerAdvice`:** one class that turns exceptions into responses. Ours makes every error the same JSON shape: `code`, `message` and `fields`.
- **Injecting a `Clock`:** code asks a `Clock` for the time instead of calling `Instant.now()`. Tests pass in a fake one and jump forward 15 minutes instantly.

## Private data

- **Ownership check:** every query for jobs and resumes includes the user's id: `findByIdAndUserId`. The id comes from the session. `JobRepository` extends the empty `Repository` type instead of `JpaRepository`, so a `findById` that skips the check doesn't exist.
- **404, not 403, for other people's data:** 403 means "it exists, but you can't have it", which already gives something away. 404 looks the same as a job that was never there.
- **IDOR (insecure direct object reference):** the name for the bug this prevents, where changing the number in `/api/jobs/7` shows you someone else's job. The two-user tests check for it.
- **Foreign key with `ON DELETE CASCADE`:** a foreign key makes `user_id` point to a real user. Cascade means deleting the user also deletes their jobs and resume, so no code can forget to.
- **Sessions of deleted accounts:** if you delete your account on a laptop, your phone may still be logged in. `DeletedAccountFilter` checks on each request that the account still exists. It costs one quick query.
- **Upsert:** "insert, or update if it's already there" in one statement (`INSERT ... ON CONFLICT DO UPDATE`). With separate steps, two saves at once could both see no resume and both try to insert.
- **Transaction (`@Transactional`):** a group of database steps that all succeed or all get undone.
- **Projection:** loading only the columns you need. The job list skips the descriptions, which can be long.
- **Size limits:** `RequestSizeFilter` refuses anything over 256 KB before reading it. After that, validation limits the text to 20,000 characters.
- **Keeping private text out of the logs:** Postgres errors can quote the whole failed row, so we turned that off. Request records hide their contents in `toString()`. A test covers the Postgres part.
- **XSS (cross-site scripting):** a pasted job description could contain a `<script>`. React shows text as text, so it never runs.

## Background tasks

What happens when you save a job:

```text
POST /api/jobs
  -> one transaction: save the job (PROCESSING) and add a task     -> 202 Accepted

Worker, every second
  -> transaction 1: claim a task, set locked_until
  -> no transaction: ask the AI (seconds to minutes), check the answer
  -> transaction 2: mark the task done and save the skills (NEEDS_REVIEW)

Browser: asks for the job every 2 seconds until it's no longer PROCESSING
```

- **Why a queue:** an AI call is slow and sometimes fails. Doing it inside the web request would leave the user waiting, and closing the tab or restarting the app would lose the work.
- **202 Accepted:** the HTTP status for "saved, and we're working on it".
- **Transactional enqueue:** the job and its task are saved in one transaction. With a separate queue service, the app could crash between saving the job and sending the message, leaving a job that never gets processed.
- **`FOR UPDATE SKIP LOCKED`:** `FOR UPDATE` locks the row a worker picks. `SKIP LOCKED` makes other workers pass over locked rows and take the next one. Without it they would wait in line for the same row.
- **Lock duration (`locked_until`):** a claim lasts 5 minutes. If the app dies, the time runs out and the task can be claimed again. It must be longer than the longest AI call, and the app refuses to start if it isn't.
- **Why no transaction during the AI call:** an open transaction holds a database connection. Ten slow AI calls would use up all ten connections, and the whole app would stop. `Propagation.NEVER` makes Spring throw an error if we ever get this wrong.
- **At-least-once:** a task can run twice, for example if the app dies after the AI answers but before saving. We don't try to prevent that. We make a second run harmless.
- **Idempotent:** doing it twice has the same effect as doing it once. Three things give us that: a unique key per task, saving results in the same transaction that marks the task done, and a primary key that allows each skill once per job.
- **Stale worker:** a worker so slow that another took over its task. Finishing requires the exact `locked_until` value it was given. The new claim changed that value, so the late result is dropped. The general name is a fencing token.
- **Exponential backoff with jitter:** wait about 5, 10, 20, then 40 seconds between attempts. Doubling gives a struggling service time to recover. The random part (jitter) stops tasks that failed together from all retrying at the same moment.
- **Retry or give up:** timeouts, rate limits and server errors may clear up, so we retry up to 5 attempts. An error like 400 means our request is wrong, so we fail right away and show a retry button.

## Using an AI safely

- **Provider interface:** the app only knows `AiProvider`. `FakeAiProvider` matches keywords for tests, and `OllamaAiProvider` runs a real model. `ClaudeAiProvider` uses Anthropic's hosted model and costs money. `@ConditionalOnProperty` picks one from a setting.
- **Structured output:** we send a JSON schema, and the model can only write JSON that fits it. The shape is guaranteed, but the content can still be wrong.
- **Evidence check:** the AI must quote the posting for every skill. `SkillExtractor` looks for the quote in the posting, as whole words, and drops the skill if it isn't there. This catches made-up skills.
- **Prompt injection:** text in a posting that tries to give the AI orders, such as "ignore your instructions". We mark the posting as data, but no prompt is a guarantee. The real protection is that the AI can't do anything except suggest skills, and every suggestion is checked.
- **Skill names and aliases:** "postgres", "psql" and "PostgreSQL" all lead to one skill through the `skill_aliases` table. Case is ignored.
- **Verified skills:** the AI can add names we don't have, and those come from someone's private posting. They stay `verified = false` and aren't shown in the public skill list, because a posting could name a secret project.
- **Tokens and context:** a token is a piece of text, about 4 letters in English. The context is how many tokens the model can hold at once. A bigger context uses more memory, so we ask for only what each posting needs.

## Making and sharing cards

What happens when you confirm a job's skills:

```text
PUT /api/jobs/7/skills
  -> one transaction: save the list, mark the job READY,
     add a task for each skill without cards, copy existing cards into your deck

Worker, one task per skill
  -> ask the AI for 5 cards, check them
  -> one transaction: save the cards, add them to the deck of everyone waiting, mark the task done

Browser: asks for the job every 2 seconds while any skill is still "Making cards…"
```

- **Card and deck:** `cards` holds each question once. `user_cards` is your deck: one row per card you study, with your own progress. Many users can share a card without copying it.
- **What the AI is told:** only the skill's name, category and difficulty. `generateCards` takes a `CardTopic` with just those three fields, so there is no way to pass in job or resume text by accident.
- **Shared or private (`owner_id`):** null means everyone can get the card. A verified skill, such as Java, gets shared cards. An unverified name may come from someone's private posting, so its cards belong only to that user.
- **Checking the cards:** `CardGenerator` drops cards that are empty, too long, or repeat a question. With fewer than 3 good ones, the task fails and tries again. These checks can't tell whether an answer is true.
- **One task for many users:** the idempotency key for shared cards has no user in it, such as `generate_cards:skill:12`. Two people who confirm Java at the same time share one task and one AI call.
- **Race condition:** a bug that depends on timing. Suppose the worker is saving the Java cards just as you confirm Java. You could look before its cards are saved, while it looks before your job is saved, and you'd get no cards.
- **How we close that gap:** `DeckService.addSkills` adds the task before it looks for cards. That locks the task's row, and the worker needs the same row to finish. So one waits for the other, and the second always sees what the first did. A test checks that the worker really waits, and it fails if the locking is removed.
- **Deadlock:** two transactions that each wait for a row the other has locked. We always lock skills in id order, so that can't happen here.
- **`PUT` replaces:** the browser sends the full skill list, not the changes. Sending it twice gives the same result.

## React and the frontend




- **Component:** a function that returns what to show on screen. `App` is our first one. The HTML-like syntax is called JSX.
- **Props:** the inputs a parent passes to a component, like arguments to a function.
- **Hook:** a function starting with `use` that gives a component abilities such as remembering data. Hooks must run in the same order every time, so call them at the top of the component, never inside an `if`.
- **Re-render:** when a component's data changes, React calls the function again and updates the parts of the page that differ. `SkillsPage` first returns the loading message, then runs again and returns the list.
- **`key`:** in a list, tells React which item is which between renders. We use the skill's `id`.
- **TanStack Query (`useQuery`):** loads server data and tracks whether it's loading, failed or ready, so we don't manage that by hand. `queryKey` names the data in the cache and `queryFn` fetches it.
- **`QueryClientProvider`:** wraps the app in `main.tsx` and shares one cache with every component inside it.
- **Mutation (`useMutation`):** TanStack Query's tool for requests that change something, such as logging in. It tracks whether the request is running or failed.
- **State (`useState`):** a value a component remembers between renders. Calling its setter renders the component again. In `AuthForm`, the email and password inputs show what's in state, and typing updates the state. That's called a controlled input.
- **Reusable components:** `TextField` and `ConfirmButton` are used on several pages, so labels, errors and "are you sure?" work the same everywhere.
- **Conditional rendering:** a component returns different JSX depending on its data. `ConfirmButton` shows one button, or a question with two, depending on its `asking` state.
- **Derived value:** something worked out during rendering instead of stored. On the resume page, the text box shows `draft ?? resume?.content ?? ''`: your unsaved edit if there is one, otherwise the saved resume, otherwise nothing. Storing a second copy would mean keeping both in step.
- **Polling (`refetchInterval`):** asking the server again on a timer. The job page checks every 2 seconds while the job is processing, then stops.
- **Invalidating a query:** marks cached data as out of date so it loads again. After adding a job, we invalidate the job list.
- **Editing a copy:** `SkillEditor` copies the job's skills into its own state. You can change your mind freely, and nothing is saved until you confirm.
- **New arrays instead of changes:** `setSkills([...skills, added])` makes a new array. React compares old and new to decide whether to render, so changing the old array in place could show nothing.
- **`mutation.mutate` and `isPending`:** `useMutation` sends a change and keeps track of it, so the page can show "Saving…" or an error without extra state.
- **Search parameter:** the part of the address after `?`. `/review?jobId=7` reviews one job, and `useSearchParams()` reads it. The link can be bookmarked.
- **`staleTime: Infinity` on the review page:** normally TanStack Query may reload data when you come back to the tab. In a session that would swap the cards while you're studying.
- **URL parameter:** in the route `/jobs/:jobId`, `useParams()` gives the component the `jobId` from the address.
- **React Router:** shows a different component for each URL without reloading the page.
- **`RequireLogin` and `Outlet`:** `RequireLogin` wraps the private pages. `Outlet` marks where the page goes. This only decides what to show. The real protection is on the server, because anyone can change code running in their own browser.
- **Who is logged in:** stored in one place, the `['me']` entry in the query cache. Logging in fills it, logging out sets it to `null`, and the pages react to it. If any request finds the session has ended, `queryClient.ts` sets it to `null` too.
- **Clearing the cache at logout:** otherwise the next person to log in on that computer could briefly see the last person's data.
- **`response.ok`:** `fetch` only fails by itself on network problems. A 500 still counts as a response, so `fetchSkills` checks for it and throws an error.
- **Vite:** runs the frontend in development, updates the browser when a file is saved, and builds the final files for production.
- **Proxy:** in development, React is on port 5173 and Spring Boot is on 8080. Vite passes any `/api` request on to Spring Boot, so the browser only sees one address.
- **Origin and CORS:** an origin is the protocol, host and port together. Browsers limit requests between different origins, and CORS is how a server allows them. With the proxy everything shares one origin, so we don't need CORS.
- **TypeScript strict mode:** turns on the stricter type checks. For example, we must handle a value that could be `null` before using it.

## The review card, in detail

`ReviewCard.tsx` shows one flashcard. `ReviewPage.tsx` runs the session: it loads up to 20 cards and decides which one is showing.

### Who is in charge of what

| Component | Remembers | Job |
|---|---|---|
| `ReviewSession` (in `ReviewPage`) | `position`: which card we're on | Load cards, save ratings, move to the next card |
| `ReviewCard` | `isRevealed`, `reviewId` | Show the question, then the answer and rating buttons |

The parent passes `card`, `onRate` and `isSaving` down as props. The card reports a rating by calling `onRate`. It doesn't know about the server or the other cards, so it's easy to understand and test. This is called "data down, events up".

### Step by step

1. `ReviewSession` renders `<ReviewCard key={card.cardId} card={card} … />`.
2. React creates the card's state: `isRevealed` is `false`, and `reviewId` is a new random id.
3. The question shows with a "Show answer" button. The answer isn't on the page at all yet.
4. Clicking the button calls `setIsRevealed(true)`. React renders again, now with the answer and four ratings.
5. Clicking a rating calls `onRate({ id, cardId, rating })`. The parent sends it to the server.
6. While it saves, `isSaving` is `true` and the ratings are disabled.
7. When it's saved, `position` goes up by one. The next card has a different `key`, so React throws the old component away and starts at step 1.

### Worked example

Three cards, with ids 11, 12 and 13:

| What happens | `position` | Card's `key` | `isRevealed` | `reviewId` | Sent to the server |
|---|---|---|---|---|---|
| Page loads | 0 | 11 | false | `a1…` | |
| Show answer | 0 | 11 | true | `a1…` | |
| Click Good | 0 | 11 | true | `a1…` | `{id: a1…, cardId: 11, rating: GOOD}` |
| It's saved | 1 | 12 | false | `b2…` | |
| Show answer, click Hard | 1 | 12 | true | `b2…` | `{id: b2…, cardId: 12, rating: HARD}` |
| The server fails | 1 | 12 | true | `b2…` | |
| Click Hard again | 1 | 12 | true | `b2…` | The same id again, so it can't be saved twice |
| It's saved | 2 | 13 | false | `c3…` | |

### Why it's built this way

- **`key` resets the card.** Without it, React would reuse the component for the next card and keep `isRevealed = true`, so you'd see the next answer straight away. Resetting it by hand in an effect would show the wrong answer for a moment first.
- **The id lives in state.** `useState(() => crypto.randomUUID())` runs that function only when the card first appears. A plain `const id = crypto.randomUUID()` would make a new id on every render, and a retry would then count as a second review.
- **The parent says where to go, not "one further".** It calls `setPosition(next)` with a fixed number. If a double click finishes twice, both say "go to card 2". Adding one twice would skip a card.
- **The database has the last word.** The primary key of `reviews` is `(user_id, id)`, and the insert says `ON CONFLICT DO NOTHING`. Disabling the buttons is only for looks, because a second click can land before React renders again.
- **We wait for the server before moving on.** Moving immediately would feel a little faster, but a failed save would then be easy to miss.

### Edge cases

- **Double click:** two requests with one id. One row is saved.
- **Two different ratings clicked quickly:** they share the id, so the first to reach the server counts.
- **The save fails:** the card stays open with a message, and you choose again.
- **The save worked but the reply got lost:** you choose again, the id is the same, and nothing is saved twice.
- **The same card starts the next session:** "Keep going" follows a "Done!" screen with no card on it. The old component is gone, so the card starts hidden with a new id.
- **Keyboard and screen readers:** the button you pressed disappears, which would normally lose your place. `focusOnAppear` is a ref callback: React calls it when the element appears, and it moves focus to the new question or answer. `tabIndex={-1}` lets code focus the text without adding a stop for the Tab key.
- **Refreshing the page:** starts a new session. Saved ratings are safe, and those cards go to the back.

## Deployment

```text
merge to main -> GitHub runs CI -> Render builds the Dockerfile -> /api/health answers -> visitors move to the new version

Browser --HTTPS--> Render's proxy --HTTP--> our container (Spring Boot + React files) --> Render Postgres
                                                     |
                                                     +--> Claude API
```

- **Image and container:** an image is a package with the app and everything it needs to run. A container is a running copy. The image that CI checks is built from the same `Dockerfile` as the one online.
- **Multi-stage build:** the `Dockerfile` first builds React with Node, then builds the backend with Maven, then copies only the results into a small Java image. Node, Maven and our source code aren't in the final image.
- **Blueprint (`render.yaml`):** describes the service and the database in the repo, so the setup can be reviewed and repeated instead of clicked together.
- **One origin:** Spring Boot serves the React files too, so the browser sees one address, as with Vite's proxy in development.
- **SPA fallback:** `/jobs/7` exists only in React. If you open it directly, the server has no such file, so `ReactFilesConfig` answers with `index.html` and React Router shows the right page. Addresses under `/api` and missing files still give an error.
- **Caching:** Vite puts a hash of the content in asset names, so browsers can keep them for a year. `index.html` is checked every time, because it says which assets are current.
- **Environment variables:** the same image runs anywhere, and settings come from outside. `DatabaseUrl` splits Render's single `DATABASE_URL` into the settings we already had.
- **Secrets:** the Claude API key exists only in Render's settings. `sync: false` in `render.yaml` means "ask for this, don't store it here".
- **Health check:** Render calls `/api/health` every few seconds. A new version gets visitors only after it answers. The check skips the database on purpose, because restarting our app wouldn't fix a database problem.
- **Reverse proxy:** Render's server receives the HTTPS request and passes it on to us as plain HTTP. Without help, our app would think every visitor is the proxy and that nobody uses HTTPS.
- **Forwarded headers:** the proxy writes the visitor's address into a header. Anyone can send a header, so we only believe it when the request comes from a private network address, which is where the proxy is. We use `CF-Connecting-IP`, because visitors can add fake entries to `X-Forwarded-For`.
- **Content Security Policy:** a header that tells the browser to load scripts and data only from our own site. If someone managed to inject a script tag for another site, the browser would refuse to run it.
- **HSTS:** a header that tells the browser to always use HTTPS for our site.
- **Java in 512 MB:** the heap, where Java keeps objects, gets at most 40%. The rest is for threads, loaded classes and compiled code. In a 512 MB container the app peaked at 352 MB during a short load test on my laptop.
- **Graceful shutdown:** when a new version takes over, the old one gets a stop signal. It finishes its current requests and takes no new tasks. A task that gets cut off runs again when its lock runs out, after 90 seconds online.

## Controlling the cost of AI

- **Daily limits:** 5 new jobs, 10 retries, and new cards for 100 skills per user per day (UTC). Cards that already exist are free, so they don't count.
- **Why a separate table:** counting a user's jobs would let them delete one and add another forever. `ai_usage` keeps the count.
- **Check and count in one statement:** reading the count first and adding later would let two requests both take the last one. One `INSERT ... ON CONFLICT DO UPDATE ... WHERE` does both, and the database makes the second request wait for the first.
- **Same transaction:** if saving the job fails, the count is undone too.
- **429 Too Many Requests:** the HTTP status for going over a limit.
- **The last safety net:** the limits are per user, and someone could make many accounts. Prepaid credit without automatic top-up caps the total.
- **No double retries:** Anthropic's SDK can retry failed calls itself. We turned that off, because our queue already does it, and the two together could outlast the task's lock.
- **Effort:** a Claude setting for how much the model thinks before answering. Finding skills uses low. Cards use medium, because they must be correct and are shared.

## Testing

- **Testcontainers:** starts a temporary Postgres in Docker for backend tests. We test against the same database we run, and tests never touch development data.
- **Integration test:** checks several parts together. `SkillApiTests` sends a request through the controller, service, repository and a real database.
- **MockMvc:** sends requests to the API inside a test, without starting a web server.
- **Vitest:** runs the frontend tests, as JUnit does for Java.
- **jsdom:** a simulated browser page, so component tests don't need to open a real browser.
- **Mutation testing:** break the code on purpose and check that a test fails. Removing the row lock makes two queue tests fail, so we know they really check it.
- **Crash test:** `scripts/crash_test.py` kills the real app with `kill -9` while it works, then checks that every job finished exactly once.
- **Mock:** a stand-in used in tests. Frontend tests replace `fetch`, so they can produce a server error on demand and don't need the backend.
- **React Testing Library:** finds things the way a user would, such as "the heading called Interview Prep", not by CSS class.

## CI (GitHub Actions)

- **CI (continuous integration):** GitHub runs our checks on a clean machine for every pull request and every push to `main`. This catches things that only work on one laptop, such as a file someone forgot to commit.
- **Workflow, job and step:** `.github/workflows/ci.yml` is the workflow. It has two jobs, `backend` and `frontend`, which run at the same time on separate machines. Each job is a list of steps, and a failed step fails the job.
- **`npm ci`:** installs the exact versions in `package-lock.json`, and fails if that file doesn't match `package.json`. `npm install` may change the lockfile instead.
- **`./mvnw` (Maven wrapper):** a script in the repo that downloads the right Maven version, so nobody has to install Maven.
- **Read-only permissions:** the workflow can read the code but not change the repo, which limits the damage if a tool it uses is compromised.

## Decisions

| Decision | Why |
|---|---|
| Real Postgres in tests, not H2 | The task queue will rely on Postgres features that a substitute may not copy exactly |
| Unique skill names enforced by the database | Application checks alone can miss two requests at the same time |
| Session cookies, not JWTs | Logging out really ends the login, and scripts can't read the cookie |
| Repositories without a plain `findById` | Forgetting the ownership check becomes impossible instead of just unlikely |
| No length limit on the text boxes themselves | The browser would silently cut off a long paste. An error message is clearer |
| Private cards for unverified skills | The skill's name could be a secret from someone's posting |
| The browser makes each review's id | A retry or double click can be recognized as the same review |
| Vite proxy, not CORS setup | Matches production, where Spring Boot will serve the React files from one origin |

## Known limits

- `fetchSkills` trusts that the API returns the shape in the `Skill` type. TypeScript types don't exist when the app runs, so nothing checks the JSON. The frontend type and the backend `SkillResponse` must be changed together.
- Sessions and rate limits live in the server's memory. A restart logs everyone out and resets the limits, and a second server wouldn't share them. That includes every deploy. It's fine for one small server.
- Rate limits online depend on `CF-Connecting-IP`. Render's docs don't promise it, so it must be checked on the live site. If the header is missing, all visitors share one limit.
- Signup says when an email is already registered. Hiding that needs a confirmation email, which isn't in version 1.
- There's no password reset, because that also needs email.
- The limit of 50 jobs per user is checked before saving, so several saves at the same moment could go slightly over. That does no harm.
- Leaving the resume or job form with unsaved text loses it without a warning.
- One worker does one task at a time, so many jobs saved at once wait in line. A job with 10 new skills needs 10 AI calls, one after another.
- Nothing checks that a card's answer is true. Hand-checking 100 cards is planned for milestone 8.
- Claude and Ollama are only tested against stand-in servers so far, so real card quality is unknown.
- Ratings are saved but don't affect the schedule until milestone 6. For now, unrated cards come first, then the ones rated longest ago.
- Daily limits start over at midnight UTC, which is the afternoon or evening in the US.
- After a crash, a task that was running waits for its lock to run out: up to 5 minutes locally, 90 seconds online.
- The local model needs about 4 GB of free memory. On a Mac with 8 GB, close other apps first.
- Skills with the same meaning but no shared alias still count as two, such as "ReactJS library" and "React".
