# Storage architecture & deployment

Souq Sayarat uses **two storage tiers**, each suited to what it holds:

| Tier | Holds | Local (dev) | Production |
|------|-------|-------------|------------|
| **Relational DB** (Postgres) | Structured rows — dealers, listings, saved listings, conversations, messages, search history, and image **metadata** (storage key, content type, order) | `postgres:16` in `docker-compose.yml` | Managed Postgres |
| **Object storage** (S3-compatible) | Image **binaries** (the actual JPEG/PNG/WebP bytes) | MinIO in `docker-compose.yml` | Any S3-compatible provider |

**Why two tiers, not one.** Large binary blobs don't belong in relational rows — it bloats the DB, slows backups, and makes serving images expensive. Object storage is purpose-built for blobs: it stores them cheaply, serves them directly over HTTP (a CDN can sit in front), and scales independently of the database. Postgres keeps only the small **key + metadata** row that points at each object. This is already how the app is built — the code is provider-agnostic; deployment is a matter of configuration.

## How images flow

1. `POST /api/listings/{id}/images` → `ImageStorageService.upload()` puts the bytes in the bucket under key `listings/{listingId}/{uuid}.{ext}` and returns the key.
2. The key (not the bytes) is saved in Postgres as a `ListingImage` row.
3. `ImageStorageService.publicUrl(key)` = `storage.s3.public-base-url` + `/` + key — the URL clients load the image from.

The S3 client, its endpoint, and credentials live in `StorageConfig` / `StorageProperties`, driven entirely by the `storage.s3.*` properties. Nothing in the storage layer is MinIO-specific except the optional startup bootstrap (below).

## Configuration

All secrets/endpoints are externalized as environment variables with local-dev defaults, so **local development needs zero setup** (`docker compose up` + run the app) and **production is a set of env vars** — no code or committed-file edits. See [`.env.example`](../.env.example) for the full list.

Object-storage variables:

| Env var | Meaning |
|---------|---------|
| `STORAGE_S3_ENDPOINT` | Provider's S3 API endpoint |
| `STORAGE_S3_REGION` | Provider's region string |
| `STORAGE_S3_BUCKET` | Bucket name (pre-create it in production) |
| `STORAGE_S3_ACCESS_KEY` / `STORAGE_S3_SECRET_KEY` | Provider credentials |
| `STORAGE_S3_PUBLIC_BASE_URL` | Public base URL images are served from (bucket URL, or a CDN in front) |
| `STORAGE_S3_AUTO_CREATE_BUCKET` | `true` locally (MinIO); **`false` in production** |

## Deploying against a real object-storage provider

Any S3-compatible provider works — e.g. **Hetzner Object Storage, Contabo, Backblaze B2, Cloudflare R2, or AWS S3**. Path-style addressing is used (`forcePathStyle(true)`), which all of these support.

1. Create a bucket in the provider console and an access key / secret pair scoped to it.
2. Make the bucket's objects publicly readable via the provider (or put a CDN in front and point `STORAGE_S3_PUBLIC_BASE_URL` at the CDN).
3. Set the env vars — for example:
   ```
   STORAGE_S3_ENDPOINT=https://s3.eu-central-1.example.com
   STORAGE_S3_REGION=eu-central-1
   STORAGE_S3_BUCKET=souq-sayarat-images
   STORAGE_S3_ACCESS_KEY=<provider access key>
   STORAGE_S3_SECRET_KEY=<provider secret key>
   STORAGE_S3_PUBLIC_BASE_URL=https://souq-sayarat-images.s3.eu-central-1.example.com
   STORAGE_S3_AUTO_CREATE_BUCKET=false
   ```
4. Deploy. That's the whole switch — no code change.

### Why `AUTO_CREATE_BUCKET=false` in production

Locally, MinIO starts empty, so on startup the app creates the bucket and applies an anonymous public-read policy — convenient for dev. Real providers (AWS S3 especially, via Block Public Access) reject anonymous bucket policies by default, so that bootstrap doesn't belong in production. With the flag off, the app skips it entirely and trusts the bucket you pre-created. (Even with it on, a rejected policy is now logged as a warning rather than crashing startup.)
