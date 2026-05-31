package com.example.edimapping;

import java.util.List;
import java.util.Map;

public final class MappingAutomationDemoApplication {
    private MappingAutomationDemoApplication() {
    }

    public static void main(String[] args) {
        DataFormat sourceFormat = args.length > 0 ? DataFormat.from(args[0]) : DataFormat.XML;
        DataFormat targetFormat = args.length > 1 ? DataFormat.from(args[1]) : DataFormat.JSON;

        List<ApprovedMapping> mappings = List.of(
                new ApprovedMapping("shipment.consignmentId", "source.consignment", "direct", true, ""),
                new ApprovedMapping("shipment.carrierName", "", "Hardcode \"Maersk\"", true, "Maersk")
        );
        Map<String, String> values = Map.of(
                "shipment.consignmentId", "YAX0003810483",
                "shipment.carrierName", "Maersk"
        );

        String output = new MappingAutomationFlow()
                .generateExpectedOutput(sourceFormat, targetFormat, mappings, values);
        System.out.println(output);
    }
}
