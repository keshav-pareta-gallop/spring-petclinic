# Locked Decisions for Story a8ca87ec-a41d-48b1-b0aa-cecdf2ac47ee

## Implementation Approach
**Recommended: extend the existing domain model and controllers.** No service layer and no new repository, matching how Petclinic is built today (controllers call `OwnerRepository` directly; `Owner` saves its pets and visits through cascades).

**Domain (`owner/Visit.java`, `owner/Owner.java`)**
- `Visit` gets two new fields:
  - `BigDecimal fee` with `@NotNull @DecimalMin("0.00") @Digits(integer=8, fraction=2)`. The constructor defaults it to `BigDecimal.ZERO`.
  - `boolean paid`, defaulting to false.
  - Getters and setters for both, plus `markPaid()`.
- `Owner` gets two new methods:
  - `getBalanceDue()`: walks pets → visits, filters `!paid`, and sums the fees with `BigDecimal.add`. Returns `0.00` when there is nothing to sum. The template calls it as `${owner.balanceDue}`.
  - `getVisit(Integer visitId)`: finds a visit across the owner's pets, following the style of the existing `getPet(Integer)`.

**Add visit (`VisitController`)**
- No new handler. Spring binds `fee` and `paid` from the form automatically, and `@Valid` already triggers validation.
- The form template gets the two new inputs.

**Mark paid (`OwnerController`)**
- New `POST /owners/{ownerId}/visits/{visitId}/paid`. It loads the owner (the existing `@ModelAttribute findOwner` already does this), calls `owner.getVisit(visitId)` and returns 404 or throws `IllegalArgumentException` if the visit is missing, calls `markPaid()`, runs `owners.save(owner)`, adds a flash message, and redirects to `/owners/{ownerId}`.
- **Why `OwnerController` and not `VisitController`:** every request to `VisitController` first runs `loadPetWithVisit`, which creates a new empty `Visit` and attaches it to the pet. Saving the owner from that controller would also save a blank visit. The route is owner-scoped, so ownership is checked as part of the lookup.
- The handler accepts POST only, following the post/redirect/get pattern used everywhere else, so the action can't be triggered by a link or prefetch.
- Marking a visit paid can't be undone; there is no "unpay" action in this story.

**Views and i18n**
- `ownerDetails.html` and `createOrUpdateVisitForm.html` are updated.
- `fragments/inputField.html` gets a `'number'` case (`step="0.01" min="0"`).
- New message keys (`fee`, `paid`, `unpaid`, `balanceDue`, `markPaid`, and a "visit marked paid" message) are added to `messages.properties` and every `messages_xx.properties` file. `I18nPropertiesSyncTest` fails on hardcoded HTML text and on locale files whose keys differ.

**Money formatting**
- Amounts are shown with `#numbers.formatDecimal(x, 1, 'COMMA', 2, 'POINT')` and no currency symbol. The app supports 11 locales, so `formatCurrency` would show ¥, €, etc. depending on the user's browser locale, which would be misleading for a single-currency clinic.

**Tests (the existing suite stays green)**
- **`VisitTests` / `OwnerTests`:** unit tests for `getBalanceDue()`: no visits, all paid, mixed, multiple pets, and decimal precision (e.g. 0.10 + 0.20 = 0.30).
- **`ValidatorTests`:** fee is negative, has 3 decimals, is null, or is valid.
- **`VisitControllerTests` (MockMvc):** posting a valid fee and paid value redirects; a negative fee, a non-numeric fee, or a fee with too many decimals returns the form with a field error on `fee`.
- **`OwnerControllerTests` (MockMvc):** the details page shows the balance; `POST .../visits/{id}/paid` marks the visit paid, saves, and redirects; an unknown visit id is handled.
- **`PetClinicIntegrationTests`, `MySqlIntegrationTests` and `PostgresIntegrationTests`** boot with the updated scripts, which covers acceptance criterion 2.

## Data Mapping
**Recommended: add two columns to the existing `visits` table. No new tables.** The balance is calculated when the page loads and is not stored.

```mermaid
erDiagram
    owners ||--o{ pets : owns
    pets ||--o{ visits : has
    owners {
        int id PK
        string first_name
        string last_name
    }
    pets {
        int id PK
        string name
        int owner_id FK
        int type_id FK
    }
    visits {
        int id PK
        int pet_id FK
        date visit_date
        string description
        decimal fee "NEW - DECIMAL 10,2 NOT NULL DEFAULT 0.00"
        boolean paid "NEW - NOT NULL DEFAULT FALSE"
    }
```

| Table.column | Change | H2 (`db/h2/schema.sql`) | Postgres (`db/postgres/schema.sql`) | MySQL (`db/mysql/schema.sql`) |
|---|---|---|---|---|
| visits.fee | new | `fee DECIMAL(10,2) DEFAULT 0.00 NOT NULL` | `fee NUMERIC(10,2) NOT NULL DEFAULT 0.00 CHECK (fee >= 0)` | `fee DECIMAL(10,2) NOT NULL DEFAULT 0.00` |
| visits.paid | new | `paid BOOLEAN DEFAULT FALSE NOT NULL` | `paid BOOLEAN NOT NULL DEFAULT FALSE` | `paid BOOLEAN NOT NULL DEFAULT FALSE` (TINYINT(1)) |
| Owner balance | calculated, not stored | — | — | — |

**Sample data (`data.sql` for each database)**
- **H2:** inserts are positional (`INSERT INTO visits VALUES (default, 7, '2013-01-01', 'rabies shot')`), so each row gets explicit fee and paid values, e.g. `..., 'rabies shot', 45.00, TRUE)`.
- **MySQL:** the `INSERT IGNORE` rows are also positional and get the same two extra values.
- **Postgres:** inserts name their columns, so `fee, paid` is added to the column list and to each `SELECT`.
- **Seed values:** a mix of paid and unpaid visits so the balance is non-zero. Pets 7 and 8 belong to owner 6 (Jean Coleman), so the demo shows a real balance: rabies 45.00 paid, rabies 45.00 unpaid, neutered 180.00 unpaid, spayed 200.00 paid. That gives Jean Coleman a balance due of 225.00.

**Why**
- Schema setup uses `spring.sql.init` with one script per database. The project has no Flyway or Liquibase, and H2 and MySQL recreate or `IF NOT EXISTS` the tables, so editing the `CREATE TABLE` statements directly follows the existing pattern.
- `NOT NULL DEFAULT` lets existing rows and older insert paths still work.
- DECIMAL(10,2) maps to `BigDecimal` and avoids floating-point rounding errors in money.
- The balance is calculated because it is a simple sum of unpaid visits per owner. Storing it would add a second copy of the data that could drift out of sync.
- **Note:** an existing Postgres or MySQL database whose `visits` table was created before this change will not get the new columns, because `CREATE TABLE IF NOT EXISTS` skips existing tables. Those databases need to be recreated, as the sample-data docker-compose setup already does.

## UI/UX
**Recommended: change the two existing Thymeleaf screens in place. No new pages.** They keep the Petclinic Bootstrap 5 layout (`fragments/layout.html`, Spring-green `btn-primary`, `table-striped`).

**1. Add Visit form (`pets/createOrUpdateVisitForm.html`)**
- A **Fee** field below Description, using the shared `fragments/inputField` fragment with a new `'number'` case. It pre-fills 0.00 and shows the existing red error style (`has-error`, `help-inline`) when validation fails.
- A **Paid** checkbox, written inline as a Bootstrap `form-check` aligned with the `col-sm-offset-2` column, and unchecked by default.
- The "Previous Visits" table gets **Fee** and **Status** columns.

**2. Owner details (`owners/ownerDetails.html`)**
- **Balance due:** a "Balance due" row in the owner information table, under Telephone, in bold. It turns red when greater than 0 and shows 0.00 otherwise.
- **Pet visit tables:** each pet's nested visit table (`table-condensed`) gets two more columns:
  - **Fee:** right-aligned with 2 decimals.
  - **Status:** a green "Paid" badge or an amber "Unpaid" badge. Unpaid rows also get a small `btn btn-sm btn-outline-primary` "Mark paid" button inside a tiny `<form method="post">`.
- **After marking paid:** the page redirects back to itself, shows the existing auto-hiding `#success-message` alert ("Visit marked as paid"), and shows the updated balance.
- **Labels:** all text comes from i18n `#{...}` keys, which `I18nPropertiesSyncTest` requires.

**Why**
- Acceptance criteria 3 and 4 put the balance and the pay action on the owner details page, and the current page already lists every visit.
- A form POST per row matches the app's post/redirect/get, no-JavaScript style.
- No currency symbol is shown, because there are 11 locales (see Implementation Approach).
Artifacts: `artifacts/visit_fees___balance___petclinic_screens.html`

## Validation
**Recommended: Bean Validation annotations on `Visit.fee`, shown through the existing `inputField` error display. The database enforces the same rules as a backstop.**

| Rule | Where | Error shown |
|---|---|---|
| Fee is required (a blank field binds to null) | `@NotNull` | "must not be null" (the standard message, same as other fields) |
| Fee ≥ 0 | `@DecimalMin(value="0.00")`; Postgres also has `CHECK (fee >= 0)` | "must be greater than or equal to 0.00" |
| At most 2 decimal places and 8 integer digits (fits DECIMAL 10,2) | `@Digits(integer=8, fraction=2)` | "numeric value out of bounds" |
| Fee is not a number, e.g. "abc" | binding `typeMismatch` | a new `typeMismatch.fee` key in messages ("Fee must be a valid amount"), added to every locale |
| Paid checkbox | Spring's hidden `_paid` marker, so an unchecked box binds to false | — |
| Existing date and description rules | unchanged | — |

**Business rules and edge cases**
- **Default fee:** the form pre-fills `0.00`, so a visit with no charge (e.g. a free check-up) can be submitted.
- **No silent rounding:** an input like 12.345 is rejected rather than rounded to 12.35.
- **Paying a visit that is already paid:** this succeeds without changing anything (idempotent), redirects, and shows no error.
- **Visit id that doesn't belong to this owner, or doesn't exist:** the request is rejected with `IllegalArgumentException`, which shows the error page, matching how an unknown owner or pet is handled today. No other owner's data is changed.
- **Balance:** the sum of `fee` over the owner's visits where `paid = false`, calculated with `BigDecimal`. It shows 0.00 when there's nothing to sum and is never null.
- **Client side:** the input uses `type="number" min="0" step="0.01"` to help the user. The server checks are the ones that count, and the MockMvc tests post invalid values directly to confirm that.
