# AI usage

I used one agent, Claude Code, in a cloud session. It read the brief, proposed the plan and wrote the
code, tests and documents. I approved the plan before the building started, and had the code
reorganised into layers inside each domain afterwards.

## How the result was checked

- 17 automated tests: 12 use a real PostgreSQL and RabbitMQ, and 5 check the package structure.
- The Docker setup was used in a real browser at phone size: the full cycle, no stock, a rejection, a
  reload, RabbitMQ stopped and started again, and the application restarted while a patient was waiting.
