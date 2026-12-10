// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.store;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanEvent;
import com.telemetra.changeplan.model.ChangePlanEventType;
import com.telemetra.changeplan.model.ChangePlanOp;
import com.telemetra.changeplan.model.ChangePlanState;
import com.telemetra.changeplan.model.ChangesMade;
import com.telemetra.changeplan.model.OpAction;
import com.telemetra.changeplan.model.PlanEntityType;
import com.telemetra.changeplan.model.PlanOrigin;
import com.telemetra.changeplan.model.RiskClass;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.thingsboard.common.util.JacksonUtil;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * PostgreSQL implementation over the tables created by {@code V1__create_change_plans.sql}.
 */
public class JdbcChangePlanStore implements ChangePlanStore {

    private static final String PLAN_COLUMNS = "id, tenant_id, customer_id, title, summary, origin, client_name, client_version, "
            + "agent_key_id, ai_model_id, conversation_id, source_ref, proposed_by, state, plan_hash, risk, approval_required, "
            + "changes_made, applied_by, applied_at, rollback_of, rolled_back_by, created_time, updated_time, submitted_time, version";

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public JdbcChangePlanStore(DataSource dataSource) {
        this.jdbc = new JdbcTemplate(dataSource);
        this.tx = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    @Override
    public void insert(ChangePlan p, ChangePlanEvent... events) {
        tx.executeWithoutResult(status -> {
            jdbc.update("INSERT INTO telemetra_change_plan (" + PLAN_COLUMNS + ") VALUES "
                            + "(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    p.getId(), p.getTenantId(), p.getCustomerId(), p.getTitle(), p.getSummary(), name(p.getOrigin()),
                    p.getClientName(), p.getClientVersion(), p.getAgentKeyId(), p.getAiModelId(), p.getConversationId(),
                    json(p.getSourceRef()), p.getProposedBy(), name(p.getState()), p.getPlanHash(), name(p.getRisk()),
                    p.isApprovalRequired(), name(p.getChangesMade()), p.getAppliedBy(), p.getAppliedAt(), p.getRollbackOf(),
                    p.getRolledBackBy(), p.getCreatedTime(), p.getUpdatedTime(), p.getSubmittedTime(), p.getVersion());
            insertOps(p.getId(), p.getOps());
            for (ChangePlanEvent event : events) {
                insertEvent(event);
            }
        });
    }

    @Override
    public Optional<ChangePlan> find(UUID tenantId, UUID planId) {
        List<ChangePlan> plans = jdbc.query("SELECT " + PLAN_COLUMNS + " FROM telemetra_change_plan WHERE tenant_id = ? AND id = ?",
                PLAN_MAPPER, tenantId, planId);
        if (plans.isEmpty()) {
            return Optional.empty();
        }
        ChangePlan plan = plans.get(0);
        plan.setOps(jdbc.query("SELECT seq, ref, action, entity_type, entity_id, expected, desired, ref_bindings, patch, before, result "
                + "FROM telemetra_change_plan_op WHERE plan_id = ? ORDER BY seq", OP_MAPPER, planId));
        return Optional.of(plan);
    }

    @Override
    public boolean replaceDraft(ChangePlan p, long expectedVersion, ChangePlanEvent event) {
        Boolean done = tx.execute(status -> {
            int n = jdbc.update("UPDATE telemetra_change_plan SET title = ?, summary = ?, source_ref = CAST(? AS jsonb), "
                            + "updated_time = ?, version = version + 1 "
                            + "WHERE tenant_id = ? AND id = ? AND state = 'DRAFT' AND version = ?",
                    p.getTitle(), p.getSummary(), json(p.getSourceRef()), p.getUpdatedTime(), p.getTenantId(), p.getId(), expectedVersion);
            if (n == 0) {
                return false;
            }
            jdbc.update("DELETE FROM telemetra_change_plan_op WHERE plan_id = ?", p.getId());
            insertOps(p.getId(), p.getOps());
            insertEvent(event);
            return true;
        });
        return Boolean.TRUE.equals(done);
    }

    @Override
    public boolean submitDraft(UUID tenantId, UUID planId, long expectedVersion, String planHash, long submittedTime,
                               ChangePlanEvent event) {
        Boolean done = tx.execute(status -> {
            int n = jdbc.update("UPDATE telemetra_change_plan SET state = 'PROPOSED', plan_hash = ?, submitted_time = ?, "
                            + "updated_time = ?, version = version + 1 "
                            + "WHERE tenant_id = ? AND id = ? AND state = 'DRAFT' AND version = ?",
                    planHash, submittedTime, submittedTime, tenantId, planId, expectedVersion);
            if (n == 0) {
                return false;
            }
            insertEvent(event);
            return true;
        });
        return Boolean.TRUE.equals(done);
    }

    @Override
    public List<ChangePlanEvent> findEvents(UUID tenantId, UUID planId) {
        return jdbc.query("SELECT seq, plan_id, tenant_id, type, created_time, actor_user_id, actor_agent_key_id, details "
                + "FROM telemetra_change_plan_event WHERE tenant_id = ? AND plan_id = ? ORDER BY seq", EVENT_MAPPER, tenantId, planId);
    }

    private void insertOps(UUID planId, List<ChangePlanOp> ops) {
        if (ops == null || ops.isEmpty()) {
            return;
        }
        List<Object[]> rows = new ArrayList<>(ops.size());
        for (ChangePlanOp op : ops) {
            rows.add(new Object[]{planId, op.getSeq(), op.getRef(), op.getAction().name(), op.getEntityType().name(), op.getEntityId(),
                    json(op.getExpected()), json(op.getDesired()),
                    op.getRefBindings() == null || op.getRefBindings().isEmpty() ? null : JacksonUtil.toString(op.getRefBindings()),
                    json(op.getPatch()), json(op.getBefore()), json(op.getResult())});
        }
        jdbc.batchUpdate("INSERT INTO telemetra_change_plan_op (plan_id, seq, ref, action, entity_type, entity_id, expected, desired, "
                + "ref_bindings, patch, before, result) VALUES (?, ?, ?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb), "
                + "CAST(? AS jsonb), CAST(? AS jsonb), CAST(? AS jsonb))", rows);
    }

    private void insertEvent(ChangePlanEvent e) {
        jdbc.update("INSERT INTO telemetra_change_plan_event (plan_id, tenant_id, type, created_time, actor_user_id, actor_agent_key_id, "
                        + "details) VALUES (?, ?, ?, ?, ?, ?, CAST(? AS jsonb))",
                e.getPlanId(), e.getTenantId(), e.getType().name(), e.getCreatedTime(), e.getActorUserId(), e.getActorAgentKeyId(),
                json(e.getDetails()));
    }

    private static final RowMapper<ChangePlan> PLAN_MAPPER = (rs, i) -> {
        ChangePlan p = new ChangePlan();
        p.setId(rs.getObject("id", UUID.class));
        p.setTenantId(rs.getObject("tenant_id", UUID.class));
        p.setCustomerId(rs.getObject("customer_id", UUID.class));
        p.setTitle(rs.getString("title"));
        p.setSummary(rs.getString("summary"));
        p.setOrigin(PlanOrigin.valueOf(rs.getString("origin")));
        p.setClientName(rs.getString("client_name"));
        p.setClientVersion(rs.getString("client_version"));
        p.setAgentKeyId(rs.getObject("agent_key_id", UUID.class));
        p.setAiModelId(rs.getString("ai_model_id"));
        p.setConversationId(rs.getString("conversation_id"));
        p.setSourceRef(node(rs, "source_ref"));
        p.setProposedBy(rs.getObject("proposed_by", UUID.class));
        p.setState(ChangePlanState.valueOf(rs.getString("state")));
        p.setPlanHash(rs.getString("plan_hash"));
        p.setRisk(rs.getString("risk") == null ? null : RiskClass.valueOf(rs.getString("risk")));
        p.setApprovalRequired(rs.getBoolean("approval_required"));
        p.setChangesMade(rs.getString("changes_made") == null ? null : ChangesMade.valueOf(rs.getString("changes_made")));
        p.setAppliedBy(rs.getObject("applied_by", UUID.class));
        p.setAppliedAt(rs.getObject("applied_at", Long.class));
        p.setRollbackOf(rs.getObject("rollback_of", UUID.class));
        p.setRolledBackBy(rs.getObject("rolled_back_by", UUID.class));
        p.setCreatedTime(rs.getLong("created_time"));
        p.setUpdatedTime(rs.getLong("updated_time"));
        p.setSubmittedTime(rs.getObject("submitted_time", Long.class));
        p.setVersion(rs.getLong("version"));
        return p;
    };

    private static final RowMapper<ChangePlanOp> OP_MAPPER = (rs, i) -> {
        ChangePlanOp op = new ChangePlanOp();
        op.setSeq(rs.getInt("seq"));
        op.setRef(rs.getString("ref"));
        op.setAction(OpAction.valueOf(rs.getString("action")));
        op.setEntityType(PlanEntityType.valueOf(rs.getString("entity_type")));
        op.setEntityId(rs.getObject("entity_id", UUID.class));
        op.setExpected(node(rs, "expected"));
        op.setDesired(node(rs, "desired"));
        JsonNode bindings = node(rs, "ref_bindings");
        Map<String, String> refBindings = new LinkedHashMap<>();
        if (bindings instanceof ObjectNode o) {
            o.fields().forEachRemaining(e -> refBindings.put(e.getKey(), e.getValue().asText()));
        }
        op.setRefBindings(refBindings);
        op.setPatch(node(rs, "patch"));
        op.setBefore(node(rs, "before"));
        op.setResult(node(rs, "result"));
        return op;
    };

    private static final RowMapper<ChangePlanEvent> EVENT_MAPPER = (rs, i) -> new ChangePlanEvent(
            rs.getLong("seq"), rs.getObject("plan_id", UUID.class), rs.getObject("tenant_id", UUID.class),
            ChangePlanEventType.valueOf(rs.getString("type")), rs.getLong("created_time"),
            rs.getObject("actor_user_id", UUID.class), rs.getObject("actor_agent_key_id", UUID.class), node(rs, "details"));

    private static JsonNode node(ResultSet rs, String column) throws SQLException {
        String text = rs.getString(column);
        return text == null ? null : JacksonUtil.toJsonNode(text);
    }

    private static String json(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode() ? null : JacksonUtil.toString(node);
    }

    private static String name(Enum<?> e) {
        return e == null ? null : e.name();
    }

}
