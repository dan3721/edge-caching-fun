# Edge Caching Fun

Spring Boot app with an edge-cached `getProgress` operation and control operations for `start`, `stop`, and `reset`.

## API

- `GET /api/progress` - returns current progress state.
- `GET /api/progress/start` - starts progress updates.
- `GET /api/progress/stop` - pauses progress updates.
- `GET /api/progress/reset` - resets progress to `0` and stops updates.
- Response payload includes:
  - `lastUpdatedTimestamp` (ISO-8601 UTC timestamp of last state change)
  - `secondsAgo` (seconds elapsed since last state change)

When running, progress increments by a random `1-10` every `10` seconds until it reaches `100`.

## Caching Behavior

- `GET /api/progress` responds with:
  - `Cache-Control: public, max-age=10, must-revalidate`
  - `ETag: "<version>-<percent>-<running>"`
- `GET` control operations respond with `Cache-Control: no-store`.
- Nginx is configured as an edge cache and adds `X-Cache` (`MISS`, `HIT`, `BYPASS`, etc.) to responses.
- Nginx supports response compression with `gzip` and `br` (Brotli) when requested by the client.

## Run with Docker (Nginx only)

```bash
docker compose up -d
```

Run the Spring Boot app yourself on `http://localhost:8080`, then use Nginx edge cache at `http://localhost:8082`.

## Try It

Start progress:

```bash
curl -i http://localhost:8082/api/progress/start
```

Fetch progress twice (second call should usually become `HIT`):

```bash
curl -i http://localhost:8082/api/progress
curl -i http://localhost:8082/api/progress
```

Conditional GET using ETag:

```bash
ETAG=$(curl -sI http://localhost:8082/api/progress | rg -i '^etag:' | awk '{print $2}' | tr -d '\r')
curl -i -H "If-None-Match: ${ETAG}" http://localhost:8082/api/progress
```

Bypass edge cache on demand:

```bash
curl -i -H "X-Bypass-Cache: 1" http://localhost:8082/api/progress
curl -i "http://localhost:8082/api/progress?bypass_cache=1"
```

Stop and reset:

```bash
curl -i http://localhost:8082/api/progress/stop
curl -i http://localhost:8082/api/progress/reset
```

Compression checks:

```bash
curl -i -H "Accept-Encoding: br" http://localhost:8082/api/progress
curl -i -H "Accept-Encoding: gzip" http://localhost:8082/api/progress
```


raw 2/372
gzip 2/3 413
br 2/3 382 (brotli_comp_level 5)
br 2/3 389 (brotli_comp_level 3)


100-order-items.json
raw 2/3 26.95KB
gzip 2/3s 1.95KB
br 3 895KB (brotli_comp_level 5)
- Static JSON files are served from Nginx under `/static/`, for example:
  - `http://localhost:8082/static/100-order-items.json`
  - `http://localhost:8082/static/500-order-items.json`


100 order items 30 times
```bash
./scripts/benchmark-encodings.sh http://lullaby-showing-hangout.ngrok-free.dev/static/100-order-items.json 30
Benchmark target: http://lullaby-showing-hangout.ngrok-free.dev/static/100-order-items.json
Request count per encoding: 30

Running 30 requests for raw (Accept-Encoding: identity)...
Running 30 requests for gzip (Accept-Encoding: gzip)...
Running 30 requests for br (Accept-Encoding: br)...

Encoding        Avg (s)      Min (s)      P95 (s)      Max (s)    Count
--------        -------      -------      -------      -------    -----
raw            0.155524     0.108075     0.137601     1.205940       30
gzip           0.119028     0.109424     0.142786     0.145282       30
br             0.119483     0.106057     0.133984     0.135489       30

Fastest by average: gzip (0.119028s)
Best p95 latency : br (0.133984s)
```

500 order items 30 times
```bash
./scripts/benchmark-encodings.sh http://lullaby-showing-hangout.ngrok-free.dev/static/500-order-items.json 30
Benchmark target: http://lullaby-showing-hangout.ngrok-free.dev/static/500-order-items.json
Request count per encoding: 30

Running 30 requests for raw (Accept-Encoding: identity)...
Running 30 requests for gzip (Accept-Encoding: gzip)...
Running 30 requests for br (Accept-Encoding: br)...

Encoding        Avg (s)      Min (s)      P95 (s)      Max (s)    Count
--------        -------      -------      -------      -------    -----
raw            0.133581     0.103814     0.202948     0.217923       30
gzip           0.121573     0.110973     0.131754     0.137266       30
br             0.152302     0.109212     0.134789     1.169105       30

Fastest by average: gzip (0.121573s)
Best p95 latency : gzip (0.131754s)
```

### WAN benchmark takeaways

- These WAN benchmarks were executed through an ngrok public tunnel to simulate more realistic internet path latency than localhost-only tests.
- Over ngrok/WAN paths, compression beats raw in average latency for these payloads.
- `gzip` is the most consistent winner across both 100 and 500 item files.
- `br` can be competitive on p95 for smaller payloads, but showed larger outliers for 500 items in this run.
- Large max-latency spikes indicate tunnel/network jitter; run multiple rounds and compare medians/p95 across runs for stronger conclusions.