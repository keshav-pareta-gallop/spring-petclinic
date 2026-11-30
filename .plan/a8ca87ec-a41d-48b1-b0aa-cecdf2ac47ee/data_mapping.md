# Data Mapping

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
