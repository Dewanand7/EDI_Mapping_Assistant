package com.example.edimapping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

public final class X12Document {
    private final List<X12Segment> segments;

    private X12Document(List<X12Segment> segments) {
        this.segments = segments;
    }

    public static X12Document parse(String edi) {
        List<X12Segment> parsedSegments = new ArrayList<>();
        String[] rawSegments = edi.split("~");

        for (String rawSegment : rawSegments) {
            String trimmed = rawSegment.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            String[] parts = trimmed.split("\\*", -1);
            parsedSegments.add(new X12Segment(parts[0], List.of(parts).subList(1, parts.length)));
        }

        return new X12Document(parsedSegments);
    }

    public Optional<String> firstValue(String elementRef) {
        X12ElementRef ref = X12ElementRef.parse(elementRef);

        return segments.stream()
                .filter(segment -> segment.id().equals(ref.segmentId()))
                .map(segment -> segment.element(ref.position()))
                .filter(value -> !value.isBlank())
                .findFirst();
    }

    public List<X12Segment> segments(String segmentId) {
        return segments.stream()
                .filter(segment -> segment.id().equals(segmentId))
                .toList();
    }

    public List<X12Segment> segments() {
        return Collections.unmodifiableList(segments);
    }
}
