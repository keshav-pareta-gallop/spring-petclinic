# Locked Decisions for Story 46441d39-1c74-427b-ab0b-da499a1deac2

## Implementation Approach
**Recommended: extend the existing `owner` package (Visit entity + Thymeleaf views) and add no new layers.** The new code uses the same server-rendered MVC pattern as `VisitController` and `OwnerController`.

**Domain (`owner/Visit.java`, `owner/Owner.java`)**
- `Visit` gets `private BigDecimal fee = BigDecimal.ZERO` (`@Column(precision=10, scale=2)`) and `private boolean paid` (default false), with getters and setters. The column names `fee` and `paid` follow the snake-case naming strategy, so no explicit names are needed.
- `Owner.getBalanceDue()` is calculated in Java: it sums `fee` over `pets → visits` where `!paid`, and returns `BigDecimal.ZERO` (scale 2) when there is nothing unpaid. Pets and visits are already loaded EAGER, so this adds no queries and no repository change. It is easy to unit-test with no Spring context.
- `Owner.getVisit(Integer visitId)` (or a lookup through `getPet(petId)`) finds a visit that belongs to this owner.

**Add visit (AC1):** `VisitController.processNewVisitForm` stays as it is. `fee` and `paid` bind through the existing `@Valid Visit`. The `setDisallowedFields("id","*.id")` binder still guards ids.

**Mark paid (AC4): new `VisitPaymentController` in the `owner` package**
- `POST /owners/{ownerId}/pets/{petId}/visits/{visitId}/pay`
- Loads the owner with `OwnerRepository.findById`, resolves the pet and visit within that owner (404/`IllegalArgumentException` if they don't belong), calls `setPaid(true)`, then `owners.save(owner)`. It redirects to `/owners/{ownerId}` with flash `message` = "Visit marked as paid", reusing the success banner already in `ownerDetails.html`.
- Running it twice is safe: paying an already-paid visit has no effect.
- **Why it is not in `VisitController`:** that controller's `@ModelAttribute loadPetWithVisit` runs before every handler and calls `pet.addVisit(new Visit())`. Saving the owner from a handler there would cascade-persist an empty visit. A separate controller avoids that.
- It is a POST form with a button, not a GET link, so the change cannot be triggered by a link prefetch.

**Owner details (AC3):** `OwnerController.showOwner` stays as it is. The template reads `owner.balanceDue` and `visit.fee` / `visit.paid` directly.

**Schema (AC2):** edit `schema.sql` and `data.sql` under `db/h2`, `db/postgres` and `db/mysql`. Flyway is not added: the app uses `spring.sql.init`. See Data Mapping.

**i18n:** new labels (`fee`, `paid`, `balanceDue`, `markPaid`, `unpaid`, `visitMarkedPaid`) go in `messages.properties` and in **every** `messages_xx.properties`. Otherwise `I18nPropertiesSyncTest` fails. No literal text goes in templates.

**Tests (AC5)**
- `OwnerTests`: balance is the sum of unpaid fees only, zero when there are no visits, zero when everything is paid, and covers several pets.
- `ValidatorTests`: fee rules, covering negative, 3 decimals, null, 0.00 and 12.50.
- `VisitControllerTests` (MockMvc): POST with a valid fee and paid flag redirects; negative or non-numeric fee returns the form with `attributeHasFieldErrors("visit","fee")`.
- New `VisitPaymentControllerTests` (MockMvc): marking a visit paid redirects with a flash message and sets `paid=true` before `save`; an unknown visit is rejected.
- `OwnerControllerTests`: the details model/view shows the fee, paid state and balance.
- `ClinicServiceTests`: saving a visit with fee and paid persists them.
- All existing tests are updated only where the new non-null fields need it.

## Data Mapping
**Recommended: add two columns to the existing `visits` table on all three databases: `fee DECIMAL(10,2) NOT NULL DEFAULT 0.00` and `paid BOOLEAN NOT NULL DEFAULT FALSE`. Also give the sample visits fees.** No new tables. Money stays exact as `DECIMAL`/`BigDecimal`. The defaults mean visits that already exist are valid as "$0.00, unpaid".

```mermaid
erDiagram
  OWNERS ||--o{ PETS : owns
  PETS ||--o{ VISITS : has
  OWNERS {
    int id PK
    string first_name
    string last_name
  }
  PETS {
    int id PK
    string name
    int owner_id FK
  }
  VISITS {
    int id PK
    int pet_id FK
    date visit_date
    string description
    decimal fee "NEW - precision 10,2, NOT NULL, default 0.00"
    boolean paid "NEW - NOT NULL, default false"
  }
```

| Table.column | Before | After | Notes |
|---|---|---|---|
| visits.id, pet_id, visit_date, description | unchanged | unchanged | — |
| visits.fee | — | `DECIMAL(10,2) NOT NULL DEFAULT 0.00` | Mapped to `BigDecimal Visit.fee` |
| visits.paid | — | `BOOLEAN NOT NULL DEFAULT FALSE` | Mapped to `boolean Visit.paid`. In MySQL, `BOOLEAN` becomes `TINYINT(1)`, which Hibernate maps correctly |

**Per-database changes**
- **h2/schema.sql:** add both columns to `CREATE TABLE visits`. The script drops and recreates the table, so no ALTER is needed.
- **postgres/schema.sql:** add both columns to `CREATE TABLE IF NOT EXISTS visits`. Also add `ALTER TABLE visits ADD COLUMN IF NOT EXISTS fee …` and `… paid …`, so a long-lived docker-compose database gets the columns on its next boot.
- **mysql/schema.sql:** add both columns to `CREATE TABLE IF NOT EXISTS visits`. MySQL has no `ADD COLUMN IF NOT EXISTS`, so an existing MySQL volume must be recreated (`docker compose down -v`). This goes in the README. Testcontainers in `MySqlIntegrationTests` always starts fresh.
- **data.sql (all 3):** h2 and mysql use positional `INSERT INTO visits VALUES (...)`, which **would break** with 6 columns. Switch them to an explicit column list including `fee` and `paid`. Postgres already lists its columns, so only `fee` and `paid` are appended.

**Sample data** (pets 7 and 8 belong to owner 6, Jean Coleman). This gives a non-zero demo balance of **$295.00**:
| visit | description | fee | paid |
|---|---|---|---|
| 1 | rabies shot | 45.00 | true |
| 2 | rabies shot | 45.00 | false |
| 3 | neutered | 250.00 | false |
| 4 | spayed | 300.00 | true |

## UI/UX
**Recommended: change the two existing Thymeleaf pages in place, reusing the existing fragments and Bootstrap/petclinic.css styles. No new pages and no JavaScript.**

**1. Add Visit form (`pets/createOrUpdateVisitForm.html`, AC1)**
- Add a **Fee** field after Description, using the existing `fragments/inputField :: input` fragment. Extend the fragment's `th:switch` with a `'number'` case: `type="number" min="0" step="0.01"`. It reuses the same `has-error` / `help-inline` error rendering.
- Add a **Paid** checkbox (`th:field="*{paid}"`, Bootstrap `form-check`), aligned with the `col-sm-offset-2` button row. Add a `'checkbox'` case to the same fragment so the markup stays in one place.
- The "Previous Visits" table on this page gets **Fee** and **Paid** columns.

**2. Owner details (`owners/ownerDetails.html`, AC3 and AC4)**
- The per-pet visits table (`table-condensed`) goes from Visit Date | Description to **Visit Date | Description | Fee | Status**.
- Fee is right-aligned with 2 decimals.
- Status for a paid visit is a green "Paid" badge in spring green `#6db33f`. An unpaid visit shows a muted "Unpaid" label plus a small **Mark paid** button (`btn btn-sm btn-primary`), which is a tiny POST `<form>` to `/owners/{id}/pets/{petId}/visits/{visitId}/pay`.
- A **Balance due** row goes in the owner information table under Telephone, so it is visible without scrolling. It is bold, and drawn in danger-red when greater than 0 and in muted text when it is $0.00.
- After the mark-paid redirect, the existing `#success-message` alert shows "Visit marked as paid" and auto-hides after 3s. The balance is already recalculated on reload.

**Copy (all via `#{...}` keys for `I18nPropertiesSyncTest`):** Fee, Paid, Unpaid, Status, Balance due, Mark paid, Visit marked as paid.

The prototype below is a static mock of both screens in the petclinic style (spring brown `#34302D`, green `#6db33f`, Montserrat). Mark paid and form validation are interactive in it.
Artifacts: `artifacts/visit_fees___balance___owner_details___add_visit.html`

## Validation
**Recommended: Bean Validation on `Visit.fee`, the same approach as the existing `@NotBlank description`. The field is required and pre-filled with 0.00.**

**Fee rules (AC1)**
- `@NotNull`: an empty field binds to null and is rejected. The form starts at `0.00` (`fee = BigDecimal.ZERO` in the `Visit()` constructor), so staff only change it when there is a charge.
- `@DecimalMin(value = "0.00")`: zero is allowed and negative amounts are rejected.
- `@Digits(integer = 8, fraction = 2)`: at most 2 decimal places, and the value fits `DECIMAL(10,2)`. A value like `12.345` is **rejected, not rounded**, so staff never get a silently changed amount.
- Non-numeric input such as "abc": a binding type mismatch. Add the message key `typeMismatch.fee=must be a valid amount` to every message file.
- The HTML input also uses `type="number" min="0" step="0.01"` for immediate feedback. The server-side rules remain the source of truth.

**Paid flag**
- A `boolean` that defaults to false. A missing checkbox means unpaid, handled by Spring's `_paid` hidden field.
- There is no "unpay" action in this story; it is out of scope.

**Mark-paid rules (AC4)**
- The visit must belong to the pet, and the pet to the owner in the URL. Otherwise `IllegalArgumentException` is thrown, the same handling `VisitController` uses for an unknown pet.
- Marking an already-paid visit paid is a no-op that still redirects.

**Balance**
- Uses `BigDecimal` arithmetic only and is never null (zero if nothing is unpaid).
- Displayed with `#numbers.formatDecimal(…, 1, 2)`, giving 2 decimals.
- There is no currency symbol conversion or tax. A single implicit currency matches the scope of the story.

**Error display:** the existing `inputField` fragment shows field errors in its `has-error` / `help-inline` style. The default Bean Validation messages are used, as for the other fields.
