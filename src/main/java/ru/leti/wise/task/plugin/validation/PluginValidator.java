package ru.leti.wise.task.plugin.validation;

import java.util.regex.Pattern;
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
    private static final Pattern FORBIDDEN_CHARS_PATTERN = Pattern.compile("[$#^<>\\\\~`|]");

    public void checkNamePlugin(String pluginField){
        if (pluginField == null || pluginField.isBlank()){
            return;
        }

        if (FORBIDDEN_CHARS_PATTERN.matcher(pluginField).find()){
            log.warn("Plugin name is not valid: '{}'", pluginField);
            throw new BusinessException(Status.INVALID_ARGUMENT, "В названии плагина одержатся недопустимые символы $#^<>~`|");
        }

        if (forbiddenWordsRepository.doesMatchAnyWord(pluginField)){
            log.warn("Plugin name uses forbidden words: '{}'", pluginField);
            throw new BusinessException(Status.INVALID_ARGUMENT, "Название использует запрещенное слово");
        }
    }
}
