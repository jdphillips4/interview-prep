# Interview Prep App: instructions for Claude Code

Read `SPEC.md` before starting work. It is the full brief. If the code and the spec disagree, point it out and ask.

## About me

- I know Java. I took a React course but haven't used React much.
- This is a portfolio project. I have to explain every part of it in interviews, but I need to finish it. Keep things moving, and write down what I need to learn so I can study it later.

## How we work

- Work on one milestone from `SPEC.md` at a time.
- Start each milestone with a short plan: files to change, key decisions, new dependencies, and how we'll test it. Put every question for me in the plan, then wait for my OK. This is the one check-in per milestone.
- Once I approve the plan, build the whole milestone without stopping between steps. Use sensible defaults for small choices and list them in the final summary.
- Stop partway only if something needs me (an account, a key, a payment), would delete data, or means changing the approved plan or `SPEC.md` in a way that matters.
- When you use a React or Spring idea for the first time, explain it in `docs/notes.md` and connect it to our code. Don't stop to explain it in chat.
- Write these three pieces for me, but explain each one in detail in `docs/notes.md`: how it works step by step, a worked example with real numbers or states, why it's built that way, and the edge cases. Interviewers are most likely to ask about them.
  - the SM-2 scheduling function
  - the readiness calculation
  - the review card component in React
- At the end of a milestone, add 3 interview-style questions with strong answers to `interview-review.md`. Don't quiz me; I'll review them all at the end. That file is private, so never commit it.
- Finish each milestone with a short summary: what was built, test results, choices you made, and what I need to do. Include the plan for the next milestone.

## Code rules

- Controllers stay thin. Business logic goes in services.
- Return DTOs from the API, never database entities.
- Change the database only through new Flyway migrations. Never edit one that has already been committed.
- Every query for private data filters by the current user.
- Never call the AI inside a web request or an open database transaction. Use the task queue.
- Treat AI output, job descriptions, and resumes as untrusted data. Validate them.
- Use TypeScript strict mode and avoid `any`.
- List new dependencies in the milestone plan and say why we need them. Ask before adding one that wasn't in the approved plan.
- Don't add anything from the "Not in version 1" list.

## Testing

- Add tests with every feature, and run them before saying something is done.
- Never delete or weaken a test to make it pass.
- Tests use the fake AI provider, never a paid one.
- Don't tune prompts on the 20 held-out job descriptions in `evals/`.

## Git and secrets

- Use a branch for each milestone, with small commits and clear messages.
- An approved plan covers committing to that milestone's branch and pushing it. Never push to `main` or force-push. I merge the pull requests.
- Check the diff for secrets and personal data before every push.
- Never commit `.env`, API keys, or anyone's real resume.
- Never log resume or job description text.

## Honest numbers

- The results log in `SPEC.md` only gets numbers we actually measured, with how we measured them.
- Never invent or estimate a result, a user count, or feedback.

## Commands

Keep these current.

- Start the database: `docker compose up -d --wait`
- Run the backend: `cd backend && ./mvnw spring-boot:run`
- Run the frontend: `cd frontend && npm run dev` (run `npm ci` first on a fresh clone)
- Run all tests (Docker must be running): `(cd backend && ./mvnw verify)` and `(cd frontend && npm run lint && npm test && npm run build)`
