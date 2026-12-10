// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.canonical;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.telemetra.changeplan.model.ChangePlan;
import com.telemetra.changeplan.model.ChangePlanOp;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;

/**
 * Computes {@code planHash}: SHA-256 (lower-case hex) of the RFC 8785 canonical JSON of the plan's title and
 * operations. The hashed document is
 * <pre>
 * {"ops":[{"action":..,"desired":..,"entityId":..,"entityType":..,"expected":..,"ref":..,"refBindings":{..},"seq":0}, ...],
 *  "title":"..."}
 * </pre>
 * Absent (null) fields and empty {@code refBindings} are left out. Server-computed or apply-time fields
 * ({@code patch}, {@code before}, {@code result}) and display-only {@code summary} are not part of the hash, so the
 * hash binds an approval to exactly what will be written.
 */
public final class PlanHasher {

    private static final JsonNodeFactory F = JsonNodeFactory.instance;

    private PlanHasher() {
    }

    public static ObjectNode hashDocument(ChangePlan plan) {
        ObjectNode doc = F.objectNode();
        doc.put("title", plan.getTitle());
        ArrayNode ops = doc.putArray("ops");
        for (ChangePlanOp op : plan.getOps()) {
            ObjectNode o = ops.addObject();
            o.put("seq", op.getSeq());
            if (op.getRef() != null) {
                o.put("ref", op.getRef());
            }
            o.put("action", op.getAction().name());
            o.put("entityType", op.getEntityType().name());
            if (op.getEntityId() != null) {
                o.put("entityId", op.getEntityId().toString());
            }
            putIfPresent(o, "expected", op.getExpected());
            putIfPresent(o, "desired", op.getDesired());
            if (op.getRefBindings() != null && !op.getRefBindings().isEmpty()) {
                ObjectNode b = o.putObject("refBindings");
                for (Map.Entry<String, String> e : op.getRefBindings().entrySet()) {
                    b.put(e.getKey(), e.getValue());
                }
            }
        }
        return doc;
    }

    public static String canonicalJson(ChangePlan plan) {
        return JsonCanonicalizer.canonicalize(hashDocument(plan));
    }

    public static String hash(ChangePlan plan) {
        return sha256Hex(canonicalJson(plan));
    }

    public static String sha256Hex(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void putIfPresent(ObjectNode o, String name, JsonNode value) {
        if (value != null && !value.isNull() && !value.isMissingNode()) {
            o.set(name, value);
        }
    }

}
