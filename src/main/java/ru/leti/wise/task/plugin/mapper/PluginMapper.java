package ru.leti.wise.task.plugin.mapper;

import com.google.protobuf.Timestamp;
import org.mapstruct.*;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.plugin.PluginOuterClass.Plugin;
import ru.leti.wise.task.plugin.domain.GraphType;
import ru.leti.wise.task.plugin.domain.PluginEntity;
import ru.leti.wise.task.plugin.domain.PluginType;

import java.time.Instant;
import java.util.List;
import java.util.Base64;


@Mapper(componentModel = "spring", nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS)
public interface PluginMapper {


    @Mapping(target = "file", source = "file", ignore = true)
    Plugin pluginEntityToPlugin(PluginEntity plugin);

    @Mapping(target = "file", source = "file", qualifiedByName = "jarMapping")
    @ValueMapping(source = "UNRECOGNIZED", target = MappingConstants.NULL)
    PluginEntity pluginToPluginEntity(Plugin plugin);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "file", ignore = true)
    @Mapping(target = "jarName", ignore = true)
    void updatePlugin(PluginEntity newPlugin, @MappingTarget PluginEntity oldPlugin);

    List<Plugin> pluginEntitiesToPlugins(List<PluginEntity> plugins);

    default PluginOuterClass.PluginType toPluginType(PluginType pluginType) {
        return PluginOuterClass.PluginType.valueOf(pluginType.name());
    }

    default PluginOuterClass.GraphType toGraphType(GraphType graphType) {
        return PluginOuterClass.GraphType.valueOf(graphType.name());
    }

    @Condition
    default boolean isNotEmpty(String value) {
        return value != null && !value.isEmpty();
    }

    @Named("jarMapping")
    default byte[] toByteArray(String base64) {
        if (base64.isBlank()) {
            return null;
        }
        return Base64.getDecoder().decode(base64);
    }

    default Timestamp map(Instant instant) {
        if (instant == null) {
            return null;
        }
        return Timestamp.newBuilder()
                .setSeconds(instant.getEpochSecond())
                .setNanos(instant.getNano())
                .build();
    }

    default Instant map(Timestamp timestamp) {
        if (timestamp == null) {
            return null;
        }
        return Instant.ofEpochSecond(timestamp.getSeconds(), timestamp.getNanos());
    }
}
