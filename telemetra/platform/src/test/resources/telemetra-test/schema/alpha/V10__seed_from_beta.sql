--
-- SPDX-FileCopyrightText: Copyright Telemetra
-- SPDX-License-Identifier: Apache-2.0
--

INSERT INTO tm_test_alpha (id, name) VALUES (1, (SELECT name FROM tm_test_beta WHERE id = 1));
