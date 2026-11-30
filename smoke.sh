#!/usr/bin/env bash
# Smoke checks for the "Visit fees and unpaid balance" story.
# Usage: BASE_URL=http://127.0.0.1:8080 ./smoke.sh
set -euo pipefail

BASE_URL="${BASE_URL:-http://127.0.0.1:8080}"
BASE_URL="${BASE_URL%/}"
TMP="$(mktemp -d)"
JAR="$TMP/cookies"
trap 'rm -rf "$TMP"' EXIT

FAILS=0
pass() { echo "PASS: $*"; }
fail() {
	echo "FAIL: $*"
	FAILS=$((FAILS + 1))
}
check() { # check <description> <condition-command...>
	local desc="$1"
	shift
	if "$@"; then pass "$desc"; else fail "$desc"; fi
}

# get <path> -> body in $TMP/body (newlines removed), status in $STATUS
get() {
	STATUS=$(curl -sS -b "$JAR" -c "$JAR" -o "$TMP/raw" -w '%{http_code}' "$BASE_URL$1")
	tr -d '\r\n' <"$TMP/raw" >"$TMP/body"
}
# post <path> <urlencoded data> -> status in $STATUS, Location header in $LOCATION
post() {
	local out
	out=$(curl -sS -b "$JAR" -c "$JAR" -o "$TMP/raw" -D "$TMP/headers" -w '%{http_code}' -X POST \
		-H 'Content-Type: application/x-www-form-urlencoded' --data "$2" "$BASE_URL$1")
	STATUS="$out"
	LOCATION=$(grep -i '^location:' "$TMP/headers" | head -1 | sed 's/^[Ll]ocation: *//' | tr -d '\r\n' || true)
	tr -d '\r\n' <"$TMP/raw" >"$TMP/body"
}
has() { grep -qF -- "$1" "$TMP/body"; }
balance() { grep -o 'id="balance-due"[^>]*>[^<]*' "$TMP/body" | sed 's/.*>//' | tr -d ' '; }

echo "Smoke testing visit fees and balance against $BASE_URL"

# 1. Seed data: owner 6 (Jean Coleman) has 225.00 unpaid
get /owners/6
check "GET /owners/6 returns 200 (got $STATUS)" [ "$STATUS" = "200" ]
check "owner 6 page shows 'Balance due' label" has "Balance due"
B=$(balance)
check "owner 6 seeded balance is 225.00 (got '$B')" [ "$B" = "225.00" ]
for amount in 45.00 180.00 200.00; do
	check "owner 6 page lists fee $amount" has "$amount"
done
check "owner 6 page shows a Paid badge" has "badge-paid"
check "owner 6 page shows an Unpaid badge" has "badge-unpaid"
check "owner 6 page has mark-paid form for unpaid seed visit 2" has 'action="/owners/6/visits/2/paid"'

# 2. Create our own owner, pet and visits
SUFFIX="$(date +%s)$RANDOM"
post /owners/new "firstName=Smoke&lastName=Fee${SUFFIX}&address=1+Main+St&city=Madison&telephone=6085550000"
OWNER_ID=$(echo "$LOCATION" | grep -o '/owners/[0-9]*' | grep -o '[0-9]*$' || true)
check "POST /owners/new redirects to the new owner (status $STATUS, location '$LOCATION')" [ -n "$OWNER_ID" ]
if [ -z "$OWNER_ID" ]; then
	echo "Cannot continue without an owner id"
	exit 1
fi
echo "  created owner $OWNER_ID"

post "/owners/$OWNER_ID/pets/new" "name=Smokey${SUFFIX}&birthDate=2020-01-01&type=cat"
check "POST pet returns 302 (got $STATUS)" [ "$STATUS" = "302" ]
get "/owners/$OWNER_ID"
PET_ID=$(grep -o 'pets/[0-9]*/visits/new' "$TMP/body" | head -1 | grep -o '[0-9]\+' || true)
check "new pet id found on owner page ('$PET_ID')" [ -n "$PET_ID" ]
if [ -z "$PET_ID" ]; then
	echo "Cannot continue without a pet id"
	exit 1
fi
B=$(balance)
check "new owner starts with balance 0.00 (got '$B')" [ "$B" = "0.00" ]

TOMORROW=$(date -d tomorrow +%F 2>/dev/null || date -v+1d +%F)
VISIT_URL="/owners/$OWNER_ID/pets/$PET_ID/visits/new"

# paid omitted entirely (optional field) -> unpaid
post "$VISIT_URL" "date=$TOMORROW&description=checkup&fee=12.50"
check "POST visit fee=12.50 with paid omitted returns 302 (got $STATUS)" [ "$STATUS" = "302" ]
post "$VISIT_URL" "date=$TOMORROW&description=vaccine&fee=7.25&paid=true&_paid=on"
check "POST visit fee=7.25 paid=true returns 302 (got $STATUS)" [ "$STATUS" = "302" ]
# fee omitted entirely -> defaults to 0.00
post "$VISIT_URL" "date=$TOMORROW&description=free+checkup"
check "POST visit with fee and paid omitted returns 302 (got $STATUS)" [ "$STATUS" = "302" ]

get "/owners/$OWNER_ID"
B=$(balance)
check "balance due is 12.50 (only the unpaid fee) (got '$B')" [ "$B" = "12.50" ]
check "owner page lists fee 12.50" has "12.50"
check "owner page lists fee 7.25" has "7.25"
check "balance shown in red class when > 0" has 'balance-due text-danger'

# 3. Validation: invalid fees re-show the form with a field error
for bad in "-1" "abc" "12.345"; do
	enc=$(printf '%s' "$bad" | sed 's/-/%2D/')
	post "$VISIT_URL" "date=$TOMORROW&description=bad+fee&fee=$enc"
	check "POST visit fee=$bad returns 200 form (got $STATUS)" [ "$STATUS" = "200" ]
	check "POST visit fee=$bad shows a field error (help-inline)" has "help-inline"
done
post "$VISIT_URL" "date=$TOMORROW&description=bad+fee&fee=abc"
check "non-numeric fee message is shown" has "Fee must be a valid amount"
get "/owners/$OWNER_ID"
B=$(balance)
check "balance unchanged after invalid posts (got '$B')" [ "$B" = "12.50" ]

# 4. Mark paid
VISIT_ID=$(grep -o "action=\"/owners/$OWNER_ID/visits/[0-9]*/paid\"" "$TMP/body" | head -1 | grep -o 'visits/[0-9]*' | grep -o '[0-9]*' || true)
check "unpaid visit has a mark-paid form (visit '$VISIT_ID')" [ -n "$VISIT_ID" ]
if [ -n "$VISIT_ID" ]; then
	post "/owners/$OWNER_ID/visits/$VISIT_ID/paid" ""
	check "POST mark paid returns 302 (got $STATUS)" [ "$STATUS" = "302" ]
	check "mark paid redirects to /owners/$OWNER_ID (got '$LOCATION')" grep -qE "/owners/$OWNER_ID\$" <<<"$LOCATION"
	get "/owners/$OWNER_ID"
	check "flash message 'Visit marked as paid' shown" has "Visit marked as paid"
	B=$(balance)
	check "balance due is 0.00 after marking paid (got '$B')" [ "$B" = "0.00" ]
	check "visit $VISIT_ID no longer has a mark-paid form" \
		bash -c '! grep -qF "$1" "$2"' _ "action=\"/owners/$OWNER_ID/visits/$VISIT_ID/paid\"" "$TMP/body"
	check "Paid badge shown" has "badge-paid"

	post "/owners/$OWNER_ID/visits/$VISIT_ID/paid" ""
	check "re-POST mark paid (already paid) still returns 302 (got $STATUS)" [ "$STATUS" = "302" ]
fi

post "/owners/$OWNER_ID/visits/999999/paid" ""
check "mark paid on unknown visit 999999 is rejected (got $STATUS)" [ "$STATUS" != "302" ]
get "/owners/$OWNER_ID"
B=$(balance)
check "balance unchanged after unknown visit (got '$B')" [ "$B" = "0.00" ]

post "/owners/$OWNER_ID/visits/3/paid" ""
check "mark paid on another owner's visit 3 is rejected (got $STATUS)" [ "$STATUS" != "302" ]
get /owners/6
B=$(balance)
check "owner 6 balance still 225.00 (got '$B')" [ "$B" = "225.00" ]

echo
if [ "$FAILS" -gt 0 ]; then
	echo "SMOKE FAILED: $FAILS check(s) failed"
	exit 1
fi
echo "SMOKE PASSED"
