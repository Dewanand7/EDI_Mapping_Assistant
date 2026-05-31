package com.example.edimapping;

import java.util.List;
import java.util.Map;

public record AsosMapspec(
        List<AsosMappingRule> mappingRules,
        List<GexFieldDefinition> soheadFields,
        List<GexFieldDefinition> sopoFields,
        Map<String, List<GexFieldDefinition>> recordLayouts
) {
    public AsosMapspec(
            List<AsosMappingRule> mappingRules,
            List<GexFieldDefinition> soheadFields,
            List<GexFieldDefinition> sopoFields
    ) {
        this(mappingRules, soheadFields, sopoFields, Map.of(
                "SOHEAD", soheadFields,
                "SOPO", sopoFields
        ));
    }
}
