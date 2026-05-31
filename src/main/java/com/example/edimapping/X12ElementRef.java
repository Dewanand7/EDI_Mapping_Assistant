package com.example.edimapping;

public record X12ElementRef(String segmentId, int position) {
    public static X12ElementRef parse(String value) {
        if (value == null || value.length() < 3) {
            throw new IllegalArgumentException("Invalid X12 element reference: " + value);
        }

        String positionText = value.substring(value.length() - 2);
        String segmentId = value.substring(0, value.length() - 2);
        return new X12ElementRef(segmentId, Integer.parseInt(positionText));
    }
}
