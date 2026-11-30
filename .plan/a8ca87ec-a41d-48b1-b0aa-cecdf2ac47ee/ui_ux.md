# UI/UX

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
