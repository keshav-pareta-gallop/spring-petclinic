# Validation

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
