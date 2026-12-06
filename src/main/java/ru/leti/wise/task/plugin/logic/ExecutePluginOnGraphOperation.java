package ru.leti.wise.task.plugin.logic;

import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.leti.wise.task.graph.GraphOuterClass;
import ru.leti.wise.task.plugin.domain.PluginEntity;
import ru.leti.wise.task.plugin.domain.PluginType;
import ru.leti.wise.task.plugin.domain.graph.external.ExternalPluginService;
import ru.leti.wise.task.plugin.domain.graph.internal.InternalPluginService;
import ru.leti.wise.task.plugin.error.BusinessException;
import ru.leti.wise.task.plugin.repository.PluginRepository;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static ru.leti.wise.task.plugin.PluginGrpc.ExecutePluginOnGraphsRequest;
import static ru.leti.wise.task.plugin.PluginGrpc.ExecutePluginOnGraphsResponse;

@Slf4j
@Component
@RequiredArgsConstructor
public class ExecutePluginOnGraphOperation {
    private final PluginRepository pluginRepository;
    private final InternalPluginService internalPluginService;
    private final ExternalPluginService externalPluginService;

    public ExecutePluginOnGraphsResponse activate(ExecutePluginOnGraphsRequest request) {

        var graphs = request.getGraphsList();
        var pluginId = UUID.fromString(request.getPluginId());
        log.debug("Executing plugin on graphs: pluginId={}, graphs={}", pluginId, graphs);
        PluginEntity pluginEntity = pluginRepository.findById(pluginId)
                .orElseThrow(() -> {
                    log.warn("Plugin not found for run on graph: pluginId={}", pluginId);
                    return new BusinessException(Status.NOT_FOUND,
                            "Плагин с id: %s не найден".formatted(pluginId));
                });
        if (graphs.isEmpty() ||
                pluginEntity.getPluginType().equals(PluginType.GRAPH_NEW_GRAPH) && graphs.size() % 2 != 0) {
            throw new BusinessException(Status.INVALID_ARGUMENT, "Передано некорректное количество плагинов");
        }
        var startTime = System.nanoTime();
        var response = pluginEntity.getIsInternal()
                ? buildInternalPluginResponse(pluginEntity, graphs)
                : buildExternalPluginResponse(pluginEntity, graphs);
        log.info("Plugin solution checked: pluginId={}, internal={}, result={}, duration={} ms",
                pluginId, pluginEntity.getIsInternal(), response.getResultsList(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startTime));
        return response;
    }

    private ExecutePluginOnGraphsResponse buildInternalPluginResponse(
            PluginEntity pluginEntity,
            List<GraphOuterClass.Graph> graph
    ) {
        log.debug("Running internal plugin solution check: pluginId={}, beanName={}",
                pluginEntity.getId(), pluginEntity.getBeanName());
        var results = internalPluginService.run(pluginEntity, graph);
        return ExecutePluginOnGraphsResponse.newBuilder()
                .addAllResults(results)
                .build();
    }

    private ExecutePluginOnGraphsResponse buildExternalPluginResponse(
            PluginEntity pluginEntity,
            List<GraphOuterClass.Graph> graphs
    ) {
        log.debug("Running external plugin solution check: pluginId={}, pluginClass={}",
                pluginEntity.getId(), pluginEntity.getJarName());
        var results = externalPluginService.run(pluginEntity, graphs);
        return ExecutePluginOnGraphsResponse.newBuilder()
                .addAllResults(results)
                .build();
    }
}
