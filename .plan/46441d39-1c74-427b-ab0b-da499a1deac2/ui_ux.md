# UI/UX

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
