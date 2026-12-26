#!/usr/bin/env bash
# Usage: tools/export.sh [path/to/cashback.db]   (defaults to the last pulled copy)
# Writes tools/out/unparsed.txt, transactions.csv and prints a summary. Read-only on the DB copy.
source "$(dirname "$0")/lib.sh"
DB="${1:-$OUT/cashback.db}"
[ -f "$DB" ] || { echo "No database at $DB. Run tools/pull.sh first." >&2; exit 1; }
mkdir -p "$OUT"
SQL=(sqlite3 -readonly "$DB")

"${SQL[@]}" -separator $'\n' "SELECT 'From ' || sender || '  [' || reason || ']' || char(10) || body || char(10)
  FROM unparsed_sms WHERE resolved = 0 ORDER BY receivedAt DESC;" > "$OUT/unparsed.txt"

"${SQL[@]}" -header -csv "SELECT date(txnEpochDay*86400,'unixepoch') AS date, bank, last4, type,
  printf('%d.%02d', amountPaise/100, amountPaise%100) AS amount_inr, merchantRaw, merchantNorm, category,
  categorySource, international, excluded, cardId
  FROM transactions ORDER BY txnEpochDay DESC, id DESC;" > "$OUT/transactions.csv"

echo "Transactions:   $("${SQL[@]}" 'SELECT count(*) FROM transactions;')"
echo "No card yet:    $("${SQL[@]}" 'SELECT count(*) FROM transactions WHERE cardId IS NULL;')"
echo "Cards:          $("${SQL[@]}" 'SELECT count(*) FROM cards;')"
echo "Unparsed open:  $("${SQL[@]}" 'SELECT count(*) FROM unparsed_sms WHERE resolved = 0;')"
echo "Files:          $OUT/unparsed.txt  $OUT/transactions.csv"
