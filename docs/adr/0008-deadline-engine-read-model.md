# ADR 0008 — Deadline engine: rules as data, a read model, and state computed from today

- **Status:** accepted
- **Date:** 2026-10-21

## Context

Deadlines are the core of GEEX: a missed residence-card renewal leaves a client in an irregular
situation. Phase 1 needs the renewal of each client's current card and the date from which they can
apply for Spanish nationality, shown in three lists (Renovaciones, Nacionalidades, Plazos) that must stay
fast with tens of thousands of clients. Phase 2 will add requirements, appeals and document expiry.

The law gives the rules, but they differ by regime and change over time (RD 557/2011 was replaced by
RD 1155/2024 in 2025, which was amended again in 2026). Firms also have their own habits, such as warning
clients earlier.

## Decision

- **A pure engine in the `plazos` domain** (`Computo`): business days, calendar days, months and years,
  following Ley 39/2015 art. 30. Counting starts the day after (30.3). Months and years run date to date,
  ending on the last day of the month when there is no matching day (30.4, and Código Civil art. 5.1).
  Only **last days** move to the next working day (30.5); notice and opening dates are reminders and never
  move. The non-working days are the firm's calendar (national, regional and local; art. 30.6 and 30.7).
- **Rules are data.** The legal defaults live in code with their article (`ReglasPorDefecto`); a firm's
  changes are rows in `reglas_renovacion` / `reglas_nacionalidad`. Restoring a rule deletes the row. A
  regime the firm adds to its list uses the rule of "Otros"; an added nationality case uses the 10-year
  rule (the latest date, so nobody is told too early).
- **A read model** (`plazos` table): one row per contact and type with every date already computed, plus
  a copy of the contact data the lists need (name, document, collaborator, in the trash or not). The lists
  filter, sort and page in SQL without joining other modules' tables.
- **State is computed from today at query time** (Próxima, Avisar al cliente, En plazo, Caducada: plazo
  con sanción, Fuera de plazo, Presentada), in SQL for filtering and sorting and in Java for display. An
  integration test checks that both give the same state. No nightly job is needed for states to move on.
- **Recalculation when an input changes:** the contact's file (same transaction), a rule (all the firm's
  deadlines), or a holiday (the firm's deadlines; for a national or regional holiday, every firm, in system
  mode).
- **Contactos calls the plazos API directly, inside its own transaction**, instead of publishing events.
  Contactos also reads deadlines back (list columns, export, the Residencia tab). Events one way plus API
  calls the other way would be a module cycle, which Spring Modulith rejects. A synchronous call also
  means a saved card always has its deadline: there is no window where the lists are stale.
- **Unconfirmed calendars are flagged.** A last day in a year whose official national calendar is not
  loaded yet (2027 is provisional until the BOE publishes it) is marked, and recalculated when the
  holidays are added.

## Consequences

- Adding Phase 2 deadline types means a new `TipoPlazo` and the rows that feed it; the lists, the home
  counts and the state logic already work for them.
- Copying contact data into `plazos` is a deliberate duplication. The sync call keeps it current, and the
  `contacto_id` foreign key with `ON DELETE CASCADE` removes it with the contact.
- A national holiday change recalculates every firm in one transaction. That is fine at demo and early
  SaaS scale; with many firms it should become a background job (Phase 3 schedules safe jobs).
