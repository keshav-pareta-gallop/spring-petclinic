# Validation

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
