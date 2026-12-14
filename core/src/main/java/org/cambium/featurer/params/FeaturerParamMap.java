package org.cambium.featurer.params;

import lombok.SneakyThrows;
import org.cambium.featurer.annotations.FeaturerParamType;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

@FeaturerParamType(
        id = "MAP",
        description = "json style key/value map",
        regexp = ".*", //todo correct regexp
        example = "{\"name\": \"John\", \"surname\": \"Doe\"}")
public class FeaturerParamMap extends FeaturerParam<Map<String, String>> {
    final ObjectMapper objectMapper = JsonMapper.builder().build();
    TypeReference<LinkedHashMap<String, String>> typeRef = new TypeReference<>() {};

    public FeaturerParamMap(String key) {
        super(key);
    }

    @SneakyThrows
    @Override
    public Map<String, String> extract(Properties properties) {
        return properties.get(key) == null ? new LinkedHashMap<>() : objectMapper.readValue(properties.get(key).toString(), typeRef);
    }
}
