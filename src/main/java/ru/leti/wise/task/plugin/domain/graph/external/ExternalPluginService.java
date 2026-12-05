package ru.leti.wise.task.plugin.domain.graph.external;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.domain.PluginEntity;
import ru.leti.wise.task.plugin.helper.JarExecutor;
import ru.leti.wise.task.plugin.mapper.GraphMapper;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExternalPluginService {
    private final GraphMapper graphMapper;
    private final JarExecutor jarExecutor;

    public List<String> run(PluginEntity plugin, List<GraphOuterClass.Graph> graphs) {
        log.debug("Running external plugin: pluginId={}, pluginClass={}, graphs={}",
                plugin.getId(), plugin.getJarName(), graphs);
        var startTime = System.nanoTime();
        try {
            var results = jarExecutor.executeGraphs(plugin, graphs);
            log.debug("External plugin finished: pluginId={}, results={}, duration={} ms",
                    plugin.getId(), results, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startTime));
            return results;
        } catch (RuntimeException e) {
            log.warn("External plugin failed: pluginId={}, pluginClass={}, duration={} ms, reason={}",
                    plugin.getId(), plugin.getJarName(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startTime), e.getMessage());
            throw e;
        }
    }

    public String run(PluginEntity plugin, GraphOuterClass.Graph graphGrpc, GraphOuterClass.Graph otherGraphGrpc) {
        var graph = graphMapper.toGraph(graphGrpc);
        var otherGraph = graphMapper.toGraph(otherGraphGrpc);
        log.debug("Running external plugin: pluginId={}, pluginClass={}, graph={}  otherGraph={}",
                plugin.getId(), plugin.getJarName(), graph, otherGraph);

        var startTime = System.nanoTime();
        try {
            var result = jarExecutor.executeJar(plugin, graph, otherGraph);
            log.debug("External plugin finished: pluginId={}, results={}, duration={} ms",
                    plugin.getId(), result, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startTime));
            return result;
        } catch (RuntimeException e) {
            log.warn("External plugin failed: pluginId={}, pluginClass={}, duration={} ms, reason={}",
                    plugin.getId(), plugin.getJarName(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startTime), e.getMessage());
            throw e;
        }
    }
}
