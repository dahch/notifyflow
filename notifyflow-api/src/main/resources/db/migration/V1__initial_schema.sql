CREATE TABLE tenants (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name        VARCHAR(100) NOT NULL UNIQUE,
    api_key     VARCHAR(64)  NOT NULL UNIQUE,
    active      BOOLEAN NOT NULL DEFAULT true,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE inbound_sources (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID NOT NULL REFERENCES tenants(id),
    platform    VARCHAR(50) NOT NULL,
    name        VARCHAR(100) NOT NULL,
    config      JSONB NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT true,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(tenant_id, platform, name)
);

CREATE TABLE channels (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   UUID NOT NULL REFERENCES tenants(id),
    name        VARCHAR(100) NOT NULL,
    type        VARCHAR(20) NOT NULL CHECK (type IN ('EMAIL','WEBHOOK','SLACK','TEAMS','DISCORD','SMS')),
    provider    VARCHAR(30),
    config      JSONB NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT true,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE(tenant_id, name)
);

CREATE TABLE notification_rules (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    name            VARCHAR(100) NOT NULL,
    event_type      VARCHAR(100) NOT NULL,
    conditions      JSONB,
    channel_ids     UUID[] NOT NULL,
    template        TEXT,
    priority        INT NOT NULL DEFAULT 0,
    active          BOOLEAN NOT NULL DEFAULT true,
    schedule_tz     VARCHAR(50),
    schedule_days   INT[],
    schedule_from   TIME,
    schedule_until  TIME,
    rate_limit_max  INT,
    rate_limit_per  INTERVAL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE notification_log (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id       UUID NOT NULL REFERENCES tenants(id),
    rule_id         UUID REFERENCES notification_rules(id),
    channel_id      UUID REFERENCES channels(id),
    event_id        VARCHAR(100) NOT NULL,
    event_type      VARCHAR(100) NOT NULL,
    source_platform VARCHAR(50),
    status          VARCHAR(20) NOT NULL CHECK (status IN (
                        'PENDING','SENT','FAILED','RETRYING',
                        'SCHEDULED','DUPLICATE','DLQ'
                    )),
    attempt         INT NOT NULL DEFAULT 1,
    error_message   TEXT,
    payload         JSONB NOT NULL,
    raw_payload     JSONB,
    dispatched_at   TIMESTAMPTZ,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_notif_log_tenant_status   ON notification_log(tenant_id, status);
CREATE INDEX idx_notif_log_event_id        ON notification_log(event_id);
CREATE INDEX idx_notif_log_created_at      ON notification_log(created_at DESC);
CREATE INDEX idx_notif_log_source_platform ON notification_log(source_platform);
CREATE INDEX idx_rules_tenant_event_type   ON notification_rules(tenant_id, event_type);
