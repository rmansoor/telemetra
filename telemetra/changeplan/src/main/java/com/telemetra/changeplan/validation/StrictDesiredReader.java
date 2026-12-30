// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.changeplan.validation;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.deser.DeserializationProblemHandler;
import com.fasterxml.jackson.databind.exc.UnrecognizedPropertyException;
import com.fasterxml.jackson.databind.introspect.BeanPropertyDefinition;
import com.telemetra.changeplan.model.PlanEntityType;
import org.thingsboard.common.util.JacksonUtil;
import org.thingsboard.server.common.data.Customer;
import org.thingsboard.server.common.data.Dashboard;
import org.thingsboard.server.common.data.Device;
import org.thingsboard.server.common.data.DeviceProfile;
import org.thingsboard.server.common.data.asset.Asset;
import org.thingsboard.server.common.data.asset.AssetProfile;
import org.thingsboard.server.common.data.cf.AlarmRuleDefinition;
import org.thingsboard.server.common.data.cf.CalculatedField;
import org.thingsboard.server.common.data.relation.EntityRelation;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Validates {@code desired} JSON by strict deserialization into the platform's own {@code common/data} classes
 * (spec: "validated by strict deserialization into our common/data classes"). A field the class does not know,
 * at any depth, is an error.
 * <p>
 * Read-only properties that the platform's REST API itself returns (getter-only, such as computed names) are
 * tolerated and ignored, so JSON read from the API can be sent back as {@code desired}.
 */
public final class StrictDesiredReader {

    private static final Map<Class<?>, Set<String>> READ_ONLY_NAMES = new ConcurrentHashMap<>();

    private static final ObjectMapper STRICT = JacksonUtil.OBJECT_MAPPER.copy()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .addHandler(new ReadOnlyPropertyTolerance());

    private StrictDesiredReader() {
    }

    public static Class<?> desiredClass(PlanEntityType type) {
        return switch (type) {
            case DEVICE_PROFILE -> DeviceProfile.class;
            case ASSET_PROFILE -> AssetProfile.class;
            case RULE_CHAIN -> RuleChainDesired.class;
            case CALCULATED_FIELD -> CalculatedField.class;
            case ALARM_RULE -> AlarmRuleDefinition.class;
            case DASHBOARD -> Dashboard.class;
            case DEVICE -> Device.class;
            case ASSET -> Asset.class;
            case CUSTOMER -> Customer.class;
            case RELATION -> EntityRelation.class;
            case ATTRIBUTES -> AttributesDesired.class;
            case DASHBOARD_ASSIGNMENT -> DashboardAssignmentDesired.class;
        };
    }

    /**
     * @throws InvalidDesiredException with a short reason naming the JSON path
     */
    public static Object read(PlanEntityType type, JsonNode desired) {
        try {
            return STRICT.treeToValue(desired, desiredClass(type));
        } catch (UnrecognizedPropertyException e) {
            throw new InvalidDesiredException("unknown field '" + e.getPropertyName() + "' at " + path(e, true));
        } catch (JsonMappingException e) {
            throw new InvalidDesiredException("invalid value at " + path(e, false) + ": " + firstLine(e.getOriginalMessage()));
        } catch (JsonProcessingException | IllegalArgumentException e) {
            throw new InvalidDesiredException(firstLine(e.getMessage()));
        }
    }

    private static String path(JsonMappingException e, boolean parentOnly) {
        StringBuilder sb = new StringBuilder();
        var refs = e.getPath();
        int n = parentOnly ? refs.size() - 1 : refs.size();
        for (int i = 0; i < n; i++) {
            JsonMappingException.Reference r = refs.get(i);
            sb.append('/');
            sb.append(r.getFieldName() != null ? r.getFieldName() : String.valueOf(r.getIndex()));
        }
        return sb.length() == 0 ? "/" : sb.toString();
    }

    private static String firstLine(String message) {
        if (message == null) {
            return "invalid JSON";
        }
        int nl = message.indexOf('\n');
        String s = nl >= 0 ? message.substring(0, nl) : message;
        return s.length() > 300 ? s.substring(0, 300) + "..." : s;
    }

    static Set<String> readOnlyNames(Class<?> cls) {
        return READ_ONLY_NAMES.computeIfAbsent(cls, c -> {
            ObjectMapper m = JacksonUtil.OBJECT_MAPPER;
            return m.getSerializationConfig().introspect(m.constructType(c)).findProperties().stream()
                    .filter(BeanPropertyDefinition::couldSerialize)
                    .map(BeanPropertyDefinition::getName)
                    .collect(Collectors.toUnmodifiableSet());
        });
    }

    /**
     * Skips properties the class would itself serialize (read-only getters); everything else stays an error.
     */
    private static final class ReadOnlyPropertyTolerance extends DeserializationProblemHandler {

        @Override
        public boolean handleUnknownProperty(DeserializationContext ctxt, JsonParser p, JsonDeserializer<?> deserializer,
                                             Object beanOrClass, String propertyName) throws IOException {
            Class<?> cls = beanOrClass instanceof Class<?> c ? c : beanOrClass.getClass();
            if (readOnlyNames(cls).contains(propertyName)) {
                p.skipChildren();
                return true;
            }
            return false;
        }

    }

    public static class InvalidDesiredException extends RuntimeException {

        public InvalidDesiredException(String message) {
            super(message);
        }

    }

}
