package ru.leti.wise.task.plugin.domain.graph.internal;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.Plugin;
import ru.leti.wise.task.plugin.domain.PluginEntity;
import ru.leti.wise.task.plugin.domain.graph.GraphPluginHandler;
import ru.leti.wise.task.plugin.graph.GraphPlugin;

import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class InternalPluginService {

    private final Map<String, Plugin> plugins;
    private final GraphPluginHandler graphPluginHandler;

    public List<String> run(PluginEntity plugin, List<GraphOuterClass.Graph> graphs) {
        var pluginName = plugin.getBeanName();
        log.debug("Running internal plugin: pluginId={}, beanName={}", plugin.getId(), pluginName);
        if (findPlugin(pluginName) instanceof GraphPlugin p) {
            var results = graphPluginHandler.run(p, graphs);
            log.debug("Internal plugin finished: pluginId={}, beanName={}, results={}",
                    plugin.getId(), pluginName, results);
            return results;
        } else {
            log.warn("Internal plugin bean not found: pluginId={}, beanName={}, availableBeans={}",
                    plugin.getId(), pluginName, plugins.keySet());
            throw new IllegalStateException("Unexpected value: " + plugins.get(pluginName));
        }
    }

    public String run(PluginEntity plugin, GraphOuterClass.Graph graph, GraphOuterClass.Graph otherGraph) {
        var pluginName = plugin.getBeanName();
        log.debug("Running internal plugin: pluginId={}, beanName={}", plugin.getId(), pluginName);
        if (findPlugin(pluginName) instanceof GraphPlugin p) {
            var result = graphPluginHandler.run(p, graph, otherGraph);
            log.debug("Internal plugin finished: pluginId={}, beanName={}, result={}",
                    plugin.getId(), pluginName, result);
            return result;
        } else {
            log.warn("Internal plugin bean not found: pluginId={}, beanName={}, availableBeans={}",
                    plugin.getId(), pluginName, plugins.keySet());
            throw new IllegalStateException("Unexpected value: " + plugins.get(pluginName));
        }
    }

    private Plugin findPlugin(String pluginName) {
        var plugin = plugins.get(pluginName);
        if (plugin != null || pluginName == null) {
            return plugin;
        }
        return plugins.entrySet().stream()
                .filter(entry -> entry.getKey().equalsIgnoreCase(pluginName))
                .map(Map.Entry::getValue)
                .findFirst()
                .orElse(null);
    }
}
