#!/usr/bin/env bash
set -euo pipefail

URL="${1:-http://localhost:8082/static/100-order-items.json}"
REQUESTS="${2:-100}"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

if ! command -v curl >/dev/null 2>&1; then
  echo "curl is required but not found in PATH." >&2
  exit 1
fi

if ! [[ "$REQUESTS" =~ ^[0-9]+$ ]] || [[ "$REQUESTS" -le 0 ]]; then
  echo "REQUESTS must be a positive integer. Got: $REQUESTS" >&2
  exit 1
fi

run_benchmark() {
  local label="$1"
  local accept_encoding="$2"
  local out_file="$TMP_DIR/${label}.times"

  echo "Running ${REQUESTS} requests for ${label} (Accept-Encoding: ${accept_encoding})..." >&2

  for ((i = 1; i <= REQUESTS; i++)); do
    curl -sS \
      -o /dev/null \
      -w "%{time_total}\n" \
      -H "Accept-Encoding: ${accept_encoding}" \
      "$URL" >> "$out_file"
  done

  awk -v label="$label" '
    {
      vals[NR] = $1;
      sum += $1;
      if (NR == 1 || $1 < min) min = $1;
      if (NR == 1 || $1 > max) max = $1;
    }
    END {
      if (NR == 0) exit 1;
      asort(vals);
      p95_index = int((NR * 95 + 99) / 100);
      if (p95_index < 1) p95_index = 1;
      if (p95_index > NR) p95_index = NR;
      p95 = vals[p95_index];
      avg = sum / NR;
      printf "%s,%0.6f,%0.6f,%0.6f,%0.6f,%d\n", label, avg, min, p95, max, NR;
    }
  ' "$out_file"
}

echo "Benchmark target: $URL"
echo "Request count per encoding: $REQUESTS"
echo

raw_result="$(run_benchmark "raw" "identity")"
gzip_result="$(run_benchmark "gzip" "gzip")"
br_result="$(run_benchmark "br" "br")"

echo
printf "%-10s %12s %12s %12s %12s %8s\n" "Encoding" "Avg (s)" "Min (s)" "P95 (s)" "Max (s)" "Count"
printf "%-10s %12s %12s %12s %12s %8s\n" "--------" "-------" "-------" "-------" "-------" "-----"

print_row() {
  local row="$1"
  awk -F',' '
    {
      printf "%-10s %12.6f %12.6f %12.6f %12.6f %8d\n", $1, $2, $3, $4, $5, $6;
    }
  ' <<<"$row"
}

print_row "$raw_result"
print_row "$gzip_result"
print_row "$br_result"

fastest_avg_row="$(printf "%s\n%s\n%s\n" "$raw_result" "$gzip_result" "$br_result" | awk -F',' 'NR==1 || $2 < min { min=$2; row=$0 } END { print row }')"
best_p95_row="$(printf "%s\n%s\n%s\n" "$raw_result" "$gzip_result" "$br_result" | awk -F',' 'NR==1 || $4 < min { min=$4; row=$0 } END { print row }')"

fastest_encoding="$(awk -F',' '{print $1}' <<<"$fastest_avg_row")"
fastest_avg="$(awk -F',' '{print $2}' <<<"$fastest_avg_row")"
best_p95_encoding="$(awk -F',' '{print $1}' <<<"$best_p95_row")"
best_p95="$(awk -F',' '{print $4}' <<<"$best_p95_row")"

echo
printf "Fastest by average: %s (%0.6fs)\n" "$fastest_encoding" "$fastest_avg"
printf "Best p95 latency : %s (%0.6fs)\n" "$best_p95_encoding" "$best_p95"

