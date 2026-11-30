#!/usr/bin/env bash
# Smoke checks for the "Visit fees and unpaid balance" story, run against a freshly seeded
# database. Sample data: owner 6 (Jean Coleman) has pets 7 and 8 and visits
#   1 (pet 7) 45.00 paid, 2 (pet 8) 45.00 unpaid, 3 (pet 8) 250.00 unpaid, 4 (pet 7) 300.00 paid
# so the starting balance due is 295.00.
set -euo pipefail

BASE=${BASE_URL:-http://localhost:8080}
BASE=${BASE%/}
WORK=$(mktemp -d)
JAR="$WORK/cookies"
trap 'rm -rf "$WORK"' EXIT

FAILURES=0
pass() { echo "  PASS: $*"; }
fail() { echo "  FAIL: $*"; FAILURES=$((FAILURES + 1)); }

# A visit date must be in the future
TOMORROW=$(date -u -d tomorrow +%F 2>/dev/null || date -u -v+1d +%F)

# GET a page into $WORK/body, print the status code
get() {
	curl -sS -o "$WORK/body" -w '%{http_code}' -c "$JAR" -b "$JAR" "$BASE$1"
}

# POST form data (remaining args are curl --data-urlencode pairs) into $WORK/body,
# print "<status> <redirect location>"
post() {
	local path=$1
	shift
	local args=()
	for kv in "$@"; do
		args+=(--data-urlencode "$kv")
	done
	curl -sS -o "$WORK/body" -w '%{http_code} %{redirect_url}\n' -c "$JAR" -b "$JAR" -X POST ${args[@]+"${args[@]}"} "$BASE$path"
}

balance() {
	local code
	code=$(get /owners/6)
	if [ "$code" != "200" ]; then
		echo "error-$code"
		return
	fi
	grep -o 'id="balance-due"[^>]*>[0-9.,]*<' "$WORK/body" | sed -E 's/.*>([0-9.,]*)</\1/' || echo "missing"
}

expect_balance() {
	local expected=$1 label=$2 actual
	actual=$(balance)
	if [ "$actual" = "$expected" ]; then pass "$label: balance due is $actual"; else fail "$label: balance due is '$actual', expected $expected"; fi
}

body_has() {
	grep -q -- "$1" "$WORK/body"
}

echo "Smoke: visit fees and unpaid balance against $BASE"

echo "(a) owner details show fees, paid state and balance due"
code=$(get /owners/6)
if [ "$code" = "200" ]; then pass "GET /owners/6 -> 200"; else fail "GET /owners/6 -> $code"; fi
for text in 'Balance due' '>295.00<' '>45.00<' '>250.00<' '>300.00<' 'badge-paid' 'Unpaid' 'action="/owners/6/pets/8/visits/2/pay"'; do
	if body_has "$text"; then pass "owner page contains $text"; else fail "owner page does not contain $text"; fi
done
expect_balance 295.00 "(a) seeded data"

echo "(b) add a visit with fee 10.50 and the paid checkbox omitted"
read -r code location < <(post /owners/6/pets/8/visits/new "date=$TOMORROW" "description=smoke unpaid visit" "fee=10.50")
if [ "$code" = "302" ]; then pass "POST new visit (fee 10.50, paid omitted) -> 302 $location"; else fail "POST new visit (fee 10.50, paid omitted) -> $code"; fi
expect_balance 305.50 "(b) unpaid 10.50 visit added"

echo "(b2) add a visit with the fee field omitted (defaults to 0.00)"
read -r code location < <(post /owners/6/pets/8/visits/new "date=$TOMORROW" "description=smoke no fee")
if [ "$code" = "302" ]; then pass "POST new visit (no fee, no paid) -> 302"; else fail "POST new visit (no fee, no paid) -> $code"; fi
expect_balance 305.50 "(b2) zero-fee visit added"

echo "(c) add a visit with fee 20.00 marked paid"
read -r code location < <(post /owners/6/pets/8/visits/new "date=$TOMORROW" "description=smoke paid visit" "fee=20.00" "paid=true" "_paid=on")
if [ "$code" = "302" ]; then pass "POST new visit (fee 20.00, paid) -> 302"; else fail "POST new visit (fee 20.00, paid) -> $code"; fi
code=$(get /owners/6)
if body_has 'smoke paid visit' && body_has '>20.00<'; then pass "paid 20.00 visit is listed"; else fail "paid 20.00 visit is not listed"; fi
expect_balance 305.50 "(c) paid visit does not change the balance"

echo "(d) invalid fees are rejected with a form error"
for case in "-1|must be greater than or equal to 0.00" "abc|must be a valid amount" "1.234|numeric value out of bounds"; do
	fee=${case%%|*}
	message=${case#*|}
	read -r code location < <(post /owners/6/pets/8/visits/new "date=$TOMORROW" "description=smoke invalid" "fee=$fee")
	if [ "$code" = "200" ] && body_has 'has-error' && body_has "$message"; then
		pass "fee=$fee -> 200 with form error '$message'"
	else
		fail "fee=$fee -> $code ${location:-} (expected 200 with '$message')"
	fi
done
expect_balance 305.50 "(d) rejected visits are not saved"

echo "(e) mark visit 2 (45.00) paid"
read -r code location < <(post /owners/6/pets/8/visits/2/pay)
if [ "$code" = "302" ] && [[ "$location" == */owners/6 ]]; then pass "POST pay visit 2 -> 302 $location"; else fail "POST pay visit 2 -> $code $location"; fi
code=$(get /owners/6)
if body_has 'Visit marked as paid'; then pass "owner page shows 'Visit marked as paid'"; else fail "owner page does not show 'Visit marked as paid'"; fi
if body_has 'action="/owners/6/pets/8/visits/2/pay"'; then fail "visit 2 still offers Mark paid"; else pass "visit 2 no longer offers Mark paid"; fi
expect_balance 260.50 "(e) after paying visit 2"

echo "(f) paying visit 2 again is a no-op"
read -r code location < <(post /owners/6/pets/8/visits/2/pay)
if [ "$code" = "302" ]; then pass "POST pay visit 2 again -> 302"; else fail "POST pay visit 2 again -> $code"; fi
expect_balance 260.50 "(f) after paying visit 2 twice"

echo "(g) a visit of a pet that the owner does not own is rejected"
read -r code location < <(post /owners/1/pets/8/visits/3/pay)
if [[ "$code" =~ ^[23] ]]; then fail "POST /owners/1/pets/8/visits/3/pay -> $code (expected an error)"; else pass "POST /owners/1/pets/8/visits/3/pay -> $code"; fi
expect_balance 260.50 "(g) foreign pay request changes nothing"

echo
if [ "$FAILURES" -gt 0 ]; then
	echo "Smoke FAILED: $FAILURES check(s) failed"
	exit 1
fi
echo "Smoke PASSED"
