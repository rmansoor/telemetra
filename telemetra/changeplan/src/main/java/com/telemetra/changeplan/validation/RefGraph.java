// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.validation;

import com.telemetra.changeplan.model.ChangePlanOp;
import com.telemetra.changeplan.model.OpAction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Checks the references between the operations of a plan: every {@code ref} is unique and well formed, every
 * {@code refBindings} value names an existing {@code ref} of another operation, and the operations' references
 * have no cycle (an operation cannot need its own ID, directly or through others, before it exists).
 */
public final class RefGraph {

    public static final int MAX_REF_LENGTH = 64;
    private static final Pattern REF = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._\\-]*");
    private static final Pattern POINTER = Pattern.compile("(/([^~/]|~[01])*)+");

    private RefGraph() {
    }

    /**
     * @return for each operation index, the indexes of the operations it references
     * @throws InvalidRefException with the reason
     */
    public static List<Set<Integer>> validate(List<ChangePlanOp> ops) {
        Map<String, Integer> byRef = new HashMap<>();
        for (int i = 0; i < ops.size(); i++) {
            String ref = ops.get(i).getRef();
            if (ref == null) {
                continue;
            }
            if (ref.length() > MAX_REF_LENGTH || !REF.matcher(ref).matches()) {
                throw new InvalidRefException("ops[" + i + "]: ref '" + ref + "' must be 1-" + MAX_REF_LENGTH
                        + " letters, digits, '.', '_' or '-', starting with a letter or digit");
            }
            Integer previous = byRef.putIfAbsent(ref, i);
            if (previous != null) {
                throw new InvalidRefException("Duplicate ref '" + ref + "' in ops[" + previous + "] and ops[" + i + "]");
            }
        }
        List<Set<Integer>> edges = new ArrayList<>(ops.size());
        for (int i = 0; i < ops.size(); i++) {
            Set<Integer> targets = new LinkedHashSet<>();
            Map<String, String> bindings = ops.get(i).getRefBindings();
            if (bindings != null) {
                for (Map.Entry<String, String> b : bindings.entrySet()) {
                    String pointer = b.getKey();
                    if (pointer == null || !POINTER.matcher(pointer).matches()) {
                        throw new InvalidRefException("ops[" + i + "]: refBindings key '" + pointer + "' is not a JSON Pointer");
                    }
                    Integer target = b.getValue() == null ? null : byRef.get(b.getValue());
                    if (target == null) {
                        throw new InvalidRefException("ops[" + i + "]: refBindings " + pointer + " names unknown ref '" + b.getValue() + "'");
                    }
                    if (ops.get(target).getAction() == OpAction.DELETE) {
                        throw new InvalidRefException("ops[" + i + "]: refBindings " + pointer + " names ref '" + b.getValue()
                                + "' of a DELETE operation");
                    }
                    targets.add(target);
                }
            }
            edges.add(targets);
        }
        List<Integer> cycle = findCycle(edges);
        if (cycle != null) {
            StringBuilder sb = new StringBuilder("Reference cycle: ");
            for (int k = 0; k < cycle.size(); k++) {
                if (k > 0) {
                    sb.append(" -> ");
                }
                int idx = cycle.get(k);
                String ref = ops.get(idx).getRef();
                sb.append(ref != null ? ref : "ops[" + idx + "]");
            }
            throw new InvalidRefException(sb.toString());
        }
        return edges;
    }

    /** Iterative-free DFS is fine: plans have at most a few hundred operations. */
    private static List<Integer> findCycle(List<Set<Integer>> edges) {
        int n = edges.size();
        int[] color = new int[n]; // 0 white, 1 on stack, 2 done
        int[] parent = new int[n];
        for (int s = 0; s < n; s++) {
            if (color[s] == 0) {
                List<Integer> c = dfs(s, edges, color, parent);
                if (c != null) {
                    return c;
                }
            }
        }
        return null;
    }

    private static List<Integer> dfs(int u, List<Set<Integer>> edges, int[] color, int[] parent) {
        color[u] = 1;
        for (int v : edges.get(u)) {
            if (color[v] == 1) {
                List<Integer> cycle = new ArrayList<>();
                cycle.add(v);
                for (int w = u; w != v; w = parent[w]) {
                    cycle.add(1, w);
                }
                cycle.add(v);
                return cycle;
            }
            if (color[v] == 0) {
                parent[v] = u;
                List<Integer> c = dfs(v, edges, color, parent);
                if (c != null) {
                    return c;
                }
            }
        }
        color[u] = 2;
        return null;
    }

    public static class InvalidRefException extends RuntimeException {

        public InvalidRefException(String message) {
            super(message);
        }

    }

}
