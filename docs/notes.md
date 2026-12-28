# Project notes

A plain-language reference for how this project works and why. Updated at each step. `SPEC.md` says what we plan to build; this file explains what exists.

## The project in one minute

Paste a job description and your resume. The app finds the skills the job needs, shows which ones your resume is missing, and builds flashcards to study them.

**Built so far (milestone 0, in progress):** a Postgres database with a `skills` table, a Spring Boot API that lists the skills, and a React page that shows them.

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

## React and the frontend

- **Component:** a function that returns what to show on screen. `App` is our first one. The HTML-like syntax is called JSX.
- **Props:** the inputs a parent passes to a component, like arguments to a function.
- **Hook:** a function starting with `use` that gives a component abilities such as remembering data. Hooks must run in the same order every time, so call them at the top of the component, never inside an `if`.
- **Re-render:** when a component's data changes, React calls the function again and updates the parts of the page that differ. `SkillsPage` first returns the loading message, then runs again and returns the list.
- **`key`:** in a list, tells React which item is which between renders. We use the skill's `id`.
- **TanStack Query (`useQuery`):** loads server data and tracks whether it's loading, failed or ready, so we don't manage that by hand. `queryKey` names the data in the cache and `queryFn` fetches it.
- **`QueryClientProvider`:** wraps the app in `main.tsx` and shares one cache with every component inside it.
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
| Vite proxy, not CORS setup | Matches production, where Spring Boot will serve the React files from one origin |

## Known limits

- `fetchSkills` trusts that the API returns the shape in the `Skill` type. TypeScript types don't exist when the app runs, so nothing checks the JSON. The frontend type and the backend `SkillResponse` must be changed together.
- Skill names are case-sensitive, so "Java" and "java" would count as different skills. Handle this in milestone 3, when the AI starts suggesting names.
