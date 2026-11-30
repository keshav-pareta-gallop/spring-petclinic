# Implementation Approach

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
