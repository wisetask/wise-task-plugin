package ru.leti.wise.task.plugin.validation;

import io.grpc.Status;
import lombok.extern.slf4j.Slf4j;
import ru.leti.wise.task.plugin.repository.ForbiddenWordsRepository;
import ru.leti.wise.task.plugin.error.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;


@Slf4j
@Component
@RequiredArgsConstructor
public class PluginValidator{
    private final ForbiddenWordsRepository forbiddenWordsRepository;

    public void checkNamePlugin(String pluginField){
        if (pluginField == null || pluginField.isBlank()){
            return;
        }

        if (forbiddenWordsRepository.doesMatchAnyWord(pluginField)){
            log.warn("Plugin name uses forbidden words: '{}'", pluginField);
            throw new BusinessException(Status.INVALID_ARGUMENT, "Название использует запрещенное слово");
        }
    }
}
