# credentials.local.md — personal credentials, never committed

Copy this file to `credentials.local.md` (git-ignored) and fill in what you work with.
`AGENTS.md` points coding agents to that file; nothing from it is shared through the repository.

One section per kind of system, one numbered entry per environment. Add sections as needed
(dev APIs, storages, third-party services) and keep an entry here when you add one there.

## Databases

1. local db
   host: localhost:5432/twins
   login: `<login>`
   pass: `<password>`

2. Shared dev db (read-only: never change anything there)
   host: `<host>:5432/<database>`
   login: `<login>`
   pass: `<password>`

## Dev APIs

1. `<system name>` (`<base url>`)
   login: `<login or client id>`
   pass: `<password, secret or token>`
