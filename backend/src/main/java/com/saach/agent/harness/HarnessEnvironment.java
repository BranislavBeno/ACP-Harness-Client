package com.saach.agent.harness;

import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

/**
 * The environment the harness context runs in: the application's, with a profile's
 * properties replacing every harness property the application configured.
 */
@NullMarked
final class HarnessEnvironment {

    static final String PROFILE_SOURCE = "harnessProfile";

    /** Boot's view over all other sources, which would let hidden keys through. */
    private static final String ATTACHED_SOURCE = "configurationProperties";

    private HarnessEnvironment() {}

    /**
     * @param profile the harness properties to run with, or null to keep the application's
     */
    static ConfigurableEnvironment of(ConfigurableEnvironment application, @Nullable Map<String, Object> profile) {
        StandardEnvironment environment = new StandardEnvironment();
        MutablePropertySources sources = environment.getPropertySources();
        sources.forEach(source -> sources.remove(source.getName()));
        if (profile != null) {
            sources.addLast(new MapPropertySource(PROFILE_SOURCE, profile));
        }
        for (PropertySource<?> source : application.getPropertySources()) {
            if (!source.getName().equals(ATTACHED_SOURCE)) {
                sources.addLast(profile == null ? source : hidingHarnessKeys(source));
            }
        }
        environment.setActiveProfiles(application.getActiveProfiles());
        return environment;
    }

    static PropertySource<?> hidingHarnessKeys(PropertySource<?> source) {
        if (source instanceof SystemEnvironmentPropertySource system) {
            return new SystemEnvironmentPropertySource(system.getName(), withoutHarnessKeys(system.getSource()));
        }
        if (source instanceof MapPropertySource map) {
            return new MapPropertySource(map.getName(), withoutHarnessKeys(map.getSource()));
        }
        if (source instanceof EnumerablePropertySource<?> enumerable) {
            return new EnumerablePropertySource<Object>(enumerable.getName(), enumerable) {
                @Override
                public String[] getPropertyNames() {
                    return java.util.Arrays.stream(enumerable.getPropertyNames())
                            .filter(name -> !HarnessProperties.isHarnessKey(name))
                            .toArray(String[]::new);
                }

                @Override
                public @Nullable Object getProperty(String name) {
                    return HarnessProperties.isHarnessKey(name) ? null : enumerable.getProperty(name);
                }
            };
        }
        PropertySource<?> delegate = source;
        return new PropertySource<Object>(delegate.getName(), delegate) {
            @Override
            public @Nullable Object getProperty(String name) {
                return HarnessProperties.isHarnessKey(name) ? null : delegate.getProperty(name);
            }
        };
    }

    private static Map<String, Object> withoutHarnessKeys(Map<String, Object> values) {
        Map<String, Object> kept = new LinkedHashMap<>();
        values.forEach((key, value) -> {
            if (!HarnessProperties.isHarnessKey(key)) {
                kept.put(key, value);
            }
        });
        return kept;
    }
}
