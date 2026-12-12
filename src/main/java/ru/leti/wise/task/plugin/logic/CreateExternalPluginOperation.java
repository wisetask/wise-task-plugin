package ru.leti.wise.task.plugin.logic;

import io.grpc.Status;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.leti.wise.task.plugin.PluginGrpc.CreatePluginRequest;
import ru.leti.wise.task.plugin.PluginGrpc.CreatePluginResponse;
import ru.leti.wise.task.plugin.PluginOuterClass.Plugin;
import ru.leti.wise.task.plugin.domain.PluginEntity;
import ru.leti.wise.task.plugin.error.BusinessException;
import ru.leti.wise.task.plugin.mapper.PluginMapper;
import ru.leti.wise.task.plugin.repository.PluginRepository;
import ru.leti.wise.task.plugin.service.PluginValidationService;
import ru.leti.wise.task.plugin.validation.PluginValidator;

import java.util.UUID;

@Slf4j
@Component
@Transactional
@RequiredArgsConstructor
public class CreateExternalPluginOperation {

    private final PluginMapper pluginMapper;
    private final PluginRepository pluginRepository;
    private final PluginValidationService pluginValidationService;
    private final PluginValidator pluginValidator;

    public CreatePluginResponse activate(CreatePluginRequest request) {
        Plugin plugin = request.getPlugin();
        if (plugin.getId().isBlank()) {
            plugin = plugin.toBuilder().setId(UUID.randomUUID().toString()).build();
        }
        PluginEntity pluginEntity = pluginMapper.pluginToPluginEntity(plugin);

        pluginValidator.checkNamePlugin(pluginEntity.getName());

        log.info("Creating plugin: id={}, name={}, jarName={}, pluginType={}, graphType={}, internal={}",
                pluginEntity.getId(), pluginEntity.getName(), pluginEntity.getJarName(),
                pluginEntity.getPluginType(), pluginEntity.getGraphType(), pluginEntity.getIsInternal());
        if(pluginEntity.getFile() == null){
            log.warn("Cannot create plugin without jar file: id={}, name={}",
                    pluginEntity.getId(), pluginEntity.getName());
            throw new BusinessException(Status.INVALID_ARGUMENT, "Отсутствует Jar файл для плагина");
        }
        log.debug("Plugin jar received: id={}, jarSize={} bytes", pluginEntity.getId(), pluginEntity.getFile().length);
        pluginValidationService.validatePlugin(pluginEntity);
        pluginRepository.save(pluginEntity);
        log.info("Plugin created: id={}, name={}", pluginEntity.getId(), pluginEntity.getName());

        return CreatePluginResponse.newBuilder()
                .setPlugin(plugin)
                .build();
    }
}
