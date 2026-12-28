# Interview Prep

Paste a job description and your resume, and get flashcards for the skills you're missing.

**Status:** early development. So far, you can create an account and save job descriptions and a resume. Skill extraction is next. The full plan is in [SPEC.md](SPEC.md).

## Stack

- **Frontend:** React, TypeScript, Vite, React Router, TanStack Query
- **Backend:** Java 25, Spring Boot, Spring Security, Spring Data JPA, Flyway
- **Database:** PostgreSQL 18
- **Tests:** JUnit, Testcontainers, Vitest, React Testing Library
- **CI:** GitHub Actions

## Run it locally

You need Java 25, Node 24 and Docker.

1. Start the database:

   ```sh
   docker compose up -d --wait
   ```

2. Start the backend:

   ```sh
   cd backend
   ./mvnw spring-boot:run
   ```

3. In a second terminal, start the frontend:

   ```sh
   cd frontend
   npm ci
   npm run dev
   ```

4. Open http://localhost:5173.

The defaults work without any setup. To change the database settings, copy `.env.example` to `.env` and edit it.

## Run the tests

Docker must be running, because the backend tests start their own temporary Postgres.

```sh
(cd backend && ./mvnw verify)
(cd frontend && npm run lint && npm test && npm run build)
```

## More

- [Project notes](docs/notes.md): how each part works
- [Design decisions](docs/decisions/): why it's built this way
