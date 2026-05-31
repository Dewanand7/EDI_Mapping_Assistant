package com.example.edimapping;

import java.util.List;
import java.util.Map;

public final class MappingAutomationFlow {
    private final TargetOutputGenerator outputGenerator = new TargetOutputGenerator();

    public String generateExpectedOutput(
            DataFormat sourceFormat,
            DataFormat targetFormat,
            List<ApprovedMapping> approvedMappings,
            Map<String, String> resolvedTargetValues
    ) {
        if (sourceFormat == DataFormat.EDI) {
            // In production this stage is fed by SmooksEdiParser before rule evaluation.
        }
        if (sourceFormat == DataFormat.PFF || sourceFormat == DataFormat.DFF) {
            // In production this stage is fed by Smooks fixed-length or delimited readers.
        }
        return outputGenerator.generate(targetFormat, approvedMappings, resolvedTargetValues);
    }
}
