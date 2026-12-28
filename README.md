# Interview Prep

Paste a job description and your resume, and get flashcards for the skills you're missing.

**Status:** early development. So far, you can create an account, save job descriptions and a resume, correct the skills an AI finds in each job, and review the flashcards it makes for them. The full plan is in [SPEC.md](SPEC.md).

## Stack

- **Frontend:** React, TypeScript, Vite, React Router, TanStack Query
- **Backend:** Java 25, Spring Boot, Spring Security, Spring Data JPA, Flyway
- **Database:** PostgreSQL 18
- **Tests:** JUnit, Testcontainers, Vitest, React Testing Library
- **AI:** Claude in production, Ollama or a fake one for development
- **Delivery:** Docker, GitHub Actions, Render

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

The defaults work without any setup, with a fake AI that only matches keywords. To use a real model, install [Ollama](https://ollama.com), run `ollama pull qwen3:4b-instruct`, and set `AI_PROVIDER=ollama`. It needs about 4 GB of free memory.

 To change the database settings, copy `.env.example` to `.env` and edit it.

## Run it as one container

This is how it runs in production, with Spring Boot serving the built React files:

```sh
docker compose up -d --wait
docker build -t interview-prep .
docker run --rm -p 8080:8080 -e DB_HOST=host.docker.internal interview-prep
```

Then open http://localhost:8080. [render.yaml](render.yaml) describes the hosted version.

## Run the tests

Docker must be running, because the backend tests start their own temporary Postgres.

```sh
(cd backend && ./mvnw verify)
(cd frontend && npm run lint && npm test && npm run build)
```

To check that crashes lose no work, `python3 scripts/crash_test.py` kills the running app over and over while it processes jobs. Package the backend first.

## More

- [Project notes](docs/notes.md): how each part works
- [Design decisions](docs/decisions/): why it's built this way
