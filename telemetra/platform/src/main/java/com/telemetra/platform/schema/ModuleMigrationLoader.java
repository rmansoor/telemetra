// SPDX-FileCopyrightText: Copyright Telemetra
// SPDX-License-Identifier: Apache-2.0
package com.telemetra.platform.schema;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a module's migration files from the classpath.
 */
public class ModuleMigrationLoader {

    static final Pattern FILE_NAME = Pattern.compile("V([0-9]+)__([A-Za-z0-9_\\-]+)\\.sql");

    private final ResourcePatternResolver resolver;

    public ModuleMigrationLoader(ClassLoader classLoader) {
        this.resolver = new PathMatchingResourcePatternResolver(classLoader);
    }

    public List<ModuleMigration> load(ModuleSchema schema) {
        String location = trimSlashes(schema.getLocation());
        Resource[] resources;
        try {
            // Every .sql file is matched so that a misnamed file fails loudly instead of being skipped.
            resources = resolver.getResources(ResourcePatternResolver.CLASSPATH_ALL_URL_PREFIX + location + "/*.sql");
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list migrations of module " + schema.getModule() + " in " + location, e);
        }
        List<ModuleMigration> result = new ArrayList<>();
        Map<Integer, String> seen = new HashMap<>();
        for (Resource resource : resources) {
            String fileName = resource.getFilename();
            Matcher m = fileName == null ? null : FILE_NAME.matcher(fileName);
            if (m == null || !m.matches()) {
                throw new IllegalStateException("Migration file " + describe(resource) + " of module " + schema.getModule()
                        + " must be named V<version>__<description>.sql");
            }
            int version = Integer.parseInt(m.group(1));
            String previous = seen.put(version, describe(resource));
            if (previous != null) {
                throw new IllegalStateException("Module " + schema.getModule() + " has two migrations with version " + version
                        + ": " + previous + " and " + describe(resource));
            }
            String script = read(resource);
            result.add(new ModuleMigration(schema.getModule(), schema.getOrder(), version, m.group(2),
                    script, checksum(script), describe(resource)));
        }
        return result;
    }

    static String checksum(String script) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            String normalised = script.replace("\r\n", "\n");
            return HexFormat.of().formatHex(digest.digest(normalised.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String read(Resource resource) {
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + describe(resource), e);
        }
    }

    private static String describe(Resource resource) {
        return resource.getDescription();
    }

    private static String trimSlashes(String location) {
        String l = location;
        while (l.startsWith("/")) {
            l = l.substring(1);
        }
        while (l.endsWith("/")) {
            l = l.substring(0, l.length() - 1);
        }
        return l;
    }

}
