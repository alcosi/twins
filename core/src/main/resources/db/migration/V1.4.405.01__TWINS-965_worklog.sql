-- Worklog: drop the never-shipped twin_work (init-created, still empty) and create the evolved
-- worklog table from scratch instead of renaming/altering.
-- author_user_id = who entered the log; user_id = who the time is logged for.
-- logged_at = business date the work was done (user-provided); changed_at = system timestamp of last modification.

DROP TABLE IF EXISTS twin_work;

CREATE TABLE IF NOT EXISTS worklog
(
    id             uuid                     NOT NULL,
    twin_id        uuid                     NOT NULL,
    user_id        uuid                     NOT NULL,
    author_user_id uuid                     NOT NULL,
    logged_at      date DEFAULT CURRENT_DATE,
    minutes_spent  integer                  NOT NULL,
    description    text,
    changed_at     timestamp without time zone,
    CONSTRAINT worklog_pk PRIMARY KEY (id),
    -- same cascade as twin_comment: deleting a twin removes its time logs
    CONSTRAINT worklog_twin_id_fk FOREIGN KEY (twin_id) REFERENCES twin (id) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT worklog_user_id_fk FOREIGN KEY (user_id) REFERENCES "user" (id) ON UPDATE CASCADE,
    CONSTRAINT worklog_author_user_id_fk FOREIGN KEY (author_user_id) REFERENCES "user" (id) ON UPDATE CASCADE
);

CREATE INDEX IF NOT EXISTS worklog_twin_id_index ON worklog (twin_id);
CREATE INDEX IF NOT EXISTS worklog_user_id_index ON worklog (user_id);
CREATE INDEX IF NOT EXISTS worklog_author_user_id_index ON worklog (author_user_id);
