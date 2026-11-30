# Data Mapping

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
