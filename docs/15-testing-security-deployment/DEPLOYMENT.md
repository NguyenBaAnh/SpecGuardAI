# Thiết kế triển khai và vận hành

## Local Docker (default)
Client browser -> localhost:5173 (Nginx, cổng container 8080) -> backend:8080 (Spring Boot Java 21) -> db:5432 (PostgreSQL 16), rabbitmq:5672 (worker/broker).
Backend also talks HTTPS to GitHub/Gemini only on user-initiated configured operations. PostgreSQL stores state; RabbitMQ stores durable queue; outbox and leases recover jobs. Local DB/AMQP/management ports bind 127.0.0.1 for troubleshooting.
 
## Deployment profile (chưa chạy, không phải chứng nhận production)
Separate manifest docker-compose.deploy.yml references tested GHCR images and keeps db/rabbitmq/backend unexposed. Port loopback 8081 feeds a separately managed HTTPS ingress (e.g. host Caddy/Nginx). This profile does not provision a VPS, DNS, certificates, TLS or firewall; verify and configure these before public exposure. No cloud accounts requested. If running a local-only deployment demonstration, prefer regular profile.

### Sơ đồ
```mermaid
flowchart LR
    A[Browser] -->|HTTPS| TLS[Host reverse proxy]
    TLS -->|127.0.0.1:8081| UI[Nginx nonroot]
    UI -->|Docker network| BE[Java Spring Boot nonroot]
    BE --> PG[(PostgreSQL 16)]
    BE --> MQ[RabbitMQ]
    MQ --> BE
    BE -->|HTTPS read-only| GH[GitHub]
    BE -->|HTTPS configured only| AI[Gemini]
    PG --> P[pg_data]
    MQ --> R[rabbit_data]
```
The diagram describes the proposed deployment profile; local development has no HTTPS termination. The browser never directly receives DB or Gemini token. The backend transmits authorized diff/spec to Gemini; review repository privacy before enabling LLM.

## Chuẩn bị deploy riêng
1. First complete CI and address security findings. **Do not publish on internet with unsupported runtime branches**. Plan Spring Boot 4.x migration (including Jackson and testing), RabbitMQ supported release and backup/queue upgrade test. 3.5.16 is the last OSS 3.5.x version; 3.13 community support ended 30/09/2024. This patch deliberately does not change existing broker volume major version.
2. Prepare host, Docker Compose plugin, domain, TLS ingress. Only expose 443/80 at ingress; do not expose 5432, 5672, 15672, 8080. Limit SSH to admin network. Use trusted ingress config; forwarded IPs are not trusted by application limiter. Proxy may group users behind one throttle bucket; refine trusted topology for high load.
3. Copy .env.deploy.example to .env.deploy privately. Fill distinct random passwords, 32-byte base64 JWT/encryption keys and admin settings. Choose `DEPLOY_ORIGIN=https://your-controlled-domain` (no slash suffix), released image names from GitHub Packages. For private packages, authenticate GHCR with read:packages PAT or other approved read-only credential; never add credentials to repo. Prefer digest refs over mutable release tags.
4. Run from project root:
```bash
python3 scripts/phase15/validate_deploy_env.py
docker compose --env-file .env.deploy -p specguard-deploy -f docker-compose.deploy.yml config -q
docker compose --env-file .env.deploy -p specguard-deploy -f docker-compose.deploy.yml pull
docker compose --env-file .env.deploy -p specguard-deploy -f docker-compose.deploy.yml up -d --wait --wait-timeout 240
docker compose --env-file .env.deploy -p specguard-deploy -f docker-compose.deploy.yml ps
```
Separate project prefix makes new volumes by default. This is **not** an in-place migration from local DB. For migration, export and restore into an explicitly isolated test deployment, verify encrypted data with corresponding key and maintain access. Never change DB password in .env expecting changed existing database authentication.

5. Example host Caddy configuration (replace domain; install/manage on deployment host, not this compose; check ingress access logs do not retain sensitive reset query values):
```
specguard.example.org {
    reverse_proxy 127.0.0.1:8081
}
```
6. Check HTTPS health, login, Secure + HttpOnly + SameSite cookies, CORS denied, cross-project denial, logs, queue recovery, read-only repository access, test approval and backup restore. LOCAL smoke test supports loopback only; secure cookies require HTTPS browser testing. Set allowlist and configure read-only token. For live Gemini, use only public/authorized code.

## Rollback and recovery
- Before upgrades: run backup-db.ps1 for local existing DB; copy deployment DB via host-managed pg_dump -Fc to private encrypted backup and retain original encryption key via separate controlled storage.
- Record image digest, version and migration state. For rollback set both app image refs to previously tested digests; up -d. If schema changed, test compatible rollback or restore into a clean isolated database first. Phase15 does not add migrations.
- Never delete volumes to fix startup. Test restore in a disposable project; do not restore over active production. A SQL dump is not a verified backup until pg_restore and application smoke succeed. Backup script execution and restore drill remain NOT_RUN.
- Stop normal stack with down without -v. Watch disk, max-size log rotation, connection/queue health, error rate and jobs PENDING/RUNNING. Rate limits are local to instance, not distributed.

## Capability / limitations
Read-only filesystems + unprivileged app containers and tmpfs /tmp; no-new-privileges, dropped caps; DB/broker images retain vendor entrypoint requirements. Docker base images use major/stable tags, not pinned digest; CI scans actual images, but reproducibility and patch review must be enforced for production. Health probe tests application and DB, not Gemini or end-to-end queue. Broker health checked separately at startup.
