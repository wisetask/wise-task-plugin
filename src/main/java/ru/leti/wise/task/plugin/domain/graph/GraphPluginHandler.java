package ru.leti.wise.task.plugin.domain.graph;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.Plugin;
import ru.leti.wise.task.plugin.error.PluginExecutionException;
import ru.leti.wise.task.plugin.graph.GraphCharacteristic;
import ru.leti.wise.task.plugin.graph.GraphProperty;
import ru.leti.wise.task.plugin.graph.NewGraphConstruction;
import ru.leti.wise.task.plugin.mapper.GraphMapper;

import java.util.ArrayList;
import java.util.List;

import static java.lang.String.valueOf;

@Slf4j
@Component
@RequiredArgsConstructor
public class GraphPluginHandler {

    private final GraphMapper graphMapper;

    public List<String> run(
            Plugin plugin,
            List<GraphOuterClass.Graph> grpcGraphs
    ) {
        var pluginName = plugin == null ? "null" : plugin.getClass().getSimpleName();
        log.debug("Running plugin on graphs: plugin={}, graphs={}", plugin, grpcGraphs);
        var graphs = grpcGraphs.stream().map(graphMapper::toGraph).iterator();
        try {
            var results = new ArrayList<String>();
            while (graphs.hasNext()) {
                switch (plugin) {
                    case GraphProperty p -> results.add(valueOf(p.run(graphs.next())));
                    case GraphCharacteristic p -> results.add(valueOf(p.run(graphs.next())));
                    case NewGraphConstruction p -> results.add(valueOf(p.run(graphs.next(), graphs.next())));
                    case null, default -> throw new IllegalStateException("Unexpected value: " + plugin);
                }
            }

            log.debug("Running plugin on graphs finished: plugin={}, graphId={}, result={}",
                    pluginName,
                    grpcGraphs,
                    results
            );
            return results;
        } catch (Exception e) {
            log.warn("Running plugin on graph failed: plugin={}, graphs={}, reason={}",
                    pluginName, grpcGraphs, e.getMessage());
            throw new PluginExecutionException(e.getMessage());
        }
    }
}
