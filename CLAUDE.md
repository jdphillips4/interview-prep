# Interview Prep App: instructions for Claude Code

Read `SPEC.md` before starting work. It is the full brief. If the code and the spec disagree, point it out and ask.

## About me

- I know Java. I took a React course but haven't used React much.
- This is a portfolio project. I have to explain every part of it in interviews, so my understanding matters more than speed.

## How we work

- Work on one milestone from `SPEC.md` at a time. Don't start the next one until I say so.
- Start each milestone with a short plan: files to change, key decisions, and how we'll test it. Wait for my OK.
- Build in small steps that I can review.
- When you use a React or Spring idea for the first time, explain it in a few sentences and connect it to our code.
- Let me write these myself. Give me the function signature and tests, then review my attempt:
  - the SM-2 scheduling function
  - the readiness calculation
  - the review card component in React
- At the end of a milestone, ask me 3 interview-style questions about what we built.

## Code rules

- Controllers stay thin. Business logic goes in services.
- Return DTOs from the API, never database entities.
- Change the database only through new Flyway migrations. Never edit one that has already been committed.
- Every query for private data filters by the current user.
- Never call the AI inside a web request or an open database transaction. Use the task queue.
- Treat AI output, job descriptions, and resumes as untrusted data. Validate them.
- Use TypeScript strict mode and avoid `any`.
- Ask before adding a dependency, and say why we need it.
- Don't add anything from the "Not in version 1" list.

## Testing

- Add tests with every feature, and run them before saying something is done.
- Never delete or weaken a test to make it pass.
- Tests use the fake AI provider, never a paid one.
- Don't tune prompts on the 20 held-out job descriptions in `evals/`.

## Git and secrets

- Use a branch for each milestone, with small commits and clear messages.
- Show me what changed before committing. Ask before pushing.
- Never commit `.env`, API keys, or anyone's real resume.
- Never log resume or job description text.

## Honest numbers

- The results log in `SPEC.md` only gets numbers we actually measured, with how we measured them.
- Never invent or estimate a result, a user count, or feedback.

## Commands

Fill these in during milestone 0 and keep them current.

- Start the database: `docker compose up -d --wait`
- Run the backend: `cd backend && ./mvnw spring-boot:run`
- Run the frontend: `cd frontend && npm run dev` (run `npm ci` first on a fresh clone)
- Run all tests (Docker must be running): `(cd backend && ./mvnw verify)` and `(cd frontend && npm run lint && npm test && npm run build)`
