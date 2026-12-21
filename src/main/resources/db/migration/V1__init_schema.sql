CREATE TABLE projects (
    id              UUID PRIMARY KEY,
    name            VARCHAR(100) NOT NULL,
    subdomain       VARCHAR(63)  NOT NULL UNIQUE,
    repo_url        VARCHAR(255) NOT NULL,
    branch          VARCHAR(100) NOT NULL DEFAULT 'main',
    runtime_type    VARCHAR(30)  NOT NULL,
    container_port  INT          NOT NULL DEFAULT 3000,
    active_container_id VARCHAR(128),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE TABLE deployments (
    id              UUID PRIMARY KEY,
    project_id      UUID         NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    status          VARCHAR(30)  NOT NULL,
    image_tag       VARCHAR(150),
    container_id    VARCHAR(128),
    error_message   TEXT,
    started_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    finished_at     TIMESTAMPTZ
);

CREATE INDEX idx_deployments_project_id ON deployments(project_id);