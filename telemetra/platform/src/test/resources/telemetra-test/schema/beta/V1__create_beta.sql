--
-- SPDX-FileCopyrightText: Copyright Telemetra
-- SPDX-License-Identifier: Apache-2.0
--

CREATE TABLE IF NOT EXISTS tm_test_beta (id int NOT NULL PRIMARY KEY, name varchar(64));
INSERT INTO tm_test_beta (id, name) VALUES (1, 'from beta');
