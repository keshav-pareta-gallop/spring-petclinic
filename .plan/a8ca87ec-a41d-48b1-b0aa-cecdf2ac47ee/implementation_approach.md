# Implementation Approach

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
