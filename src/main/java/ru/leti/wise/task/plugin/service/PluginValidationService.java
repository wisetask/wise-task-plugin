package ru.leti.wise.task.plugin.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.PluginOuterClass;
import ru.leti.wise.task.plugin.domain.GraphType;
import ru.leti.wise.task.plugin.domain.PluginEntity;
import ru.leti.wise.task.plugin.domain.graph.external.ExternalPluginService;
import ru.leti.wise.task.plugin.service.grpc.GraphGrpcService;

import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Component
@RequiredArgsConstructor
// TODO другие типы плагинов
public class PluginValidationService {
    private final GraphGrpcService graphGrpcService;
    private final ExternalPluginService externalPluginService;

    public void validatePlugin(PluginEntity pluginEntity) {
        log.info("Validating plugin: id={}, pluginClass={}, pluginType={}, graphType={}",
                pluginEntity.getId(), pluginEntity.getJarName(), pluginEntity.getPluginType(), pluginEntity.getGraphType());
        try {
            testAbstractPlugin(pluginEntity);
            log.info("Plugin validated successfully: id={}, pluginClass={}",
                    pluginEntity.getId(), pluginEntity.getJarName());
        } catch (RuntimeException e) {
            log.warn("Plugin validation failed: id={}, pluginClass={}, reason={}",
                    pluginEntity.getId(), pluginEntity.getJarName(), e.getMessage());
            throw e;
        }
    }

    private void testAbstractPlugin(PluginEntity pluginEntity) {
        log.debug("Running abstract plugin test: id={}, pluginClass={}",
                pluginEntity.getId(), pluginEntity.getJarName());
        var graphType = pluginEntity.getGraphType();
        externalPluginService.run(pluginEntity, getGraph(graphType), getGraph(graphType));
    }

    private GraphOuterClass.Graph getGraph(GraphType graphType) {
        var vertexCount = ThreadLocalRandom.current().nextInt(1, 6);
        var edgeCount = ThreadLocalRandom.current().nextInt(1, 6);
        var isDirect = switch(graphType) {
            case DIRECT -> true;
            case UNDIRECT -> false;
            case ANY -> ThreadLocalRandom.current().nextBoolean();
        };
        return graphGrpcService.getGraph(vertexCount, edgeCount, isDirect);
    }
}
