# Project notes

A plain-language reference for how this project works and why. Updated at each step. `SPEC.md` says what we plan to build; this file explains what exists.

## The project in one minute

Paste a job description and your resume. The app finds the skills the job needs, shows which ones your resume is missing, and builds flashcards to study them.

**Built so far:** accounts, saving job descriptions and a resume, and deleting any of it. The skills table exists but isn't connected to jobs yet.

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
- **Filter chain:** checks that every request passes through before it reaches a controller. `SecurityConfig` sets it up. Every URL needs login unless it's listed as public, so forgetting to protect a new endpoint fails safe.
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
- **Invalidating a query:** marks cached data as out of date so it loads again. After adding a job, we invalidate the job list.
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

## Testing

- **Testcontainers:** starts a temporary Postgres in Docker for backend tests. We test against the same database we run, and tests never touch development data.
- **Integration test:** checks several parts together. `SkillApiTests` sends a request through the controller, service, repository and a real database.
- **MockMvc:** sends requests to the API inside a test, without starting a web server.
- **Vitest:** runs the frontend tests, as JUnit does for Java.
- **jsdom:** a simulated browser page, so component tests don't need to open a real browser.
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
| Vite proxy, not CORS setup | Matches production, where Spring Boot will serve the React files from one origin |

## Known limits

- `fetchSkills` trusts that the API returns the shape in the `Skill` type. TypeScript types don't exist when the app runs, so nothing checks the JSON. The frontend type and the backend `SkillResponse` must be changed together.
- Sessions and rate limits live in the server's memory. A restart logs everyone out and resets the limits, and a second server wouldn't share them. Revisit at deployment (milestone 5).
- Rate limits use the visitor's network address. Behind a hosting provider's proxy, every visitor could appear to have the same one, so milestone 5 must configure this. `SESSION_COOKIE_SECURE` must be turned on then too.
- Signup says when an email is already registered. Hiding that needs a confirmation email, which isn't in version 1.
- There's no password reset, because that also needs email.
- The limit of 50 jobs per user is checked before saving, so several saves at the same moment could go slightly over. That does no harm.
- Leaving the resume or job form with unsaved text loses it without a warning.
- Skill names are case-sensitive, so "Java" and "java" would count as different skills. Handle this in milestone 3, when the AI starts suggesting names.
