package org.twins.core.featurer.params;

import org.cambium.featurer.annotations.FeaturerParamType;
import org.cambium.featurer.params.FeaturerParam;
import org.twins.core.enums.twin.TwinAliasType;

import java.util.Properties;

@FeaturerParamType(
        id = "STRING:TWINS:ALIAS_TYPE",
        description = "twin alias type (D, C, B, S or M). M is the twin main alias - it is read from twin.main_alias, no alias row lookup",
        regexp = "D|C|B|S|M",
        example = "D")
public class FeaturerParamStringTwinsAliasType extends FeaturerParam<TwinAliasType> {
    public FeaturerParamStringTwinsAliasType(String key) {
        super(key);
    }

    @Override
    public TwinAliasType extract(Properties properties) {
        return TwinAliasType.valueOf(properties.get(key).toString());
    }
}
